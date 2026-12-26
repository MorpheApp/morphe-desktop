/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Copies APK signatures from an original APK (or the base APK of a split bundle) onto a rebuilt APK.
 *
 * Preserves:
 * - v1 (JAR) signatures: `META-INF/MANIFEST.MF` and `.SF`, `.RSA`, `.DSA`, `.EC` files in `META-INF`
 * - v2 / v3 / v3.1 signatures: the raw APK Signing Block (including any additional block IDs)
 *
 * This does not produce a valid cryptographic signature for modified contents; it preserves the
 * original signature metadata for rooted devices with signature verification disabled.
 */
object ApkSignatureCopier {
    private const val EOCD_SIGNATURE = 0x06054b50
    private const val EOCD_MIN_SIZE = 22
    private const val EOCD_MAX_COMMENT_LENGTH = 65535
    private const val EOCD_CENTRAL_DIR_OFFSET = 16
    private const val SIGNING_BLOCK_FOOTER_SIZE = 24
    private const val SIGNING_BLOCK_MIN_TOTAL_SIZE = 32L
    private const val MAX_UNSIGNED_INT = 0xFFFF_FFFFL
    private const val SO_ALIGNMENT = 4096
    private const val DEFAULT_STORED_ALIGNMENT = 4

    private val SIGNING_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
    private val V1_CERT_EXTENSIONS = setOf("rsa", "dsa", "ec")

    /** Summary of which signature schemes were copied onto the target APK. */
    data class CopyResult(
        val hasV1: Boolean,
        val hasSigningBlock: Boolean,
    ) {
        val copiedAny: Boolean get() = hasV1 || hasSigningBlock

        fun describe(): String = buildList {
            if (hasV1) add("v1")
            if (hasSigningBlock) add("v2/v3")
        }.joinToString(", ")
    }

    private data class ZipOffsets(
        val eocdOffset: Long,
        val centralDirOffset: Long,
        val signingBlockStart: Long?,
    )

    private data class ExtractedSignatures(
        val v1Entries: List<Pair<String, ByteArray>>,
        val signingBlock: ByteArray?,
    )

    /**
     * Copies v1 (JAR) signature entries and the v2/v3 APK Signing Block from [sourceApk] onto
     * [targetApk]. If [sourceApk] is a split bundle, extracts from its base APK entry.
     */
    fun copySignatures(sourceApk: File, targetApk: File): CopyResult {
        val extracted = if (BundleFormats.isBundle(sourceApk)) {
            extractFromBundle(sourceApk)
        } else {
            extractFromApk(sourceApk)
        }

        val hasV1 = extracted.v1Entries.isNotEmpty()
        val hasSigningBlock = extracted.signingBlock != null

        if (hasV1) {
            writeV1Entries(targetApk, extracted.v1Entries)
        }
        if (extracted.signingBlock != null) {
            writeSigningBlock(targetApk, extracted.signingBlock)
        }

        return CopyResult(hasV1 = hasV1, hasSigningBlock = hasSigningBlock)
    }

    /** Extracts the raw APK Signing Block from [sourceApk], or null if none exists. */
    fun extractSigningBlock(sourceApk: File): ByteArray? =
        if (BundleFormats.isBundle(sourceApk)) {
            extractFromBundle(sourceApk).signingBlock
        } else {
            extractSigningBlockFromApk(sourceApk)
        }

    /** Returns true if [entryName] is a JAR (v1) signature entry under `META-INF/`. */
    internal fun isV1SignatureEntry(entryName: String): Boolean {
        if (!entryName.startsWith("META-INF/", ignoreCase = true)) return false
        val fileName = entryName.substringAfter('/')
        if ('/' in fileName) return false

        val lower = fileName.lowercase()
        if (lower == "manifest.mf") return true
        val ext = lower.substringAfterLast('.', missingDelimiterValue = "")
        return ext == "sf" || ext in V1_CERT_EXTENSIONS
    }

