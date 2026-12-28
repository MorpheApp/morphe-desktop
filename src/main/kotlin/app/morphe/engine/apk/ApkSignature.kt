/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.patcher.apk.SplitArchive
import com.reandroid.archive.ArchiveFile
import com.reandroid.archive.ByteInputSource
import com.reandroid.archive.block.ApkSignatureBlock
import com.reandroid.archive.block.SignatureId
import com.reandroid.archive.writer.ApkFileWriter
import com.reandroid.archive.writer.ZipAligner
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipFile

/**
 * The signature of an APK: its v1 signature files, and the APK Signing Block that holds its v2 and
 * later signatures.
 *
 * Once written to a patched APK the signature no longer matches the contents, so such an APK only
 * installs on a device with signature verification disabled.
 */
class ApkSignature private constructor(
    private val v1Files: Map<String, ByteArray>,
    private val signingBlock: ApkSignatureBlock?,
) {
    /** The names of the signature schemes the APK is signed with, such as `v1` and `v2`. */
    val schemes: List<String> = buildList {
        // A manifest without a signature file is not a signature
        if (v1Files.keys.any { it.endsWith(".SF", ignoreCase = true) }) add("v1")
        BLOCK_SCHEMES.forEach { [id, name] ->
            if (signingBlock?.getSignature(id) != null) add(name)
        }
    }

    /** Replaces the signature of [apk], if it has any, with this one. Its other entries are copied as they are. */
    fun writeTo(apk: File) {
        val signedApk = File.createTempFile("signed", ".apk", apk.absoluteFile.parentFile)
        try {
            ArchiveFile(apk).use { archive ->
                val entries = archive.getInputSources { it.isFile && !it.name.matches(V1_FILE_NAME) }
                val signatureFiles = v1Files.map { [name, bytes] -> ByteInputSource(bytes, name) }
                ApkFileWriter(signedApk, entries + signatureFiles).use { writer ->
                    writer.zipAligner = ZipAligner().apply {
                        setDefaultAlignment(DEFAULT_ALIGNMENT)
                        setFileAlignment({ it.endsWith(".so") }, LIBRARY_ALIGNMENT)
                    }
                    writer.apkSignatureBlock = signingBlock
                    writer.write()
                }
            }
            Files.move(signedApk.toPath(), apk.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            signedApk.delete()
        }
    }

    companion object {
        private val V1_FILE_NAME =
            Regex("""META-INF/(?:MANIFEST\.MF|[^/]+\.(?:SF|RSA|DSA|EC)|SIG-[^/]*)""", RegexOption.IGNORE_CASE)

        private val BLOCK_SCHEMES = listOf(SignatureId.V2 to "v2", SignatureId.V3 to "v3", SignatureId.V31 to "v3.1")

        // The alignment the patcher writes APKs with. Devices with 16 KiB pages only load a stored
        // library that starts at a page.
        private const val DEFAULT_ALIGNMENT = 4
        private const val LIBRARY_ALIGNMENT = 16 * 1024

        /**
         * Reads the signature of [file], or of the base APK if it is a split bundle.
         *
         * @param tempDir Where the base APK of a bundle is extracted to while it is read.
         * @return The signature, or null if the APK is not signed.
         */
        fun read(file: File, tempDir: File): ApkSignature? {
            if (!BundleFormats.isBundle(file)) return readApk(file)

            val baseApk = File.createTempFile("base", ".apk", tempDir)
            try {
                ZipFile(file).use { bundle ->
                    val entry = SplitArchive.baseModule(bundle) ?: return null
                    bundle.getInputStream(entry).use { input ->
                        baseApk.outputStream().use { input.copyTo(it) }
                    }
                }
                return readApk(baseApk)
            } finally {
                baseApk.delete()
            }
        }

        private fun readApk(apk: File): ApkSignature? = ArchiveFile(apk).use { archive ->
            val v1Files = archive.getInputSources { it.isFile && it.name.matches(V1_FILE_NAME) }
                .associate { source -> source.name to source.openStream().use { it.readBytes() } }
            ApkSignature(v1Files, archive.apkSignatureBlock).takeIf { it.schemes.isNotEmpty() }
        }
    }
}
