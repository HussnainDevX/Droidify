package com.hussainkhan.droidify.signing;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.models.KeystoreInfo;
import com.hussainkhan.droidify.storage.FileManager;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class KeystoreManager {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String MASTER_ALIAS = "droidify_cred_aes_key";
    private static final String CRED_PREFS = "droidify_secure_creds";

    private final Context context;
    private final ProjectDatabase db;
    private final FileManager fileManager;

    public static class LoadedSigningMaterial {
        public PrivateKey privateKey;
        public List<X509Certificate> certChain;
        public String alias;
    }

    public KeystoreManager(Context context) {
        this.context = context.getApplicationContext();
        this.db = ProjectDatabase.getInstance(this.context);
        this.fileManager = new FileManager(this.context);
    }

    public KeystoreInfo generateKeystore(String name,
                                         String alias,
                                         char[] storePassword,
                                         char[] keyPassword,
                                         int validityYears,
                                         String cn,
                                         String org,
                                         String country,
                                         boolean setAsDefault) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048, new SecureRandom());
        KeyPair keyPair = kpg.generateKeyPair();

        long now = System.currentTimeMillis();
        long validUntil = now + (long) Math.max(1, validityYears) * 365L * 24L * 3600L * 1000L;

        String dn = "CN=" + safeDn(cn, "Hussain Khan")
                + ", O=" + safeDn(org, "Droidify Studio")
                + ", C=" + safeDn(country, "PK");
        X500Name issuer = new X500Name(dn);
        BigInteger serial = new BigInteger(64, new SecureRandom());

        X509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
                issuer, serial, new Date(now - 60000L), new Date(validUntil), issuer, keyPair.getPublic());
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate());
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(certBuilder.build(signer));

        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setKeyEntry(alias, keyPair.getPrivate(), keyPassword, new Certificate[]{cert});

        String id = UUID.randomUUID().toString();
        String safeFile = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeFile.isEmpty()) safeFile = "release_key";
        File outFile = new File(fileManager.getKeystoresRoot(), safeFile + "_" + id.substring(0, 6) + ".p12");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            ks.store(fos, storePassword);
        }

        KeystoreInfo info = buildInfo(id, name, outFile, alias, "PKCS12", cert, setAsDefault);
        db.upsertKeystore(info);
        saveEncryptedPasswords(id, storePassword, keyPassword);
        return info;
    }

    public KeystoreInfo importKeystore(File sourceFile,
                                       String displayName,
                                       String preferredAlias,
                                       char[] storePassword,
                                       char[] keyPassword,
                                       boolean setAsDefault) throws Exception {
        byte[] bytes = fileManager.readAllBytes(new FileInputStream(sourceFile));
        String[] types = {"PKCS12", "JKS", "BKS"};
        KeyStore loaded = null;
        String usedType = "PKCS12";

        for (String type : types) {
            try {
                KeyStore ks = KeyStore.getInstance(type);
                ks.load(new ByteArrayInputStream(bytes), storePassword);
                loaded = ks;
                usedType = type;
                break;
            } catch (Exception ignored) {
            }
        }
        if (loaded == null) {
            throw new IllegalArgumentException("Could not open keystore. Check keystore format and password.");
        }

        String alias = preferredAlias;
        if (alias == null || alias.trim().isEmpty() || !loaded.containsAlias(alias)) {
            Enumeration<String> aliases = loaded.aliases();
            while (aliases.hasMoreElements()) {
                String cand = aliases.nextElement();
                if (loaded.isKeyEntry(cand)) {
                    alias = cand;
                    break;
                }
            }
        }
        if (alias == null || !loaded.isKeyEntry(alias)) {
            throw new IllegalArgumentException("No private key entry found in keystore.");
        }

        Key key = loaded.getKey(alias, keyPassword);
        if (!(key instanceof PrivateKey)) {
            throw new IllegalArgumentException("Key password is invalid or entry is not a PrivateKey.");
        }
        Certificate cert = loaded.getCertificate(alias);
        if (!(cert instanceof X509Certificate)) {
            throw new IllegalArgumentException("Missing X.509 certificate for alias " + alias);
        }

        String id = UUID.randomUUID().toString();
        File dest = new File(fileManager.getKeystoresRoot(), id + "_" + sourceFile.getName());
        fileManager.copyRecursive(sourceFile, dest);

        KeystoreInfo info = buildInfo(id, displayName, dest, alias, usedType, (X509Certificate) cert, setAsDefault);
        db.upsertKeystore(info);
        saveEncryptedPasswords(id, storePassword, keyPassword);
        return info;
    }

    public LoadedSigningMaterial loadSigningMaterial(KeystoreInfo info,
                                                     char[] overrideStorePass,
                                                     char[] overrideKeyPass) throws Exception {
        char[] storePass = overrideStorePass;
        char[] keyPass = overrideKeyPass;
        if (storePass == null || keyPass == null) {
            char[][] saved = loadEncryptedPasswords(info.id);
            if (saved != null) {
                if (storePass == null) storePass = saved[0];
                if (keyPass == null) keyPass = saved[1];
            }
        }
        if (storePass == null || keyPass == null) {
            throw new IllegalStateException("Keystore credentials are required.");
        }

        KeyStore ks = KeyStore.getInstance(info.storeType != null ? info.storeType : "PKCS12");
        try (FileInputStream fis = new FileInputStream(info.filePath)) {
            ks.load(fis, storePass);
        }
        PrivateKey pk = (PrivateKey) ks.getKey(info.alias, keyPass);
        Certificate[] chain = ks.getCertificateChain(info.alias);
        if (pk == null || chain == null || chain.length == 0) {
            throw new IllegalStateException("Failed to extract private key or certificate chain.");
        }
        LoadedSigningMaterial mat = new LoadedSigningMaterial();
        mat.privateKey = pk;
        mat.alias = info.alias;
        mat.certChain = new ArrayList<>();
        for (Certificate c : chain) {
            if (c instanceof X509Certificate) {
                mat.certChain.add((X509Certificate) c);
            }
        }
        return mat;
    }

    public LoadedSigningMaterial getOrCreateDebugSigningMaterial() throws Exception {
        File debugKsFile = new File(fileManager.getKeystoresRoot(), "droidify_debug.p12");
        char[] debugPass = "android".toCharArray();
        String alias = "androiddebugkey";
        KeyStore ks = KeyStore.getInstance("PKCS12");
        if (!debugKsFile.exists()) {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048, new SecureRandom());
            KeyPair kp = kpg.generateKeyPair();
            long now = System.currentTimeMillis();
            X500Name dn = new X500Name("CN=Droidify Debug, O=Android, C=US");
            X509v3CertificateBuilder cb = new JcaX509v3CertificateBuilder(
                    dn, BigInteger.valueOf(now), new Date(now - 60000L),
                    new Date(now + 30L * 365L * 24L * 3600L * 1000L), dn, kp.getPublic());
            ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate());
            X509Certificate cert = new JcaX509CertificateConverter().getCertificate(cb.build(signer));
            ks.load(null, null);
            ks.setKeyEntry(alias, kp.getPrivate(), debugPass, new Certificate[]{cert});
            try (FileOutputStream fos = new FileOutputStream(debugKsFile)) {
                ks.store(fos, debugPass);
            }
        } else {
            try (FileInputStream fis = new FileInputStream(debugKsFile)) {
                ks.load(fis, debugPass);
            }
        }
        LoadedSigningMaterial mat = new LoadedSigningMaterial();
        mat.privateKey = (PrivateKey) ks.getKey(alias, debugPass);
        mat.alias = alias;
        mat.certChain = new ArrayList<>();
        mat.certChain.add((X509Certificate) ks.getCertificate(alias));
        return mat;
    }

    public byte[] createEncryptedBackup(KeystoreInfo info, char[] backupPassword) throws Exception {
        byte[] rawKeystore;
        try (FileInputStream fis = new FileInputStream(info.filePath)) {
            rawKeystore = FileManager.readAllBytes(fis);
        }
        JSONObject payload = new JSONObject();
        payload.put("name", info.name);
        payload.put("alias", info.alias);
        payload.put("storeType", info.storeType);
        payload.put("keystoreB64", Base64.encodeToString(rawKeystore, Base64.NO_WRAP));

        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        SecureRandom sr = new SecureRandom();
        sr.nextBytes(salt);
        sr.nextBytes(iv);

        SecretKey key = deriveKey(backupPassword, salt);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] cipherBytes = cipher.doFinal(payload.toString().getBytes(StandardCharsets.UTF_8));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("DKEY1".getBytes(StandardCharsets.US_ASCII));
        out.write(salt);
        out.write(iv);
        out.write(cipherBytes);
        return out.toByteArray();
    }

    public KeystoreInfo restoreEncryptedBackup(byte[] backupBytes,
                                                 char[] backupPassword,
                                                 char[] storePassword,
                                                 char[] keyPassword) throws Exception {
        if (backupBytes.length < 5 + 16 + 12) {
            throw new IllegalArgumentException("Invalid Droidify encrypted keystore backup.");
        }
        String header = new String(backupBytes, 0, 5, StandardCharsets.US_ASCII);
        if (!"DKEY1".equals(header)) {
            throw new IllegalArgumentException("Unsupported backup format.");
        }
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        System.arraycopy(backupBytes, 5, salt, 0, 16);
        System.arraycopy(backupBytes, 21, iv, 0, 12);
        byte[] cipherBytes = new byte[backupBytes.length - 33];
        System.arraycopy(backupBytes, 33, cipherBytes, 0, cipherBytes.length);

        SecretKey key = deriveKey(backupPassword, salt);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] plain = cipher.doFinal(cipherBytes);

        JSONObject payload = new JSONObject(new String(plain, StandardCharsets.UTF_8));
        byte[] rawKs = Base64.decode(payload.getString("keystoreB64"), Base64.NO_WRAP);
        File temp = File.createTempFile("restore_", ".p12", context.getCacheDir());
        try (FileOutputStream fos = new FileOutputStream(temp)) {
            fos.write(rawKs);
        }
        KeystoreInfo info = importKeystore(
                temp,
                payload.getString("name"),
                payload.getString("alias"),
                storePassword,
                keyPassword,
                true
        );
        temp.delete();
        return info;
    }

    public boolean hasSavedCredentials(String keystoreId) {
        SharedPreferences prefs = context.getSharedPreferences(CRED_PREFS, Context.MODE_PRIVATE);
        return prefs.contains("cred_" + keystoreId);
    }

    public void saveEncryptedPasswords(String keystoreId, char[] storePass, char[] keyPass) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("s", new String(storePass));
            obj.put("k", new String(keyPass));
            SecretKey master = getOrCreateMasterKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, master);
            byte[] iv = cipher.getIV();
            byte[] enc = cipher.doFinal(obj.toString().getBytes(StandardCharsets.UTF_8));
            String stored = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP);
            context.getSharedPreferences(CRED_PREFS, Context.MODE_PRIVATE)
                    .edit().putString("cred_" + keystoreId, stored).apply();
        } catch (Exception ignored) {
        }
    }

    private char[][] loadEncryptedPasswords(String keystoreId) {
        try {
            String stored = context.getSharedPreferences(CRED_PREFS, Context.MODE_PRIVATE)
                    .getString("cred_" + keystoreId, null);
            if (stored == null || !stored.contains(":")) return null;
            String[] parts = stored.split(":", 2);
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] enc = Base64.decode(parts[1], Base64.NO_WRAP);
            SecretKey master = getOrCreateMasterKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, master, new GCMParameterSpec(128, iv));
            byte[] plain = cipher.doFinal(enc);
            JSONObject obj = new JSONObject(new String(plain, StandardCharsets.UTF_8));
            return new char[][]{
                    obj.getString("s").toCharArray(),
                    obj.getString("k").toCharArray()
            };
        } catch (Exception e) {
            return null;
        }
    }

    public void deleteKeystore(KeystoreInfo info) {
        if (info == null) return;
        db.deleteKeystore(info.id);
        context.getSharedPreferences(CRED_PREFS, Context.MODE_PRIVATE)
                .edit().remove("cred_" + info.id).apply();
        if (info.filePath != null) {
            new File(info.filePath).delete();
        }
    }

    private SecretKey getOrCreateMasterKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(MASTER_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry(MASTER_ALIAS, null)).getSecretKey();
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(
                MASTER_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    private SecretKey deriveKey(char[] password, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        PBEKeySpec spec = new PBEKeySpec(password, salt, 65536, 256);
        byte[] secret = factory.generateSecret(spec).getEncoded();
        return new SecretKeySpec(secret, "AES");
    }

    private KeystoreInfo buildInfo(String id, String name, File file, String alias,
                                   String storeType, X509Certificate cert, boolean isDefault) throws Exception {
        KeystoreInfo info = new KeystoreInfo();
        info.id = id;
        info.name = name;
        info.filePath = file.getAbsolutePath();
        info.alias = alias;
        info.storeType = storeType;
        info.subjectDn = cert.getSubjectDN().getName();
        info.sha1 = digestHex(cert.getEncoded(), "SHA-1");
        info.sha256 = digestHex(cert.getEncoded(), "SHA-256");
        info.validFrom = cert.getNotBefore().getTime();
        info.validUntil = cert.getNotAfter().getTime();
        info.createdAt = System.currentTimeMillis();
        info.isDefault = isDefault;
        return info;
    }

    public static String digestHex(byte[] data, String algo) throws Exception {
        MessageDigest md = MessageDigest.getInstance(algo);
        byte[] digest = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digest.length; i++) {
            if (i > 0) sb.append(':');
            sb.append(String.format(Locale.US, "%02X", digest[i] & 0xFF));
        }
        return sb.toString();
    }

    private String safeDn(String val, String fallback) {
        String s = (val == null || val.trim().isEmpty()) ? fallback : val.trim();
        return s.replace(",", " ").replace("=", " ");
    }
}
