package com.hussainkhan.droidify.builders;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.hussainkhan.droidify.DroidifyApp;
import com.hussainkhan.droidify.activities.BuildHistoryActivity;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.KeystoreInfo;
import com.hussainkhan.droidify.signing.KeystoreManager;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.ValidationUtils;

import java.io.File;
import java.io.FileInputStream;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class BuildManager {

    public interface BuildListener {
        void onStageChanged(int stageIndex, String stageName, int progressPercent);
        void onLogLine(String line);
        void onBuildFinished(BuildRecord record, File extraUniversalApk);
    }

    private static final ExecutorService BUILD_EXECUTOR = Executors.newSingleThreadExecutor();

    private final Context context;
    private final ProjectDatabase db;
    private final FileManager fileManager;
    private final KeystoreManager keystoreManager;
    private final APKBuilder apkBuilder;
    private final AABBuilder aabBuilder;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public BuildManager(Context context) {
        this.context = context.getApplicationContext();
        this.db = ProjectDatabase.getInstance(this.context);
        this.fileManager = new FileManager(this.context);
        this.keystoreManager = new KeystoreManager(this.context);
        this.apkBuilder = new APKBuilder(this.context);
        this.aabBuilder = new AABBuilder(this.context);
    }

    public AtomicBoolean startBuild(DroidifyProject project,
                                    String buildType,
                                    KeystoreInfo selectedKeystore,
                                    char[] overrideStorePass,
                                    char[] overrideKeyPass,
                                    boolean optimizeAssets,
                                    boolean alsoBuildUniversalApk,
                                    BuildListener listener) {
        AtomicBoolean cancelled = new AtomicBoolean(false);

        BUILD_EXECUTOR.execute(() -> {
            long startMs = System.currentTimeMillis();
            BuildLogger log = new BuildLogger();
            log.setListener(line -> mainHandler.post(() -> listener.onLogLine(line)));

            BuildRecord record = new BuildRecord();
            record.id = UUID.randomUUID().toString();
            record.projectId = project.id;
            record.projectName = project.name;
            record.packageName = project.packageName;
            record.buildType = buildType;
            record.versionName = project.versionName;
            record.versionCode = project.versionCode;
            record.buildDate = startMs;

            File universalApkOut = null;

            try {
                emitStage(listener, 0, "Preparing Project", 10);
                log.info("Starting offline build for '" + project.name + "' (" + buildType + ")");

                if (cancelled.get()) throw new InterruptedException("Cancelled");

                emitStage(listener, 1, "Validating Files", 22);
                if (!ValidationUtils.isValidPackageName(project.packageName)) {
                    throw new IllegalArgumentException("Invalid package ID: " + project.packageName);
                }
                File wwwDir = fileManager.getWebRoot(project.projectDirPath);
                File entryFile = fileManager.resolveSafeChild(wwwDir, project.entryFile);
                if (!entryFile.exists()) {
                    throw new IllegalStateException("Entry HTML file not found: " + project.entryFile);
                }
                log.info("Validated package ID '" + project.packageName + "' and entry '" + project.entryFile + "'.");

                KeystoreManager.LoadedSigningMaterial signingMaterial;
                if ("APK_DEBUG".equals(buildType)) {
                    signingMaterial = keystoreManager.getOrCreateDebugSigningMaterial();
                    log.info("Using local debug signing keystore.");
                } else {
                    if (selectedKeystore == null) {
                        throw new IllegalStateException("A signing keystore is required for release APK/AAB builds. Create or select one in Signing Manager.");
                    }
                    signingMaterial = keystoreManager.loadSigningMaterial(
                            selectedKeystore, overrideStorePass, overrideKeyPass);
                    log.info("Loaded signing key alias '" + signingMaterial.alias + "' (credentials protected).");
                }
                record.signedAlias = signingMaterial.alias;

                String slug = ValidationUtils.slugify(project.name);
                if (slug.isEmpty()) slug = "app";
                String ext = "AAB_RELEASE".equals(buildType) ? ".aab" : ".apk";
                String fileName = slug + "-v" + project.versionName + "-" + buildType.toLowerCase(Locale.US) + ext;
                File outFile = new File(fileManager.getBuildsRoot(), fileName);

                APKBuilder.ProgressCallback cb = (idx, name, pct) -> emitStage(listener, idx, name, pct);

                if ("AAB_RELEASE".equals(buildType)) {
                    aabBuilder.buildAab(project, optimizeAssets, signingMaterial, outFile, cancelled, log, cb);
                    if (alsoBuildUniversalApk) {
                        String uName = slug + "-v" + project.versionName + "-universal.apk";
                        universalApkOut = new File(fileManager.getBuildsRoot(), uName);
                        log.info("Generating companion Universal Test APK...");
                        apkBuilder.buildApk(project, optimizeAssets, signingMaterial, universalApkOut, cancelled, log, cb);
                        saveCompanionUniversalRecord(project, universalApkOut, signingMaterial.alias, startMs);
                    }
                } else {
                    apkBuilder.buildApk(project, optimizeAssets, signingMaterial, outFile, cancelled, log, cb);
                }

                byte[] outBytes;
                try (FileInputStream fis = new FileInputStream(outFile)) {
                    outBytes = FileManager.readAllBytes(fis);
                }

                record.status = "SUCCESS";
                record.outputFilename = outFile.getName();
                record.outputPath = outFile.getAbsolutePath();
                record.fileSizeBytes = outFile.length();
                record.sha256Digest = KeystoreManager.digestHex(outBytes, "SHA-256");
                record.durationMs = System.currentTimeMillis() - startMs;
                record.logText = log.getFullLog();

                project.status = "AAB_RELEASE".equals(buildType) ? "Ready" : "Built";
                project.updatedAt = System.currentTimeMillis();
                db.upsertProject(project);
                db.insertBuild(record);

                emitStage(listener, 7, "Build Completed", 100);
                log.info("BUILD SUCCEEDED in " + record.durationMs + " ms -> " + record.outputFilename);
                postBuildNotification(record);

            } catch (InterruptedException ie) {
                record.status = "CANCELLED";
                record.durationMs = System.currentTimeMillis() - startMs;
                log.warn("Build cancelled by user.");
                record.logText = log.getFullLog();
                db.insertBuild(record);
            } catch (Exception ex) {
                record.status = "FAILED";
                record.durationMs = System.currentTimeMillis() - startMs;
                log.error("Build failed: " + ex.getMessage());
                record.logText = log.getFullLog();
                db.insertBuild(record);
                postBuildNotification(record);
            }

            File finalUniversal = universalApkOut;
            mainHandler.post(() -> listener.onBuildFinished(record, finalUniversal));
        });

        return cancelled;
    }

    private void saveCompanionUniversalRecord(DroidifyProject project, File apkFile, String alias, long startMs) {
        try {
            BuildRecord uRec = new BuildRecord();
            uRec.id = UUID.randomUUID().toString();
            uRec.projectId = project.id;
            uRec.projectName = project.name;
            uRec.packageName = project.packageName;
            uRec.buildType = "UNIVERSAL_APK";
            uRec.versionName = project.versionName;
            uRec.versionCode = project.versionCode;
            uRec.buildDate = System.currentTimeMillis();
            uRec.status = "SUCCESS";
            uRec.outputFilename = apkFile.getName();
            uRec.outputPath = apkFile.getAbsolutePath();
            uRec.fileSizeBytes = apkFile.length();
            uRec.durationMs = System.currentTimeMillis() - startMs;
            uRec.signedAlias = alias;
            uRec.logText = "Companion Universal APK generated alongside Release AAB.";
            db.insertBuild(uRec);
        } catch (Exception ignored) {
        }
    }

    private void emitStage(BuildListener listener, int idx, String name, int pct) {
        mainHandler.post(() -> listener.onStageChanged(idx, name, pct));
    }

    private void postBuildNotification(BuildRecord record) {
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            Intent intent = new Intent(context, BuildHistoryActivity.class);
            PendingIntent pi = PendingIntent.getActivity(context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            String title = "SUCCESS".equals(record.status)
                    ? record.projectName + " Build Succeeded"
                    : record.projectName + " Build Failed";
            String body = "SUCCESS".equals(record.status)
                    ? record.outputFilename + " (" + FileManager.formatSize(record.fileSizeBytes) + ")"
                    : "Check Build History logs for details.";

            NotificationCompat.Builder nb = new NotificationCompat.Builder(context, DroidifyApp.CHANNEL_BUILDS)
                    .setSmallIcon(R.drawable.ic_droidify_bot)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            NotificationManagerCompat.from(context).notify((int) (System.currentTimeMillis() & 0xFFFF), nb.build());
        } catch (Exception ignored) {
        }
    }
}
