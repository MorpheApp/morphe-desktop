/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.patcher.patch.PatchBundleManifest
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Output path and filename helpers for patched APKs. */
object ApkOutputNaming {

    private val patchesVersionRegex = Regex("""(\d+\.\d+\.\d+(?:-dev\.\d+)?)""")

    // Spaces and the characters Windows does not allow in file names
    private val appFolderNameUnsafeRegex = Regex("""[ <>:"/\\|?*\x00-\x1F]+""")

    /** Extracts version from an APKMirror-style filename (e.g. `pkg_1.2.3-4.apk` -> `1.2.3`). */
    fun extractApkVersionFromFilename(fileName: String): String? = try {
        val withoutExt = stripKnownExtension(fileName)
        val afterPackage = withoutExt.substringAfter("_")
        afterPackage.substringBefore("-").takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

    /** Extracts package and version from an APKMirror-style filename, with regex fallbacks. */
    fun extractPackageAndVersionFromFilename(fileName: String): Pair<String?, String?> = try {
        val withoutExt = stripKnownExtension(fileName)
        val splitOnUnderscore = withoutExt.split('_', limit = 2)

        val packageCandidate = splitOnUnderscore.getOrNull(0)
        val afterUnderscore = splitOnUnderscore.getOrNull(1)

        val looksLikePackage = packageCandidate != null &&
            packageCandidate.contains('.') &&
            packageCandidate.split('.').all { segment ->
                segment.isNotEmpty() && segment.all { c -> c.isLowerCase() || c.isDigit() || c == '_' }
            }

        val packageName = if (looksLikePackage) packageCandidate else null

        val versionAfterUnderscore = afterUnderscore?.substringBefore('-')?.takeIf { it.isNotBlank() }
        val version = versionAfterUnderscore
            ?: Regex("""\d+\.\d+\.\d+(?:-dev\.\d+)?""").find(withoutExt)?.value
            ?: Regex("""\d+\.\d+(?:\.\d+)?""").find(withoutExt)?.value

        packageName to version
    } catch (_: Exception) {
        null to null
    }

    private fun stripKnownExtension(fileName: String): String {
        for (ext in BundleFormats.SUPPORTED_EXTENSIONS) {
            if (fileName.endsWith(".$ext", ignoreCase = true)) {
                return fileName.dropLast(ext.length + 1)
            }
        }
        return fileName.substringBeforeLast('.')
    }

    /** Extracts version from a `.mpp` filename (e.g. `morphe-patches-1.13.0.mpp` -> `1.13.0`). */
    fun extractPatchesVersion(patchesFileName: String): String? =
        patchesVersionRegex.find(patchesFileName)?.groupValues?.get(1)

    /**
     * Reads the app label from the APK manifest, resolving `@string/...` references.
     * Returns null if missing or unresolvable.
     */
    fun resolveAppDisplayName(apkFile: File): String? =
        ApkInspector.inspect(apkFile)?.applicationLabel?.takeIf { it.isNotBlank() }

    /** How patched APKs are named and where under the output folder they go. */
    data class Format(
        val pattern: String = DEFAULT_PATTERN,
        val folderPerApp: Boolean = true,
        val architectures: Set<String> = emptySet(),
    )

    enum class Token(val key: String) {
        APP("{app}"),
        VERSION("{version}"),
        PATCHES("{patches}"),
        PACKAGE("{package}"),
        ARCH("{arch}"),
        VERSION_CODE("{apkVerCode}"),
        DATE("{date}"),
        TIME("{time}");
    }

    const val DEFAULT_PATTERN = "{app}-{version}-patches-{patches}"
    const val EXTENSION = "apk"

    private val tokenRegex = Regex("""\{[A-Za-z]+}""")
    private val fileNameUnsafeRegex = Regex("""[<>:"/\\|?*\x00-\x1F]+""")
    private val dateFormat = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormat = DateTimeFormatter.ofPattern("HH-mm-ss")

    /** The values a [Format.pattern] is filled with. Blank values drop out with the text before them. */
    data class Values(
        val app: String,
        val version: String?,
        val patches: String?,
        val packageName: String?,
        val architectures: Set<String>,
        val date: LocalDate = LocalDate.now(),
        val time: LocalTime = LocalTime.now(),
        val versionCode: Int? = null,
    )

    /** Tokens in [pattern] that don't match a known [Token]. */
    fun unknownTokens(pattern: String): List<String> =
        tokenRegex.findAll(pattern).map { it.value }
            .filter { token -> Token.entries.none { it.key == token } }
            .toList()

    /**
     * Fills [pattern] with [values]. A token without a value takes the literal text before it along
     * (or after it, when it leads), so `{app}-{version}-patches-{patches}` becomes `App-1.0` when
     * there's no patches version. Falls back to the app name when nothing is left.
     */
    fun fileName(pattern: String, values: Values): String {
        val parts = mutableListOf<Pair<String, Boolean>>()
        var last = 0
        tokenRegex.findAll(pattern).forEach { match ->
            if (match.range.first > last) parts += pattern.substring(last, match.range.first) to false
            parts += (tokenValue(match.value, values) ?: match.value) to true
            last = match.range.last + 1
        }
        if (last < pattern.length) parts += pattern.substring(last) to false

        val kept = parts.toMutableList()
        var i = 0
        while (i < kept.size) {
            val [text, isToken] = kept[i]
            if (isToken && text.isBlank()) {
                kept.removeAt(i)
                when {
                    i > 0 && !kept[i - 1].second -> { kept.removeAt(i - 1); i-- }
                    i < kept.size && !kept[i].second -> kept.removeAt(i)
                }
            } else {
                i++
            }
        }
        val name = kept.joinToString("") { it.first }
            .replace(fileNameUnsafeRegex, "-")
            .trim()
            .trim('.')
        return name.ifBlank { sanitizeForFilename(values.app) }
    }

    private fun tokenValue(token: String, values: Values): String? = when (token) {
        Token.APP.key -> values.app
        Token.VERSION.key -> values.version.orEmpty()
        Token.PATCHES.key -> values.patches.orEmpty()
        Token.PACKAGE.key -> values.packageName.orEmpty()
        Token.ARCH.key -> values.architectures.sorted().joinToString("+")
        Token.VERSION_CODE.key -> values.versionCode?.toString().orEmpty()
        Token.DATE.key -> values.date.format(dateFormat)
        Token.TIME.key -> values.time.format(timeFormat)
        else -> null
    }

    /**
     * Computes the output APK path: `<base>[/<app>]/<pattern>.apk`.
     *
     * Creates the output folder unless [createOutputDir] is false, for callers that only
     * need the name and must not leave a folder behind.
     */
    fun outputApkPath(
        inputApk: File,
        patchesFile: File? = null,
        baseOutputDir: File? = null,
        appDisplayName: String? = null,
        appVersion: String? = null,
        format: Format = Format(),
        createOutputDir: Boolean = true,
        inspectedFile: File = inputApk,
        patchDateTime: LocalDateTime = LocalDateTime.now(),
    ): File {
        val appFolderName = (appDisplayName ?: inputApk.nameWithoutExtension)
            .replace(appFolderNameUnsafeRegex, "-")
        val base = baseOutputDir
            ?: inputApk.absoluteFile.parentFile
            ?: File("").absoluteFile
        val outputDir = if (format.folderPerApp) File(base, appFolderName) else base
        if (createOutputDir) outputDir.mkdirs()
        val sourceInspected = ApkInspector.inspect(inputApk)
        val patchedInspected = if (inspectedFile == inputApk) sourceInspected else ApkInspector.inspect(inspectedFile)
        val version = sanitizeForFilename(
            appVersion?.takeIf { it.isUsableVersion() }
                ?: sourceInspected?.versionName?.takeIf { it.isNotBlank() }
                ?: patchedInspected?.versionName?.takeIf { it.isNotBlank() }
                ?: extractApkVersionFromFilename(inputApk.name)
                ?: "patched"
        )
        val patchesVersion = patchesFile?.let { runCatching { PatchBundleManifest.of(it)?.version }.getOrNull() }
            ?: patchesFile?.name?.let { extractPatchesVersion(it) }
        val name = fileName(
            pattern = format.pattern,
            values = Values(
                app = appFolderName,
                version = version,
                patches = patchesVersion,
                packageName = sourceInspected?.packageName ?: patchedInspected?.packageName,
                architectures = format.architectures.ifEmpty { patchedInspected?.architectures.orEmpty() },
                date = patchDateTime.toLocalDate(),
                time = patchDateTime.toLocalTime(),
                versionCode = patchedInspected?.versionCode,
            ),
        )
        return File(outputDir, "$name.$EXTENSION")
    }

    private fun String.isUsableVersion(): Boolean =
        isNotBlank() && !equals("unknown", ignoreCase = true)

    private fun sanitizeForFilename(v: String): String =
        v.trim().replace(Regex("""[^A-Za-z0-9.\-_]"""), "-").ifBlank { "patched" }
}
