package com.hussainkhan.droidify.models;

public class BuildRecord {
    public String id;
    public String projectId;
    public String projectName;
    public String packageName;
    public String buildType; // APK_DEBUG, APK_RELEASE, APK_SIGNED, AAB_RELEASE, UNIVERSAL_APK
    public String versionName;
    public int versionCode;
    public long buildDate;
    public String status; // SUCCESS, FAILED, CANCELLED
    public String outputFilename;
    public String outputPath;
    public long fileSizeBytes;
    public long durationMs;
    public String logText;
    public String sha256Digest;
    public String signedAlias;

    public boolean isApk() {
        return buildType != null && (buildType.startsWith("APK") || "UNIVERSAL_APK".equals(buildType));
    }

    public boolean isAab() {
        return "AAB_RELEASE".equals(buildType);
    }

    public String getReadableType() {
        if ("APK_DEBUG".equals(buildType)) return "APK (Debug)";
        if ("APK_RELEASE".equals(buildType)) return "APK (Release)";
        if ("APK_SIGNED".equals(buildType)) return "APK (Signed)";
        if ("AAB_RELEASE".equals(buildType)) return "AAB (Play Bundle)";
        if ("UNIVERSAL_APK".equals(buildType)) return "APK (Universal)";
        return buildType != null ? buildType : "Build";
    }
}
