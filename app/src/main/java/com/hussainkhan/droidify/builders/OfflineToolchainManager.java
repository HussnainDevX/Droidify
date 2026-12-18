package com.hussainkhan.droidify.builders;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;

import com.hussainkhan.droidify.storage.FileManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class OfflineToolchainManager {

    public static class ToolchainComponent {
        public final String name;
        public final String version;
        public final String status;
        public final String detail;

        public ToolchainComponent(String name, String version, String status, String detail) {
            this.name = name;
            this.version = version;
            this.status = status;
            this.detail = detail;
        }
    }

    private static final String ASSET_DEX = "toolchain/host_classes.dex";
    private static final String ASSET_BASE_APK = "toolchain/host_base.apk";
    private static final String ASSET_PROTO_BASE = "toolchain/host_proto_base.apk";

    private final Context context;

    public OfflineToolchainManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public boolean isToolchainReady() {
        try {
            return assetExists(ASSET_DEX) && assetExists(ASSET_BASE_APK) && assetExists(ASSET_PROTO_BASE);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean assetExists(String path) {
        try (InputStream is = context.getAssets().open(path)) {
            return is.read() != -1;
        } catch (IOException e) {
            return false;
        }
    }

    public byte[] loadHostDex() throws IOException {
        try (InputStream is = context.getAssets().open(ASSET_DEX)) {
            return FileManager.readAllBytes(is);
        }
    }

    public Map<String, byte[]> loadBaseApkEntries() throws IOException {
        return readZipAsset(ASSET_BASE_APK);
    }

    public Map<String, byte[]> loadProtoBaseEntries() throws IOException {
        return readZipAsset(ASSET_PROTO_BASE);
    }

    private Map<String, byte[]> readZipAsset(String assetPath) throws IOException {
        Map<String, byte[]> map = new LinkedHashMap<>();
        try (InputStream is = context.getAssets().open(assetPath);
             ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    map.put(entry.getName(), FileManager.readAllBytes(zis));
                }
                zis.closeEntry();
            }
        }
        return map;
    }

    public void applyCustomIconsIfPresent(String iconPath, Map<String, byte[]> entries, String prefix) {
        if (iconPath == null || iconPath.isEmpty()) return;
        File iconFile = new File(iconPath);
        if (!iconFile.exists()) return;
        Bitmap src = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
        if (src == null) return;

        Object[][] specs = {
                {"mdpi", 48},
                {"hdpi", 72},
                {"xhdpi", 96},
                {"xxhdpi", 144},
                {"xxxhdpi", 192}
        };
        for (Object[] spec : specs) {
            String density = (String) spec[0];
            int px = (Integer) spec[1];
            Bitmap sq = Bitmap.createScaledBitmap(src, px, px, true);
            Bitmap rnd = makeRoundBitmap(sq);
            entries.put(prefix + "res/mipmap-" + density + "-v4/ic_launcher.png", toPngBytes(sq));
            entries.put(prefix + "res/mipmap-" + density + "-v4/ic_launcher_round.png", toPngBytes(rnd));
            if (sq != src) sq.recycle();
            rnd.recycle();
        }
        src.recycle();
    }

    private Bitmap makeRoundBitmap(Bitmap square) {
        int size = square.getWidth();
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rect rect = new Rect(0, 0, size, size);
        RectF rectF = new RectF(rect);
        canvas.drawARGB(0, 0, 0, 0);
        canvas.drawOval(rectF, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(square, rect, rect, paint);
        return output;
    }

    private byte[] toPngBytes(Bitmap bmp) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos);
        return baos.toByteArray();
    }

    public List<ToolchainComponent> getInstalledComponents() {
        List<ToolchainComponent> list = new ArrayList<>();
        boolean ready = isToolchainReady();
        list.add(new ToolchainComponent(
                "Droidify WebView Host DEX",
                "v2.4.1 (API 24-36)",
                ready ? "Installed" : "Missing",
                "Pre-compiled Dalvik bytecode for offline HTML5/WebView apps"
        ));
        list.add(new ToolchainComponent(
                "Binary AXML & ARSC Compiler",
                "v36.0.0",
                ready ? "Installed" : "Missing",
                "Local AndroidManifest.xml & resources.arsc binary encoder"
        ));
        list.add(new ToolchainComponent(
                "Android App Bundle (AAB) Packager",
                "BundleTool 1.17.2 spec",
                ready ? "Installed" : "Missing",
                "Protobuf XmlNode, ResourceTable & BundleConfig.pb packager"
        ));
        list.add(new ToolchainComponent(
                "APK Signer & Verifier (apksig)",
                "v8.7.3 (v1 + v2)",
                "Installed",
                "Google official APK v1 JAR + v2 APK Signature Scheme engine"
        ));
        list.add(new ToolchainComponent(
                "X.509 Keystore Engine",
                "BouncyCastle 1.78.1",
                "Installed",
                "Offline RSA-2048/X.509 certificate & PKCS#12/CMS generator"
        ));
        return list;
    }
}
