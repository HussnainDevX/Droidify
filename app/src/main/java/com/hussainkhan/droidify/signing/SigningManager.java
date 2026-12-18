package com.hussainkhan.droidify.signing;

import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class SigningManager {

    public static class VerificationSummary {
        public boolean verified;
        public boolean v1Verified;
        public boolean v2Verified;
        public String signerSha256 = "";
        public String errorMessage = "";
    }

    public static void signApk(File unsignedApk,
                               File signedApk,
                               KeystoreManager.LoadedSigningMaterial material,
                               int minSdk) throws Exception {
        ApkSigner.SignerConfig signerConfig = new ApkSigner.SignerConfig.Builder(
                material.alias,
                material.privateKey,
                material.certChain
        ).build();

        ApkSigner signer = new ApkSigner.Builder(Collections.singletonList(signerConfig))
                .setInputApk(unsignedApk)
                .setOutputApk(signedApk)
                .setMinSdkVersion(Math.max(24, minSdk))
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(false)
                .setCreatedBy("Droidify Offline Builder")
                .build();
        signer.sign();
    }

    public static VerificationSummary verifyApk(File apkFile) {
        VerificationSummary summary = new VerificationSummary();
        try {
            ApkVerifier verifier = new ApkVerifier.Builder(apkFile).build();
            ApkVerifier.Result result = verifier.verify();
            summary.verified = result.isVerified();
            summary.v1Verified = result.isVerifiedUsingV1Scheme();
            summary.v2Verified = result.isVerifiedUsingV2Scheme();
            if (!result.getSignerCertificates().isEmpty()) {
                X509Certificate cert = result.getSignerCertificates().get(0);
                summary.signerSha256 = KeystoreManager.digestHex(cert.getEncoded(), "SHA-256");
            }
            if (!result.isVerified() && !result.getErrors().isEmpty()) {
                summary.errorMessage = result.getErrors().get(0).toString();
            }
        } catch (Exception e) {
            summary.verified = false;
            summary.errorMessage = e.getMessage();
        }
        return summary;
    }

    public static void signBundleOrJarV1(File unsignedZip,
                                          File signedZip,
                                          KeystoreManager.LoadedSigningMaterial material) throws Exception {
        Map<String, String> entryDigests = new LinkedHashMap<>();
        ByteArrayOutputStream manifestBuf = new ByteArrayOutputStream();

        StringBuilder mfHeader = new StringBuilder();
        mfHeader.append("Manifest-Version: 1.0\r\n");
        mfHeader.append("Created-By: Droidify Offline Bundle Signer\r\n\r\n");
        manifestBuf.write(mfHeader.toString().getBytes(StandardCharsets.UTF_8));

        try (ZipFile zf = new ZipFile(unsignedZip);
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(signedZip))) {

            Enumeration<? extends ZipEntry> entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("META-INF/")) continue;

                ZipEntry outEntry = new ZipEntry(name);
                zos.putNextEntry(outEntry);
                if (!entry.isDirectory()) {
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    byte[] buf = new byte[8192];
                    int r;
                    try (InputStream is = zf.getInputStream(entry)) {
                        while ((r = is.read(buf)) != -1) {
                            md.update(buf, 0, r);
                            zos.write(buf, 0, r);
                        }
                    }
                    String b64 = org.bouncycastle.util.encoders.Base64.toBase64String(md.digest());
                    String section = "Name: " + name + "\r\n" +
                            "SHA-256-Digest: " + b64 + "\r\n\r\n";
                    byte[] secBytes = section.getBytes(StandardCharsets.UTF_8);
                    manifestBuf.write(secBytes);
                    entryDigests.put(name, digestSectionB64(secBytes));
                }
                zos.closeEntry();
            }

            byte[] manifestBytes = manifestBuf.toByteArray();
            String mfDigest = digestB64(manifestBytes);
            String mfMainDigest = digestB64(mfHeader.toString().getBytes(StandardCharsets.UTF_8));

            StringBuilder sfBuilder = new StringBuilder();
            sfBuilder.append("Signature-Version: 1.0\r\n");
            sfBuilder.append("Created-By: Droidify Offline Bundle Signer\r\n");
            sfBuilder.append("SHA-256-Digest-Manifest: ").append(mfDigest).append("\r\n");
            sfBuilder.append("SHA-256-Digest-Manifest-Main-Attributes: ").append(mfMainDigest).append("\r\n\r\n");
            for (Map.Entry<String, String> e : entryDigests.entrySet()) {
                sfBuilder.append("Name: ").append(e.getKey()).append("\r\n");
                sfBuilder.append("SHA-256-Digest: ").append(e.getValue()).append("\r\n\r\n");
            }
            byte[] sfBytes = sfBuilder.toString().getBytes(StandardCharsets.UTF_8);
            byte[] rsaBlock = generatePkcs7Signature(sfBytes, material);

            String sigBaseName = sanitizeAliasForMetaInf(material.alias);
            writeZipEntry(zos, "META-INF/MANIFEST.MF", manifestBytes);
            writeZipEntry(zos, "META-INF/" + sigBaseName + ".SF", sfBytes);
            writeZipEntry(zos, "META-INF/" + sigBaseName + ".RSA", rsaBlock);
        }
    }

    public static boolean verifyJarSignaturePresence(File aabFile) {
        try (ZipFile zf = new ZipFile(aabFile)) {
            boolean hasManifest = zf.getEntry("META-INF/MANIFEST.MF") != null;
            boolean hasSf = false;
            boolean hasRsa = false;
            Enumeration<? extends ZipEntry> entries = zf.entries();
            while (entries.hasMoreElements()) {
                String n = entries.nextElement().getName().toUpperCase(Locale.US);
                if (n.startsWith("META-INF/") && n.endsWith(".SF")) hasSf = true;
                if (n.startsWith("META-INF/") && (n.endsWith(".RSA") || n.endsWith(".EC") || n.endsWith(".DSA"))) {
                    hasRsa = true;
                }
            }
            return hasManifest && hasSf && hasRsa;
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] generatePkcs7Signature(byte[] sfBytes,
                                                 KeystoreManager.LoadedSigningMaterial material) throws Exception {
        CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA")
                .build(material.privateKey);
        gen.addSignerInfoGenerator(
                new JcaSignerInfoGeneratorBuilder(
                        new JcaDigestCalculatorProviderBuilder().build()
                ).setDirectSignature(true).build(signer, material.certChain.get(0))
        );
        gen.addCertificates(new JcaCertStore(material.certChain));
        CMSSignedData signedData = gen.generate(new CMSProcessableByteArray(sfBytes), false);
        return signedData.getEncoded();
    }

    private static void writeZipEntry(ZipOutputStream zos, String name, byte[] data) throws Exception {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(data);
        zos.closeEntry();
    }

    private static String digestSectionB64(byte[] bytes) throws Exception {
        return digestB64(bytes);
    }

    private static String digestB64(byte[] bytes) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return org.bouncycastle.util.encoders.Base64.toBase64String(md.digest(bytes));
    }

    private static String sanitizeAliasForMetaInf(String alias) {
        if (alias == null || alias.trim().isEmpty()) return "UPLOAD";
        String clean = alias.toUpperCase(Locale.US).replaceAll("[^A-Z0-9_-]", "_");
        if (clean.length() > 8) clean = clean.substring(0, 8);
        return clean.isEmpty() ? "UPLOAD" : clean;
    }
}
