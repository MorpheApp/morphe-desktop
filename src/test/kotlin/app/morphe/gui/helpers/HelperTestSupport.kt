/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.repository.ConfigRepository
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Assumptions.assumeFalse

/** Writes a shell script that can be run as a helper. Skips the test on Windows, which can't run it. */
internal fun File.writeHelperScript(script: String): File = apply {
    assumeFalse(System.getProperty("os.name").lowercase().contains("win"))
    writeText("#!/bin/sh\n$script\n")
    setExecutable(true)
}

internal fun trustedHelper(file: File) = DownloadHelper(
    id = "test.helper",
    name = "Test Helper",
    version = "1.0",
    author = null,
    website = null,
    launch = HelperLaunch(HelperLaunchType.EXECUTABLE, file.absolutePath),
    trust = HelperTrust.TRUSTED,
)

/** Writes an APK that has nothing but a manifest. */
internal fun File.writeApk(packageName: String, versionName: String): File = apply {
    val manifest = AndroidManifestBlock().apply {
        this.packageName = packageName
        this.versionName = versionName
        versionCode = 1
        refresh()
    }
    ZipOutputStream(outputStream()).use { zip ->
        zip.putNextEntry(ZipEntry(AndroidManifestBlock.FILE_NAME))
        zip.write(manifest.bytes)
        zip.closeEntry()
    }
}

/** Keeps the config in memory, so a test neither reads nor writes a config file. */
internal class InMemoryConfigRepository : ConfigRepository() {
    @Volatile
    private var config = AppConfig()

    override suspend fun loadConfig(): AppConfig = config

    override suspend fun saveConfig(config: AppConfig) {
        this.config = config
    }
}
