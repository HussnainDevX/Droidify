package com.hussainkhan.droidify.permissions;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.hussainkhan.droidify.models.PermissionItem;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PermissionManager {

    public static List<PermissionItem> getCatalog() {
        List<PermissionItem> list = new ArrayList<>();

        list.add(new PermissionItem(
                "CAMERA", "Camera", "Camera & Photo/Video Capture",
                "Allows WebRTC camera preview, QR scanning, and photo/video capture via getUserMedia.",
                new String[]{Manifest.permission.CAMERA},
                true, "Requested at runtime only when HTML invokes camera."
        ));

        list.add(new PermissionItem(
                "MICROPHONE", "Microphone", "Microphone & WebRTC Audio",
                "Enables audio recording and voice input via MediaRecorder and WebRTC audio.",
                new String[]{Manifest.permission.RECORD_AUDIO, "android.permission.MODIFY_AUDIO_SETTINGS"},
                true, "Requested at runtime only when HTML requests microphone."
        ));

        list.add(new PermissionItem(
                "LOCATION_COARSE", "Location", "Approximate Location",
                "Provides city/network-level location for HTML5 Geolocation API.",
                new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},
                true, "Privacy-friendly location option."
        ));

        list.add(new PermissionItem(
                "LOCATION_FINE", "Location", "Precise GPS & Geolocation",
                "Provides exact GPS coordinates for navigator.geolocation.getCurrentPosition().",
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                true, "Declare only if your web app genuinely requires GPS precision."
        ));

        list.add(new PermissionItem(
                "STORAGE_SAF", "Storage & Files", "File, Document & Folder Picker (SAF)",
                "Supports <input type=\"file\">, document selection, and folder exports via Android SAF without broad storage permissions.",
                new String[0],
                false, "Zero-permission modern Android Storage Access Framework."
        ));

        list.add(new PermissionItem(
                "DOWNLOADS", "Storage & Files", "File Downloads",
                "Allows downloading files generated or linked inside the web app via DownloadManager.",
                new String[0],
                false, "Uses scoped public Downloads directory."
        ));

        list.add(new PermissionItem(
                "MEDIA_PICKER", "Media", "Photo & Video Picker",
                "Uses Android Photo Picker for selecting images and videos without broad media read permissions.",
                new String[0],
                false, "Google Play compliant zero-permission media selection."
        ));

        list.add(new PermissionItem(
                "AUDIO_MEDIA", "Media", "Audio Library Access",
                "Allows selecting or reading user audio tracks when required.",
                new String[]{"android.permission.READ_MEDIA_AUDIO"},
                true, "Android 13+ scoped audio permission."
        ));

        list.add(new PermissionItem(
                "INTERNET", "Network", "Internet Access",
                "Enables fetch(), WebSockets, and remote APIs. Disable for strictly offline apps.",
                new String[]{Manifest.permission.INTERNET},
                false, "Normal install-time permission."
        ));

        list.add(new PermissionItem(
                "NETWORK_STATE", "Network", "Network Connectivity State",
                "Allows checking navigator.onLine and network availability.",
                new String[]{Manifest.permission.ACCESS_NETWORK_STATE},
                false, "Normal install-time permission."
        ));

        list.add(new PermissionItem(
                "WIFI_STATE", "Network", "Wi-Fi State",
                "Allows inspecting local Wi-Fi connection status.",
                new String[]{Manifest.permission.ACCESS_WIFI_STATE},
                false, "Normal install-time permission."
        ));

        list.add(new PermissionItem(
                "NOTIFICATIONS", "Other Features", "Push & Local Notifications",
                "Enables Android 13+ notification delivery for web alerts and reminders.",
                new String[]{"android.permission.POST_NOTIFICATIONS"},
                true, "Required on Android 13+ (API 33+) to show notifications."
        ));

        list.add(new PermissionItem(
                "VIBRATE", "Other Features", "Vibration / Haptics",
                "Supports navigator.vibrate() tactile feedback.",
                new String[]{Manifest.permission.VIBRATE},
                false, "Normal install-time permission."
        ));

        list.add(new PermissionItem(
                "CLIPBOARD", "Other Features", "Clipboard Access",
                "Allows copy/paste integration inside WebView.",
                new String[0],
                false, "Handled by Android ClipboardManager."
        ));

        list.add(new PermissionItem(
                "BLUETOOTH", "Other Features", "Bluetooth Devices",
                "Allows connecting to nearby Bluetooth peripherals.",
                new String[]{"android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN"},
                true, "Android 12+ nearby devices runtime permission."
        ));

        list.add(new PermissionItem(
                "NFC", "Other Features", "NFC Tag Access",
                "Allows reading NFC tags when supported by hardware.",
                new String[]{"android.permission.NFC"},
                false, "Normal hardware permission."
        ));

        list.add(new PermissionItem(
                "BIOMETRIC", "Other Features", "Biometric Authentication",
                "Allows fingerprint/face prompt integration.",
                new String[]{"android.permission.USE_BIOMETRIC"},
                false, "Uses Android BiometricPrompt."
        ));

        list.add(new PermissionItem(
                "SENSORS", "Other Features", "Motion & Device Sensors",
                "Supports DeviceOrientation and Accelerometer web APIs.",
                new String[]{"android.permission.BODY_SENSORS"},
                true, "Runtime permission if body sensors are accessed."
        ));

        list.add(new PermissionItem(
                "FIREBASE_FCM", "Firebase", "Firebase Cloud Messaging (Push)",
                "Enables FCM push notifications, wake locks, and background notification delivery.",
                new String[]{"android.permission.POST_NOTIFICATIONS", Manifest.permission.WAKE_LOCK,
                        Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE},
                true, "Android 13+ requires runtime POST_NOTIFICATIONS permission for FCM alerts."
        ));

        list.add(new PermissionItem(
                "FIREBASE_ANALYTICS", "Firebase", "Firebase Analytics & Crashlytics",
                "Enables Firebase Web/App analytics, attribution ID, and crash diagnostics.",
                new String[]{Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE,
                        "com.google.android.gms.permission.AD_ID"},
                false, "Includes Google Play AD_ID permission; disclose in Play Console Data Safety."
        ));

        list.add(new PermissionItem(
                "FIREBASE_AUTH_DB", "Firebase", "Firebase Auth, Firestore & Realtime DB",
                "Supports Firebase Authentication, Cloud Firestore, and Realtime Database web SDK sync.",
                new String[]{Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE},
                false, "Normal network permissions for Firebase Auth and database sync."
        ));

        list.add(new PermissionItem(
                "FIREBASE_STORAGE", "Firebase", "Firebase Storage Uploads",
                "Allows uploading user-picked photos, videos, and files to Firebase Storage via SAF/Photo Picker.",
                new String[]{Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE},
                false, "Google Play compliant zero-storage-permission file uploads."
        ));

        return list;
    }

    public static List<String> resolveManifestPermissions(List<String> selectedKeys) {
        Set<String> out = new LinkedHashSet<>();
        if (selectedKeys == null) return new ArrayList<>();
        List<PermissionItem> catalog = getCatalog();
        for (String key : selectedKeys) {
            for (PermissionItem item : catalog) {
                if (item.key.equals(key)) {
                    for (String mp : item.manifestPermissions) {
                        out.add(mp);
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }

    public static String generateManifestSnippet(List<String> selectedKeys) {
        List<String> perms = resolveManifestPermissions(selectedKeys);
        if (perms.isEmpty()) {
            return "<!-- Zero extra Android permissions required -->";
        }
        StringBuilder sb = new StringBuilder();
        for (String p : perms) {
            sb.append("<uses-permission android:name=\"").append(p).append("\" />\n");
        }
        return sb.toString().trim();
    }

    public static boolean isPermissionGranted(Context context, String permission) {
        if (permission == null || permission.isEmpty()) return true;
        if ("android.permission.POST_NOTIFICATIONS".equals(permission) && Build.VERSION.SDK_INT < 33) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isPermanentlyDenied(Activity activity, String permission, boolean wasRequestedBefore) {
        return wasRequestedBefore
                && !isPermissionGranted(activity, permission)
                && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission);
    }

    public static void openAppSettings(Context context) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", context.getPackageName(), null));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }
}
