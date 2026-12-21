/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.engine.PatchEngine
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ApkOutputNamingTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-naming-test").toFile()

    @AfterTest
    fun cleanup() {
        tmpDir.deleteRecursively()
    }

    private fun outputFor(appDisplayName: String) = ApkOutputNaming.outputApkPath(
        inputApk = File(tmpDir, "input.apk"),
        baseOutputDir = tmpDir,
        appDisplayName = appDisplayName,
        appVersion = "1.0.0",
    )

    @Test
    fun `spaces in app name become dashes`() {
        assertEquals(
            File(tmpDir, "YouTube-Music/YouTube-Music-1.0.0.apk"),
            outputFor("YouTube Music"),
        )
    }

    @Test
    fun `colon in app name is replaced`() {
        assertEquals(
            File(tmpDir, "Rodeo-Stampede-Sky-Zoo-Safari/Rodeo-Stampede-Sky-Zoo-Safari-1.0.0.apk"),
            outputFor("Rodeo Stampede: Sky Zoo Safari"),
        )
    }

    @Test
    fun `characters not allowed in Windows file names are replaced`() {
        assertEquals(
            File(tmpDir, "a-b-c-d-e-f-g-h-i-j/a-b-c-d-e-f-g-h-i-j-1.0.0.apk"),
            outputFor("""a<b>c:d"e/f\g|h?i*j"""),
        )
    }

    @Test
    fun `post-patch tokens are replaced`() {
        val values = ApkOutputNaming.Values(
            app = "YouTube",
            version = "20.44.38",
            patches = "1.13.0",
            packageName = "com.google.android.youtube",
            architectures = setOf("arm64-v8a", "armeabi-v7a"),
            date = LocalDate.of(2026, 1, 2),
            time = LocalTime.of(3, 4, 5),
            versionCode = 1548391234,
        )
        assertEquals(
            "YouTube-1548391234-arm64-v8a+armeabi-v7a-2026-01-02-03-04-05",
            ApkOutputNaming.fileName(
                "{app}-{apkVerCode}-{arch}-{date}-{time}",
                values,
            ),
        )
    }

    @Test
    fun `unknown tokens reports unsupported tokens`() {
        assertEquals(
            listOf("{apkArch}", "{patchTime}"),
            ApkOutputNaming.unknownTokens("{app}-{apkArch}-{patchTime}-{date}-{time}"),
        )
    }

    @Test
    fun `post-patch tokens use patched apk metadata and fall back arch`() {
        val patched = File(tmpDir, "patched.apk")
        checkNotNull(ApkOutputNamingTest::class.java.getResourceAsStream("/nowinandroid-apk")) { "Missing test APK" }
            .use { input -> patched.outputStream().use { input.copyTo(it) } }
        (val versionCode, val architectures) = checkNotNull(ApkInspector.inspect(patched))
        val path = ApkOutputNaming.outputApkPath(
            inputApk = File(tmpDir, "input.apk"),
            baseOutputDir = tmpDir,
            appDisplayName = "YouTube",
            appVersion = "1.0.0",
            format = ApkOutputNaming.Format(
                pattern = "{version}-{apkVerCode}-{arch}-{date}-{time}",
                folderPerApp = false,
            ),
            inspectedFile = patched,
            patchDateTime = LocalDateTime.of(2026, 1, 2, 3, 4, 5),
        )
        val arch = architectures.sorted().joinToString("+")
        assertEquals(
            File(tmpDir, "1.0.0-$versionCode-$arch-2026-01-02-03-04-05.apk"),
            path,
        )
    }

    @Test
    fun `gui config renames with configured pattern and folder per app settings`() {
        val base = File(tmpDir, "out")
        val whenPatched = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
        val config = PatchEngine.Config(
            inputApk = File(tmpDir, "input.apk"),
            outputBaseDir = base,
            outputNameFormat = ApkOutputNaming.Format(
                pattern = "{app}-{version}-{date}-{time}",
                folderPerApp = true,
            ),
            appDisplayName = "YouTube",
            historyMetadata = PatchEngine.HistoryMetadata(appVersion = "20.44.38"),
        )
        assertEquals(
            File(base, "YouTube/YouTube-20.44.38-2026-01-02-03-04-05.apk"),
            PatchEngine.resolveOutputApk(config, patchDateTime = whenPatched),
        )
        val flat = config.copy(
            outputNameFormat = config.outputNameFormat.copy(folderPerApp = false),
        )
        assertEquals(
            File(base, "YouTube-20.44.38-2026-01-02-03-04-05.apk"),
            PatchEngine.resolveOutputApk(flat, patchDateTime = whenPatched),
        )
    }

    @Test
    fun `batch and repatch configs use base folder pattern and naming patch bundle`() {
        val base = File(tmpDir, "out")
        val whenPatched = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
        val firstPatchFile = File(tmpDir, "morphe-patches-1.0.0.mpp")
        val namingPatchFile = File(tmpDir, "morphe-patches-2.3.4.mpp")
        val config = PatchEngine.Config(
            inputApk = File(tmpDir, "input.apk"),
            outputBaseDir = base,
            outputNameFormat = ApkOutputNaming.Format(
                pattern = "{app}-{version}-{patches}",
                folderPerApp = false,
            ),
            namingPatchesFile = namingPatchFile,
            patchFiles = listOf(firstPatchFile, namingPatchFile),
            historyMetadata = PatchEngine.HistoryMetadata(
                displayName = "YouTube",
                appVersion = "20.44.38",
            ),
        )
        assertEquals(
            File(base, "YouTube-20.44.38-2.3.4.apk"),
            PatchEngine.resolveOutputApk(config, patchDateTime = whenPatched),
        )
    }

    @Test
    fun `cli config without -o uses base folder and configured pattern`() {
        val base = File(tmpDir, "out")
        val whenPatched = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
        val config = PatchEngine.Config(
            inputApk = File(tmpDir, "com.youtube_20.44.38-1.apk"),
            outputBaseDir = base,
            outputNameFormat = ApkOutputNaming.Format(
                pattern = "{version}-{date}-{time}",
                folderPerApp = false,
            ),
        )
        assertEquals(
            File(base, "20.44.38-2026-01-02-03-04-05.apk"),
            PatchEngine.resolveOutputApk(config, patchDateTime = whenPatched),
        )
    }

    @Test
    fun `cli config with explicit -o keeps the given path`() {
        val explicit = File(tmpDir, "custom/out.apk")
        val config = PatchEngine.Config(
            inputApk = File(tmpDir, "com.youtube_20.44.38-1.apk"),
            outputApk = explicit,
            outputBaseDir = File(tmpDir, "out"),
            outputNameFormat = ApkOutputNaming.Format(
                pattern = "{app}-{time}",
                folderPerApp = true,
            ),
            appDisplayName = "YouTube",
        )
        assertEquals(
            explicit,
            PatchEngine.resolveOutputApk(config, patchDateTime = LocalDateTime.of(2026, 1, 2, 3, 4, 5)),
        )
    }
}
