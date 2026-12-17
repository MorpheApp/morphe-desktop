/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import java.io.File
import java.nio.file.Files
import java.time.LocalDate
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
            architectures = setOf("arm64-v8a"),
            date = LocalDate.of(2026, 1, 2),
            time = LocalTime.of(3, 4, 5),
            versionCode = 1548391234,
            apkArchitectures = setOf("arm64-v8a", "armeabi-v7a"),
        )
        assertEquals(
            "YouTube-1548391234-arm64-v8a+armeabi-v7a-2026-01-02-03-04-05",
            ApkOutputNaming.fileName(
                "{app}-{apkVerCode}-{apkArch}-{patchDate}-{patchTime}",
                values,
            ),
        )
    }

    @Test
    fun `legacy date token is still replaced`() {
        val values = ApkOutputNaming.Values(
            app = "YouTube",
            version = "20.44.38",
            patches = "1.13.0",
            packageName = "com.google.android.youtube",
            architectures = setOf("arm64-v8a"),
            date = LocalDate.of(2026, 1, 2),
        )
        assertEquals("2026-01-02", ApkOutputNaming.fileName("{date}", values))
    }
}