    private fun extractFromBundle(bundleFile: File): ExtractedSignatures {
        ZipFile(bundleFile).use { zip ->
            val apkEntries = zip.entries().toList()
                .filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }
            val baseEntry = apkEntries.firstOrNull { it.name.equals("base.apk", ignoreCase = true) }
                ?: apkEntries.firstOrNull { it.name.substringAfterLast('/').equals("base.apk", ignoreCase = true) }
                ?: apkEntries.firstOrNull { it.name.substringAfterLast('/').contains("base", ignoreCase = true) }
                ?: apkEntries.maxByOrNull { it.size }
                ?: return ExtractedSignatures(emptyList(), null)

            val tempApk = Files.createTempFile("morphe-sig-src-", ".apk").toFile()
            try {
                zip.getInputStream(baseEntry).use { input ->
                    tempApk.outputStream().use { output -> input.copyTo(output) }
                }
                return extractFromApk(tempApk)
            } finally {
                tempApk.delete()
            }
        }
    }

    private fun extractFromApk(apkFile: File): ExtractedSignatures {
        val v1Entries = extractV1EntriesFromApk(apkFile)
        val signingBlock = extractSigningBlockFromApk(apkFile)
        return ExtractedSignatures(v1Entries = v1Entries, signingBlock = signingBlock)
    }

    internal fun extractV1EntriesFromApk(apkFile: File): List<Pair<String, ByteArray>> {
        ZipFile(apkFile).use { zip ->
            return zip.entries().toList()
                .filter { !it.isDirectory && isV1SignatureEntry(it.name) }
                .map { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
        }
    }

    internal fun extractSigningBlockFromApk(apkFile: File): ByteArray? {
        RandomAccessFile(apkFile, "r").use { raf ->
            val offsets = findZipOffsets(raf) ?: return null
            val blockStart = offsets.signingBlockStart ?: return null
            val blockLength = offsets.centralDirOffset - blockStart
            if (blockLength <= 0 || blockLength > Int.MAX_VALUE) return null

            val bytes = ByteArray(blockLength.toInt())
            raf.seek(blockStart)
            raf.readFully(bytes)
            return bytes
        }
    }

    private fun writeV1Entries(targetApk: File, v1Entries: List<Pair<String, ByteArray>>) {
        val tempFile = Files.createTempFile(targetApk.parentFile?.toPath(), "morphe-sig-v1-", ".apk").toFile()
        try {
            var currentOffset = 0L
            ZipFile(targetApk).use { sourceZip ->
                ZipOutputStream(tempFile.outputStream().buffered()).use { zos ->
                    // Copy existing entries, dropping any v1 signature entries so they are replaced cleanly.
                    for (entry in sourceZip.entries()) {
                        if (isV1SignatureEntry(entry.name)) continue

                        val data = sourceZip.getInputStream(entry).use { it.readBytes() }
                        val outEntry = ZipEntry(entry.name).apply {
                            time = entry.time
                            method = entry.method
                            if (method == ZipEntry.STORED) {
                                size = data.size.toLong()
                                compressedSize = data.size.toLong()
                                crc = crc32(data)
                                val alignment = if (entry.name.endsWith(".so", ignoreCase = true)) {
                                    SO_ALIGNMENT
                                } else {
                                    DEFAULT_STORED_ALIGNMENT
                                }
                                val headerEnd = currentOffset + 30 + entry.name.toByteArray(Charsets.UTF_8).size
                                val pad = ((alignment - (headerEnd % alignment)) % alignment).toInt()
                                if (pad > 0) extra = ByteArray(pad)
                            }
                        }
                        val extraLen = outEntry.extra?.size ?: 0
                        zos.putNextEntry(outEntry)
                        zos.write(data)
                        zos.closeEntry()
                        val nameLen = entry.name.toByteArray(Charsets.UTF_8).size
                        currentOffset += 30L + nameLen + extraLen + outEntry.compressedSize.coerceAtLeast(0L)
                    }

                    // Append v1 signature entries from the original APK.
                    for ((name, data) in v1Entries) {
                        val outEntry = ZipEntry(name).apply {
                            method = ZipEntry.DEFLATED
                        }
                        zos.putNextEntry(outEntry)
                        zos.write(data)
                        zos.closeEntry()
                    }
                }
            }

            Files.move(tempFile.toPath(), targetApk.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    internal fun writeSigningBlock(targetApk: File, signingBlock: ByteArray) {
        val tempFile = Files.createTempFile(targetApk.parentFile?.toPath(), "morphe-sig-", ".apk").toFile()
        try {
            RandomAccessFile(targetApk, "r").use { input ->
                val fileLength = input.length()
                val offsets = findZipOffsets(input)
                    ?: throw IllegalArgumentException("Target APK is missing a valid ZIP End of Central Directory record")

                val splicePoint = offsets.signingBlockStart ?: offsets.centralDirOffset
                val newCentralDirOffset = splicePoint + signingBlock.size
                require(newCentralDirOffset in 0..MAX_UNSIGNED_INT) {
                    "APK central directory offset overflows 32-bit ZIP limit after inserting signing block"
                }

                RandomAccessFile(tempFile, "rw").use { output ->
                    output.setLength(0L)
                    copyRange(input, output, 0L, splicePoint)
                    output.write(signingBlock)

                    val cdOffsetFieldPos = offsets.eocdOffset + EOCD_CENTRAL_DIR_OFFSET
                    copyRange(input, output, offsets.centralDirOffset, cdOffsetFieldPos - offsets.centralDirOffset)

                    val offsetBytes = ByteBuffer.allocate(4)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .putInt(newCentralDirOffset.toInt())
                        .array()
                    output.write(offsetBytes)

                    val afterOffsetField = cdOffsetFieldPos + 4
                    copyRange(input, output, afterOffsetField, fileLength - afterOffsetField)
                }
            }

            Files.move(tempFile.toPath(), targetApk.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun crc32(data: ByteArray): Long = CRC32().apply { update(data) }.value

    private fun copyRange(input: RandomAccessFile, output: RandomAccessFile, start: Long, length: Long) {
        if (length <= 0) return
        input.seek(start)
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        while (remaining > 0) {
            val toRead = minOf(remaining, buffer.size.toLong()).toInt()
            val read = input.read(buffer, 0, toRead)
            if (read == -1) {
                throw IllegalStateException("Unexpected end of APK while copying bytes")
            }
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    private fun findZipOffsets(raf: RandomAccessFile): ZipOffsets? {
        val fileLength = raf.length()
        if (fileLength < EOCD_MIN_SIZE) return null

        val searchStart = maxOf(0L, fileLength - EOCD_MIN_SIZE - EOCD_MAX_COMMENT_LENGTH)
        val tailLength = (fileLength - searchStart).toInt()
        val tail = ByteArray(tailLength)
        raf.seek(searchStart)
        raf.readFully(tail)

        val buf = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
        var eocdRelative = -1
        for (i in tailLength - EOCD_MIN_SIZE downTo 0) {
            if (buf.getInt(i) == EOCD_SIGNATURE) {
                val commentLen = buf.getShort(i + 20).toInt() and 0xFFFF
                if (i + EOCD_MIN_SIZE + commentLen == tailLength) {
                    eocdRelative = i
                    break
                }
            }
        }
        if (eocdRelative == -1) return null

        val eocdOffset = searchStart + eocdRelative
        val centralDirOffset = buf.getInt(eocdRelative + EOCD_CENTRAL_DIR_OFFSET).toLong() and MAX_UNSIGNED_INT
        if (centralDirOffset > eocdOffset) return null

        val signingBlockStart = findSigningBlockStart(raf, centralDirOffset)
        return ZipOffsets(
            eocdOffset = eocdOffset,
            centralDirOffset = centralDirOffset,
            signingBlockStart = signingBlockStart,
        )
    }

    private fun findSigningBlockStart(raf: RandomAccessFile, centralDirOffset: Long): Long? {
        if (centralDirOffset < SIGNING_BLOCK_MIN_TOTAL_SIZE) return null

        val footer = ByteArray(SIGNING_BLOCK_FOOTER_SIZE)
        raf.seek(centralDirOffset - SIGNING_BLOCK_FOOTER_SIZE)
        raf.readFully(footer)

        for (i in SIGNING_BLOCK_MAGIC.indices) {
            if (footer[8 + i] != SIGNING_BLOCK_MAGIC[i]) return null
        }

        val sizeInFooter = ByteBuffer.wrap(footer, 0, 8).order(ByteOrder.LITTLE_ENDIAN).long
        if (sizeInFooter < SIGNING_BLOCK_FOOTER_SIZE || sizeInFooter > Long.MAX_VALUE - 8) return null

        val totalSize = sizeInFooter + 8
        val blockStart = centralDirOffset - totalSize
        if (blockStart < 0) return null

        val header = ByteArray(8)
        raf.seek(blockStart)
        raf.readFully(header)
        val sizeInHeader = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).long
        if (sizeInHeader != sizeInFooter) return null

        return blockStart
    }
}
