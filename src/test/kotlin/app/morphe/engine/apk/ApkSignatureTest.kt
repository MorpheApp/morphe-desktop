/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.patcher.apk.ApkUtils
import com.reandroid.archive.ArchiveFile
import com.reandroid.archive.block.SignatureId
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

class ApkSignatureTest {
    @TempDir
    lateinit var tempDir: File

    private val v1Files = mapOf(
        "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\n".toByteArray(),
        "META-INF/CERT.SF" to "Signature-Version: 1.0\r\n".toByteArray(),
        "META-INF/CERT.RSA" to byteArrayOf(0x30, 0x02, 0x01),
    )

    @Test
    fun `an unsigned APK has no signature`() {
        assertNull(ApkSignature.read(writeApk("unsigned.apk"), tempDir))

        val manifestOnly = writeApk("manifest.apk", v1Files.filterKeys { it.endsWith(".MF") })
        assertNull(ApkSignature.read(manifestOnly, tempDir))
    }

    @Test
    fun `the signature replaces the one of the patched APK`() {
        val original = writeApk("original.apk", v1Files + ("META-INF/original.txt" to byteArrayOf(1))).also(::sign)
        val contents = mapOf("classes.dex" to ByteArray(5000) { it.toByte() }, "META-INF/services/a" to byteArrayOf(2))
        val patched = writeApk("patched.apk", contents + ("META-INF/OTHER.SF" to byteArrayOf(3))).also(::sign)

        val signature = assertNotNull(ApkSignature.read(original, tempDir))
        assertEquals(listOf("v1", "v2"), signature.schemes)
        signature.writeTo(patched)

        assertContentEquals(v2Signature(original), v2Signature(patched))
        val entries = readEntries(patched)
        assertEquals(
            buildSet {
                addAll(contents.keys)
                addAll(v1Files.keys)
                add(AndroidManifestBlock.FILE_NAME)
            },
            entries.keys,
        )
        (contents + v1Files).forEach { [name, bytes] -> assertContentEquals(bytes, entries[name], name) }
        assertEquals(setOf(original, patched, keystore), tempDir.listFiles().orEmpty().toSet(), "leftover files")
    }

    @Test
    fun `stored entries stay aligned`() {
        val library = "lib/arm64-v8a/libtest.so"
        val patched = writeApk(
            "patched.apk",
            mapOf("classes.dex" to ByteArray(5000), "assets/a" to ByteArray(77)),
            stored = mapOf(library to ByteArray(333) { 1 }, "resources.arsc" to ByteArray(50) { 2 }),
        )

        assertNotNull(ApkSignature.read(writeApk("original.apk", v1Files), tempDir)).writeTo(patched)

        ArchiveFile(patched).use { archive ->
            val offsets = archive.iterator().asSequence().associate { it.name to it.fileOffset }
            assertEquals(0L, offsets.getValue(library) % (16 * 1024))
            assertEquals(0L, offsets.getValue("resources.arsc") % 4)
        }
    }

    @Test
    fun `the signature of a bundle is the one of its base APK`() {
        val base = writeApk("base.apk", v1Files)
        val bundle = writeZip(
            "app.apkm",
            mapOf("database.apk" to writeApk("feature.apk").readBytes(), "base-master.apk" to base.readBytes()),
        )

        assertEquals(listOf("v1"), ApkSignature.read(bundle, tempDir)?.schemes)
    }

    private val keystore get() = File(tempDir, "test.keystore")

    private fun sign(apk: File) =
        ApkUtils.signApk(apk, apk, "Test", ApkUtils.KeyStoreDetails(keystore, alias = "test", password = "test"))

    private fun v2Signature(apk: File): ByteArray =
        ArchiveFile(apk).use { it.apkSignatureBlock.getSignature(SignatureId.V2).bytes }

    private fun readEntries(apk: File): Map<String, ByteArray> = ZipFile(apk).use { zip ->
        zip.entries().asSequence().associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
    }

    private fun writeApk(
        name: String,
        entries: Map<String, ByteArray> = emptyMap(),
        stored: Map<String, ByteArray> = emptyMap(),
    ): File {
        val manifest = AndroidManifestBlock().apply {
            packageName = "com.example"
            refresh()
        }
        return writeZip(name, mapOf(AndroidManifestBlock.FILE_NAME to manifest.bytes) + entries, stored)
    }

    private fun writeZip(
        name: String,
        entries: Map<String, ByteArray>,
        stored: Map<String, ByteArray> = emptyMap(),
    ): File = File(tempDir, name).apply {
        ZipOutputStream(outputStream()).use { zip ->
            (entries + stored).forEach { [entryName, bytes] ->
                val entry = ZipEntry(entryName)
                if (entryName in stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }
}
