package com.example

import com.hussainkhan.droidify.builders.ArscEditor
import com.hussainkhan.droidify.builders.AxmlEditor
import com.hussainkhan.droidify.builders.ProtoBundleEditor
import com.hussainkhan.droidify.builders.ZipAligner
import com.hussainkhan.droidify.managers.TemplateManager
import com.hussainkhan.droidify.models.DroidifyProject
import com.hussainkhan.droidify.permissions.PermissionManager
import com.hussainkhan.droidify.signing.KeystoreManager
import com.hussainkhan.droidify.signing.SigningManager
import com.hussainkhan.droidify.utils.ValidationUtils
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Date
import java.util.LinkedHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DroidifyEngineUnitTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun registerBc() {
            if (Security.getProvider("BC") == null) {
                Security.insertProviderAt(BouncyCastleProvider(), 1)
            }
        }

        private fun locateToolchainFile(name: String): File {
            val candidates = listOf(
                File("src/main/assets/toolchain/$name"),
                File("app/src/main/assets/toolchain/$name")
            )
            return candidates.firstOrNull { it.exists() }
                ?: error("Could not locate toolchain asset: $name")
        }

        private fun readZipEntries(zipFile: File): Map<String, ByteArray> {
            val map = LinkedHashMap<String, ByteArray>()
            ZipInputStream(zipFile.inputStream()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val baos = ByteArrayOutputStream()
                        zis.copyTo(baos)
                        map[entry.name] = baos.toByteArray()
                    }
                    zis.closeEntry()
                }
            }
            return map
        }

        private fun generateTestSigningMaterial(alias: String = "upload"): KeystoreManager.LoadedSigningMaterial {
            val kpg = KeyPairGenerator.getInstance("RSA")
            kpg.initialize(2048, SecureRandom())
            val kp = kpg.generateKeyPair()
            val now = System.currentTimeMillis()
            val issuer = X500Name("CN=Hussain Khan, O=Droidify Studio, C=PK")
            val certBuilder = JcaX509v3CertificateBuilder(
                issuer,
                BigInteger(64, SecureRandom()),
                Date(now - 60_000L),
                Date(now + 25L * 365L * 24L * 3600L * 1000L),
                issuer,
                kp.public
            )
            val signer = JcaContentSignerBuilder("SHA256withRSA").build(kp.private)
            val cert: X509Certificate = JcaX509CertificateConverter().getCertificate(certBuilder.build(signer))

            return KeystoreManager.LoadedSigningMaterial().apply {
                this.alias = alias
                this.privateKey = kp.private
                this.certChain = listOf(cert)
            }
        }
    }

    @Test
    fun validationAndPermissionsArePlayCompliant() {
        assertTrue(ValidationUtils.isValidPackageName("com.hussainkhan.myapp"))
        assertFalse(ValidationUtils.isValidPackageName("myapp"))
        assertFalse(ValidationUtils.isValidPackageName("com.123bad.app"))

        val issues = ValidationUtils.lintCode("index.html", "<html><body><script></body></html>")
        assertTrue(issues.any { it.contains("Mismatched <script>") })

        val catalog = PermissionManager.getCatalog()
        assertTrue(catalog.size >= 18)
        assertTrue(catalog.any { it.category == "Firebase" && it.key == "FIREBASE_FCM" })
        assertTrue(catalog.any { it.category == "Firebase" && it.key == "FIREBASE_ANALYTICS" })
        assertTrue(catalog.any { it.category == "Firebase" && it.key == "FIREBASE_AUTH_DB" })
        assertTrue(catalog.any { it.category == "Firebase" && it.key == "FIREBASE_STORAGE" })

        val firebasePerms = PermissionManager.resolveManifestPermissions(
            listOf("FIREBASE_FCM", "FIREBASE_ANALYTICS", "FIREBASE_AUTH_DB", "FIREBASE_STORAGE")
        )
        assertTrue(firebasePerms.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(firebasePerms.contains("android.permission.WAKE_LOCK"))
        assertTrue(firebasePerms.contains("com.google.android.gms.permission.AD_ID"))
        assertTrue(firebasePerms.contains("android.permission.INTERNET"))

        val perms = PermissionManager.resolveManifestPermissions(catalog.map { it.key })
        assertFalse(perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(perms.contains("android.permission.QUERY_ALL_PACKAGES"))
        assertFalse(perms.contains("android.permission.SYSTEM_ALERT_WINDOW"))

        val templates = TemplateManager.getTemplates()
        assertTrue(templates.size >= 4)
        assertTrue(templates.all { it.files.containsKey("index.html") })
    }

    @Test
    fun apkAndAabOfflineBuildPipelineProducesValidSignedPackages() {
        val baseEntries = readZipEntries(locateToolchainFile("host_base.apk"))
        val protoEntries = readZipEntries(locateToolchainFile("host_proto_base.apk"))
        val dexBytes = locateToolchainFile("host_classes.dex").readBytes()

        val project = DroidifyProject().apply {
            id = "proj-1"
            name = "ShopKart Mobile"
            packageName = "com.hussainkhan.shopkart"
            versionName = "2.1.0"
            versionCode = 21
            minSdk = 24
            targetSdk = 36
            hardwareAccelerated = true
            selectedPermissions.addAll(listOf("INTERNET", "CAMERA", "LOCATION_FINE"))
        }
        val manifestPerms = PermissionManager.resolveManifestPermissions(project.selectedPermissions)
        val signingMaterial = generateTestSigningMaterial("upload")
        val expectedSha256 = KeystoreManager.digestHex(signingMaterial.certChain[0].encoded, "SHA-256")

        // 1. Compile and Sign Real APK
        val patchedManifest = AxmlEditor.patchManifest(
            baseEntries["AndroidManifest.xml"]!!,
            project.packageName,
            project.versionCode,
            project.versionName,
            project.minSdk,
            project.targetSdk,
            project.hardwareAccelerated,
            manifestPerms
        )
        val patchedArsc = ArscEditor.patchResourcesArsc(
            baseEntries["resources.arsc"]!!,
            project.name,
            project.packageName
        )

        val apkEntries = LinkedHashMap<String, ByteArray>()
        baseEntries.filterKeys { it.startsWith("res/") }.forEach { (k, v) -> apkEntries[k] = v }
        apkEntries["AndroidManifest.xml"] = patchedManifest
        apkEntries["resources.arsc"] = patchedArsc
        apkEntries["classes.dex"] = dexBytes
        val configJson = "{\"appName\":\"ShopKart Mobile\",\"packageName\":\"com.hussainkhan.shopkart\",\"entryFile\":\"index.html\"}"
        apkEntries["assets/droidify_config.json"] = configJson.toByteArray(StandardCharsets.UTF_8)
        apkEntries["assets/www/index.html"] =
            "<!DOCTYPE html><html><body><h1>ShopKart</h1></body></html>".toByteArray(StandardCharsets.UTF_8)

        val tmpDir = java.nio.file.Files.createTempDirectory("droidify_build_test").toFile()
        try {
            val unsignedApk = File(tmpDir, "unsigned.apk")
            val signedApk1 = File(tmpDir, "signed1.apk")
            val signedApk2 = File(tmpDir, "signed2.apk")
            ZipAligner.writeAlignedApk(unsignedApk, apkEntries, "resources.arsc")
            SigningManager.signApk(unsignedApk, signedApk1, signingMaterial, project.minSdk)
            SigningManager.signApk(unsignedApk, signedApk2, signingMaterial, project.minSdk)

            val verify1 = SigningManager.verifyApk(signedApk1)
            assertTrue("APK verification failed: ${verify1.errorMessage}", verify1.verified)
            assertTrue("Expected v2 APK Signature Scheme verification", verify1.v2Verified)
            assertTrue("Expected v1 JAR signature entries in META-INF", SigningManager.verifyJarSignaturePresence(signedApk1))
            assertEquals(expectedSha256, verify1.signerSha256)

            val verify2 = SigningManager.verifyApk(signedApk2)
            assertTrue(verify2.verified)
            assertEquals("Rebuilding with same keystore must match signer SHA-256", verify1.signerSha256, verify2.signerSha256)

            ZipFile(signedApk1).use { zf ->
                assertNotNull(zf.getEntry("AndroidManifest.xml"))
                assertNotNull(zf.getEntry("resources.arsc"))
                assertNotNull(zf.getEntry("classes.dex"))
                assertNotNull(zf.getEntry("assets/www/index.html"))
                val mUtf16 = String(zf.getInputStream(zf.getEntry("AndroidManifest.xml")).readBytes(), StandardCharsets.UTF_16LE)
                assertTrue(mUtf16.contains("com.hussainkhan.shopkart"))
                assertTrue(mUtf16.contains("android.permission.CAMERA"))
                assertTrue(mUtf16.contains("android.permission.ACCESS_FINE_LOCATION"))
                val arscUtf8 = String(zf.getInputStream(zf.getEntry("resources.arsc")).readBytes(), StandardCharsets.UTF_8)
                assertTrue(arscUtf8.contains("ShopKart Mobile"))
            }

            // If Android SDK aapt2 is installed on host, validate our patched binary APK directly with aapt2!
            val sdkRoot = System.getenv("ANDROID_SDK_ROOT")
            if (!sdkRoot.isNullOrBlank()) {
                val aapt2 = File("$sdkRoot/build-tools/36.0.0/aapt2")
                if (aapt2.exists()) {
                    val proc = ProcessBuilder(aapt2.absolutePath, "dump", "badging", signedApk1.absolutePath)
                        .redirectErrorStream(true)
                        .start()
                    val badging = proc.inputStream.bufferedReader().readText()
                    val exit = proc.waitFor()
                    assertEquals("aapt2 dump badging failed: $badging", 0, exit)
                    assertTrue("aapt2 badging missing package: $badging", badging.contains("name='com.hussainkhan.shopkart'"))
                    assertTrue("aapt2 badging missing versionCode: $badging", badging.contains("versionCode='21'"))
                    assertTrue("aapt2 badging missing versionName: $badging", badging.contains("versionName='2.1.0'"))
                    assertTrue("aapt2 badging missing label: $badging", badging.contains("application-label:'ShopKart Mobile'"))
                    assertTrue("aapt2 badging missing CAMERA perm: $badging", badging.contains("android.permission.CAMERA"))
                }
            }

            // 2. Compile and Sign Real AAB (.aab)
            val bundleConfig = ProtoBundleEditor.buildBundleConfigPb()
            val protoManifest = ProtoBundleEditor.patchProtoManifest(
                protoEntries["AndroidManifest.xml"]!!,
                project.packageName,
                project.versionCode,
                project.versionName,
                project.minSdk,
                project.targetSdk,
                project.hardwareAccelerated,
                manifestPerms
            )
            val protoRes = ProtoBundleEditor.patchProtoResources(
                protoEntries["resources.pb"]!!,
                project.name,
                project.packageName
            )

            val aabEntries = LinkedHashMap<String, ByteArray>()
            aabEntries["BundleConfig.pb"] = bundleConfig
            aabEntries["base/manifest/AndroidManifest.xml"] = protoManifest
            aabEntries["base/resources.pb"] = protoRes
            aabEntries["base/dex/classes.dex"] = dexBytes
            protoEntries.filterKeys { it.startsWith("res/") }.forEach { (k, v) -> aabEntries["base/$k"] = v }
            aabEntries["base/assets/droidify_config.json"] = configJson.toByteArray(StandardCharsets.UTF_8)
            aabEntries["base/assets/www/index.html"] =
                "<!DOCTYPE html><html><body><h1>ShopKart AAB</h1></body></html>".toByteArray(StandardCharsets.UTF_8)

            val unsignedAab = File(tmpDir, "unsigned.aab")
            val signedAab = File(tmpDir, "signed.aab")
            ZipOutputStream(FileOutputStream(unsignedAab)).use { zos ->
                for ((k, v) in aabEntries) {
                    zos.putNextEntry(ZipEntry(k))
                    zos.write(v)
                    zos.closeEntry()
                }
            }
            SigningManager.signBundleOrJarV1(unsignedAab, signedAab, signingMaterial)
            assertTrue(SigningManager.verifyJarSignaturePresence(signedAab))

            ZipFile(signedAab).use { zf ->
                assertNotNull(zf.getEntry("BundleConfig.pb"))
                assertNotNull(zf.getEntry("base/manifest/AndroidManifest.xml"))
                assertNotNull(zf.getEntry("base/resources.pb"))
                assertNotNull(zf.getEntry("base/dex/classes.dex"))
                assertNotNull(zf.getEntry("base/assets/www/index.html"))
                val pm = String(zf.getInputStream(zf.getEntry("base/manifest/AndroidManifest.xml")).readBytes(), StandardCharsets.UTF_8)
                assertTrue(pm.contains("com.hussainkhan.shopkart"))
                assertTrue(pm.contains("android.permission.CAMERA"))
                val pr = String(zf.getInputStream(zf.getEntry("base/resources.pb")).readBytes(), StandardCharsets.UTF_8)
                assertTrue(pr.contains("ShopKart Mobile"))
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
