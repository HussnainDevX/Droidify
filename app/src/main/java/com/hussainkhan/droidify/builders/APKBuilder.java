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
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class APKBuilder {

    public interface ProgressCallback {
        void onStage(int stageIndex, String stageName, int percent);
    }

    private final Context context;
    private final FileManager fileManager;
    private final OfflineToolchainManager toolchain;

    public APKBuilder(Context context) {
        this.context = context.getApplicationContext();
        this.fileManager = new FileManager(this.context);
        this.toolchain = new OfflineToolchainManager(this.context);
    }

    public File buildApk(DroidifyProject project,
                         boolean optimizeAssets,
                         KeystoreManager.LoadedSigningMaterial signingMaterial,
                         File outputApkFile,
                         AtomicBoolean cancelled,
                         BuildLogger log,
                         ProgressCallback progress) throws Exception {

        checkCancelled(cancelled);
        progress.onStage(3, "Processing Assets", 35);
        log.info("Loading bundled offline APK toolchain...");
        Map<String, byte[]> entries = new LinkedHashMap<>();
        Map<String, byte[]> baseEntries = toolchain.loadBaseApkEntries();

        byte[] rawManifest = baseEntries.get("AndroidManifest.xml");
        byte[] rawArsc = baseEntries.get("resources.arsc");
        if (rawManifest == null || rawArsc == null) {
            throw new IllegalStateException("Bundled base APK resources missing.");
        }

        checkCancelled(cancelled);
        progress.onStage(4, "Compiling", 50);
        List<String> manifestPerms = PermissionManager.resolveManifestPermissions(project.selectedPermissions);
        log.info("Compiling binary AndroidManifest.xml (" + manifestPerms.size() + " permissions)...");
        byte[] patchedManifest = AxmlEditor.patchManifest(
                rawManifest,
                project.packageName,
                project.versionCode,
                project.versionName,
                project.minSdk,
                project.targetSdk,
                project.hardwareAccelerated,
                manifestPerms
        );

        log.info("Compiling binary resources.arsc for app label '" + project.name + "'...");
        byte[] patchedArsc = ArscEditor.patchResourcesArsc(rawArsc, project.name, project.packageName);

        // Preserve res/* from base, then apply custom user icons if provided
        for (Map.Entry<String, byte[]> e : baseEntries.entrySet()) {
            if (e.getKey().startsWith("res/")) {
                entries.put(e.getKey(), e.getValue());
            }
        }
        toolchain.applyCustomIconsIfPresent(project.iconPath, entries, "");

        entries.put("AndroidManifest.xml", patchedManifest);
        entries.put("resources.arsc", patchedArsc);
        entries.put("classes.dex", toolchain.loadHostDex());
        entries.put("assets/droidify_config.json",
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
                data = optimizeAssetIfText(item.extension, data);
            }
            entries.put("assets/www/" + item.relativePath, data);
        }
        log.info("Bundled " + webFiles.size() + " web asset(s) into assets/www/.");

        checkCancelled(cancelled);
        progress.onStage(5, "Packaging", 68);
        File unsignedApk = new File(context.getCacheDir(), "unsigned_" + System.currentTimeMillis() + ".apk");
        log.info("Packaging & 4-byte ZipAligning APK...");
        ZipAligner.writeAlignedApk(unsignedApk, entries, "resources.arsc");

        checkCancelled(cancelled);
        progress.onStage(6, "Signing", 82);
        log.info("Signing APK (v1 JAR + v2 APK Signature Scheme) with alias '" + signingMaterial.alias + "'...");
        if (outputApkFile.getParentFile() != null && !outputApkFile.getParentFile().exists()) {
            outputApkFile.getParentFile().mkdirs();
        }
        SigningManager.signApk(unsignedApk, outputApkFile, signingMaterial, project.minSdk);
        unsignedApk.delete();

        checkCancelled(cancelled);
        progress.onStage(7, "Validating Output", 94);
        log.info("Verifying cryptographic APK signature...");
        SigningManager.VerificationSummary vs = SigningManager.verifyApk(outputApkFile);
        if (!vs.verified) {
            throw new IllegalStateException("APK signature verification failed: " + vs.errorMessage);
        }
        log.info("Verified OK (v1=" + vs.v1Verified + ", v2=" + vs.v2Verified + ", cert SHA-256=" + vs.signerSha256 + ")");
        return outputApkFile;
    }

    static byte[] optimizeAssetIfText(String ext, byte[] raw) {
        if ("html".equals(ext) || "htm".equals(ext)) {
            String s = new String(raw, StandardCharsets.UTF_8);
            s = s.replaceAll("<!--([\\s\\S]*?)-->", "");
            return s.getBytes(StandardCharsets.UTF_8);
        }
        if ("css".equals(ext)) {
            String s = new String(raw, StandardCharsets.UTF_8);
            s = s.replaceAll("/\\*([\\s\\S]*?)\\*/", "");
            return s.getBytes(StandardCharsets.UTF_8);
        }
        return raw;
    }

    private void checkCancelled(AtomicBoolean cancelled) throws InterruptedException {
        if (cancelled != null && cancelled.get()) {
            throw new InterruptedException("Build cancelled by user.");
        }
    }
}
