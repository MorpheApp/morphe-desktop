/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class ApkSignatureCopierTest {
    private fun createMinimalApk(
        file: File,
        entries: Map<String, ByteArray> = mapOf("classes.dex" to byteArrayOf(1, 2, 3, 4)),
    ) {
        ZipOutputStream(file.outputStream()).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content)
                zos.closeEntry()
            }
        }
    }

    private fun buildSigningBlock(payload: ByteArray): ByteArray {
        val sizeField = payload.size.toLong() + 24L
        val totalSize = sizeField.toInt() + 8
        return ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(sizeField)
            put(payload)
            putLong(sizeField)
            put("APK Sig Block 42".toByteArray(Charsets.US_ASCII))
        }.array()
    }

    @Test
    fun `extractSigningBlock returns null when APK has no signing block`(@TempDir tempDir: Path) {
        val apk = tempDir.resolve("unsigned.apk").toFile()
        createMinimalApk(apk)

        assertNull(ApkSignatureCopier.extractSigningBlock(apk))
    }

    @Test
    fun `copySignatures returns false when source APK has no signatures`(@TempDir tempDir: Path) {
        val source = tempDir.resolve("source.apk").toFile()
        val target = tempDir.resolve("target.apk").toFile()
        createMinimalApk(source)
        createMinimalApk(target)

        val result = ApkSignatureCopier.copySignatures(source, target)
        assertFalse(result.copiedAny)
        assertFalse(result.hasV1)
        assertFalse(result.hasSigningBlock)
    }

    @Test
    fun `copySignatures copies both v1 entries and v2-v3 signing block`(@TempDir tempDir: Path) {
        val source = tempDir.resolve("source.apk").toFile()
        val target = tempDir.resolve("target.apk").toFile()
        val manifest = "Manifest-Version: 1.0\r\n".toByteArray(Charsets.UTF_8)
        val sf = "Signature-Version: 1.0\r\n".toByteArray(Charsets.UTF_8)
        val rsa = byteArrayOf(0x30, 0x82.toByte(), 0x01, 0x02)
        val signingBlock = buildSigningBlock("test-sig-payload".toByteArray(Charsets.US_ASCII))

        createMinimalApk(
            source,
            mapOf(
                "AndroidManifest.xml" to byteArrayOf(9, 8, 7),
                "META-INF/MANIFEST.MF" to manifest,
                "META-INF/CERT.SF" to sf,
                "META-INF/CERT.RSA" to rsa,
                "META-INF/services/keep.ignored" to byteArrayOf(5, 6),
            ),
        )
        ApkSignatureCopier.writeSigningBlock(source, signingBlock)

        val targetContent = "patched-dex-content".toByteArray(Charsets.US_ASCII)
        createMinimalApk(target, mapOf("classes.dex" to targetContent))

        val result = ApkSignatureCopier.copySignatures(source, target)
        assertTrue(result.copiedAny)
        assertTrue(result.hasV1)
        assertTrue(result.hasSigningBlock)
        assertEquals("v1, v2/v3", result.describe())

        val copiedBlock = ApkSignatureCopier.extractSigningBlock(target)
        assertNotNull(copiedBlock)
        assertContentEquals(signingBlock, copiedBlock)

        ZipFile(target).use { zip ->
            assertContentEquals(targetContent, zip.getInputStream(zip.getEntry("classes.dex")).readBytes())
            assertContentEquals(manifest, zip.getInputStream(zip.getEntry("META-INF/MANIFEST.MF")).readBytes())
            assertContentEquals(sf, zip.getInputStream(zip.getEntry("META-INF/CERT.SF")).readBytes())
            assertContentEquals(rsa, zip.getInputStream(zip.getEntry("META-INF/CERT.RSA")).readBytes())
            assertNull(zip.getEntry("META-INF/services/keep.ignored"))
        }
    }

    @Test
    fun `copySignatures copies v1 only when source has no signing block`(@TempDir tempDir: Path) {
        val source = tempDir.resolve("source.apk").toFile()
        val target = tempDir.resolve("target.apk").toFile()
        val manifest = "Manifest-Version: 1.0\r\n".toByteArray(Charsets.UTF_8)

        createMinimalApk(source, mapOf("META-INF/MANIFEST.MF" to manifest))
        createMinimalApk(target)

        val result = ApkSignatureCopier.copySignatures(source, target)
        assertTrue(result.copiedAny)
        assertTrue(result.hasV1)
        assertFalse(result.hasSigningBlock)
        assertEquals("v1", result.describe())
    }

    @Test
    fun `copySignatures replaces existing signing block without duplicating`(@TempDir tempDir: Path) {
        val source = tempDir.resolve("source.apk").toFile()
        val target = tempDir.resolve("target.apk").toFile()
        val oldBlock = buildSigningBlock("old".toByteArray(Charsets.US_ASCII))
        val newBlock = buildSigningBlock("new-replacement-payload".toByteArray(Charsets.US_ASCII))

        createMinimalApk(source)
        ApkSignatureCopier.writeSigningBlock(source, newBlock)

        createMinimalApk(target)
        ApkSignatureCopier.writeSigningBlock(target, oldBlock)
        val sizeWithOld = target.length()

        val result = ApkSignatureCopier.copySignatures(source, target)
        assertTrue(result.hasSigningBlock)
        assertFalse(result.hasV1)

        val expectedLength = sizeWithOld - oldBlock.size + newBlock.size
        assertEquals(expectedLength, target.length())
        assertContentEquals(newBlock, ApkSignatureCopier.extractSigningBlock(target))
    }
}
