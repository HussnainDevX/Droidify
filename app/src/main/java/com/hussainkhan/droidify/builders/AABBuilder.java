package com.hussainkhan.droidify.builders;

import android.content.Context;

import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.permissions.PermissionManager;
import com.hussainkhan.droidify.signing.KeystoreManager;
import com.hussainkhan.droidify.signing.SigningManager;
import com.hussainkhan.droidify.storage.FileManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class AABBuilder {

    private final Context context;
    private final FileManager fileManager;
    private final OfflineToolchainManager toolchain;

    public AABBuilder(Context context) {
        this.context = context.getApplicationContext();
        this.fileManager = new FileManager(this.context);
        this.toolchain = new OfflineToolchainManager(this.context);
    }

    public File buildAab(DroidifyProject project,
                         boolean optimizeAssets,
                         KeystoreManager.LoadedSigningMaterial uploadMaterial,
                         File outputAabFile,
                         AtomicBoolean cancelled,
                         BuildLogger log,
                         APKBuilder.ProgressCallback progress) throws Exception {

        checkCancelled(cancelled);
        progress.onStage(3, "Processing Assets", 35);
        log.info("Loading bundled Protobuf App Bundle toolchain...");
        Map<String, byte[]> protoBase = toolchain.loadProtoBaseEntries();
        byte[] rawProtoManifest = protoBase.get("AndroidManifest.xml");
        byte[] rawProtoRes = protoBase.get("resources.pb");
        if (rawProtoManifest == null || rawProtoRes == null) {
            throw new IllegalStateException("Bundled proto bundle base resources missing.");
        }

        checkCancelled(cancelled);
        progress.onStage(4, "Compiling", 52);
        List<String> manifestPerms = PermissionManager.resolveManifestPermissions(project.selectedPermissions);
        log.info("Generating BundleConfig.pb (BundleTool 1.17.2 spec)...");
        byte[] bundleConfig = ProtoBundleEditor.buildBundleConfigPb();

        log.info("Compiling Protobuf base/manifest/AndroidManifest.xml...");
        byte[] patchedProtoManifest = ProtoBundleEditor.patchProtoManifest(
                rawProtoManifest,
                project.packageName,
                project.versionCode,
                project.versionName,
                project.minSdk,
                project.targetSdk,
                project.hardwareAccelerated,
                manifestPerms
        );

        log.info("Compiling Protobuf base/resources.pb...");
        byte[] patchedProtoRes = ProtoBundleEditor.patchProtoResources(
                rawProtoRes,
                project.name,
                project.packageName
        );

        Map<String, byte[]> bundleEntries = new LinkedHashMap<>();
        bundleEntries.put("BundleConfig.pb", bundleConfig);
        bundleEntries.put("base/manifest/AndroidManifest.xml", patchedProtoManifest);
        bundleEntries.put("base/resources.pb", patchedProtoRes);
        bundleEntries.put("base/dex/classes.dex", toolchain.loadHostDex());

        for (Map.Entry<String, byte[]> e : protoBase.entrySet()) {
            if (e.getKey().startsWith("res/")) {
                bundleEntries.put("base/" + e.getKey(), e.getValue());
            }
        }
        toolchain.applyCustomIconsIfPresent(project.iconPath, bundleEntries, "base/");

        bundleEntries.put("base/assets/droidify_config.json",
                project.toRuntimeConfigJson().toString(2).getBytes(StandardCharsets.UTF_8));

        File wwwDir = fileManager.getWebRoot(project.projectDirPath);
        List<ProjectFileItem> webFiles = fileManager.listAllFilesFlat(wwwDir);
        for (ProjectFileItem item : webFiles) {
            checkCancelled(cancelled);
            byte[] data;
            try (FileInputStream fis = new FileInputStream(item.absolutePath)) {
                data = FileManager.readAllBytes(fis);
            }
            if (optimizeAssets) {
                data = APKBuilder.optimizeAssetIfText(item.extension, data);
            }
            bundleEntries.put("base/assets/www/" + item.relativePath, data);
        }

        checkCancelled(cancelled);
        progress.onStage(5, "Packaging", 68);
        File unsignedAab = new File(context.getCacheDir(), "unsigned_" + System.currentTimeMillis() + ".aab");
        log.info("Packaging Android App Bundle module structure (base/)...");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(unsignedAab))) {
            for (Map.Entry<String, byte[]> e : bundleEntries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue());
                zos.closeEntry();
            }
        }

        checkCancelled(cancelled);
        progress.onStage(6, "Signing", 82);
        log.info("Signing .aab with Upload Key alias '" + uploadMaterial.alias + "'...");
        if (outputAabFile.getParentFile() != null && !outputAabFile.getParentFile().exists()) {
            outputAabFile.getParentFile().mkdirs();
        }
        SigningManager.signBundleOrJarV1(unsignedAab, outputAabFile, uploadMaterial);
        unsignedAab.delete();

        checkCancelled(cancelled);
        progress.onStage(7, "Validating Output", 94);
        validateAabStructure(outputAabFile, project.entryFile, log);
        return outputAabFile;
    }

    private void validateAabStructure(File aabFile, String entryFile, BuildLogger log) throws Exception {
        try (ZipFile zf = new ZipFile(aabFile)) {
            if (zf.getEntry("BundleConfig.pb") == null) throw new IllegalStateException("Missing BundleConfig.pb");
            if (zf.getEntry("base/manifest/AndroidManifest.xml") == null) throw new IllegalStateException("Missing base/manifest/AndroidManifest.xml");
            if (zf.getEntry("base/resources.pb") == null) throw new IllegalStateException("Missing base/resources.pb");
            ZipEntry dexEntry = zf.getEntry("base/dex/classes.dex");
            if (dexEntry == null) throw new IllegalStateException("Missing base/dex/classes.dex");
            byte[] dexHeader = new byte[4];
            try (var is = zf.getInputStream(dexEntry)) {
                int r = is.read(dexHeader);
                if (r < 4 || dexHeader[0] != 'd' || dexHeader[1] != 'e' || dexHeader[2] != 'x') {
                    throw new IllegalStateException("Invalid Dalvik DEX magic header in base/dex/classes.dex");
                }
            }
            if (zf.getEntry("base/assets/www/" + entryFile) == null) {
                throw new IllegalStateException("Missing entry file base/assets/www/" + entryFile);
            }
        }
        if (!SigningManager.verifyJarSignaturePresence(aabFile)) {
            throw new IllegalStateException("Missing upload key JAR signature (META-INF/*.RSA) in .aab");
        }
        log.info("AAB validation passed: BundleConfig.pb, Proto Manifest, Proto Resources, DEX, Assets & Upload Signature verified.");
    }

    private void checkCancelled(AtomicBoolean cancelled) throws InterruptedException {
        if (cancelled != null && cancelled.get()) {
            throw new InterruptedException("Build cancelled by user.");
        }
    }
}
