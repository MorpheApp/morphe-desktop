/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.EngineConfig
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class SettingsBackupTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-settings-backup-test").toFile()

    @AfterTest
    fun cleanup() {
        tmpDir.deleteRecursively()
    }

    @Test
    fun `backup omits access tokens unless asked`() {
        val engine = EngineConfig(gitHubPat = "ghp_secret", gitLabPat = "glpat_secret")

        val withoutTokens = buildSettingsBackup(AppConfig(), engine, includeAccessTokens = false)
        assertNull(withoutTokens.engine?.gitHubPat)
        assertNull(withoutTokens.engine?.gitLabPat)

        val withTokens = buildSettingsBackup(AppConfig(), engine, includeAccessTokens = true)
        assertEquals("ghp_secret", withTokens.engine?.gitHubPat)
        assertEquals("glpat_secret", withTokens.engine?.gitLabPat)
    }

    @Test
    fun `backup carries sources and merges them into current settings`() {
        val custom = PatchSource(
            id = "custom",
            name = "Custom",
            type = PatchSourceType.GITHUB,
            url = "https://github.com/example/patches",
        )
        val exportedApp = AppConfig(
            themePreference = "DARK",
            patchSource = listOf(DEFAULT_PATCH_SOURCE, custom),
            activePatchSourceId = "custom",
        )
        val backup = buildSettingsBackup(exportedApp, EngineConfig(), includeAccessTokens = false)
        val current = AppConfig(language = "de")

        val merged = mergeSettingsBackup(current, backup.app)

        assertEquals("de", merged.language)
        assertEquals("DARK", merged.themePreference)
        assertEquals(listOf("morphe-default", "custom"), merged.patchSource.map { it.id })
        assertEquals("custom", merged.activePatchSourceId)
        assertTrue(merged.sourceChannelFlagsSeeded)
    }

    @Test
    fun `backup missing the default source keeps it and fixes a dangling active id`() {
        val custom = PatchSource(id = "custom", name = "Custom", type = PatchSourceType.GITHUB, url = "https://example.com/patches")
        val snapshot = AppSettingsSnapshot(
            patchSource = listOf(custom),
            activePatchSourceId = "missing",
        )

        val merged = mergeSettingsBackup(AppConfig(), snapshot)

        assertEquals(listOf(DEFAULT_PATCH_SOURCE.id, "custom"), merged.patchSource.map { it.id })
        assertEquals(DEFAULT_PATCH_SOURCE.id, merged.activePatchSourceId)
    }

    @Test
    fun `merge keeps engine settings missing from the file`() {
        val current = EngineConfig(keystorePath = "/keys/mine.keystore", gitHubPat = "keep", autoStartAdb = false)
        val snapshot = EngineSettingsSnapshot(
            autoStartAdb = true,
            deleteApkAfterInstall = DeleteApkAfterInstall.AFTER_SUCCESS,
        )

        val merged = mergeEngineSettings(current, snapshot)

        assertEquals("/keys/mine.keystore", merged.keystorePath)
        assertEquals("keep", merged.gitHubPat)
        assertTrue(merged.autoStartAdb)
        assertEquals(DeleteApkAfterInstall.AFTER_SUCCESS, merged.deleteApkAfterInstall)
    }

    @Test
    fun `round trips through a file`() = runBlocking {
        val backup = buildSettingsBackup(
            AppConfig(language = "fr", useOutlines = false),
            EngineConfig(outputFolderPerApp = false),
            includeAccessTokens = true,
        )
        val file = File(tmpDir, "settings.json")

        writeSettingsBackup(file, backup)
        val read = readSettingsBackupFile(file).getOrThrow()

        assertEquals("fr", read.app?.language)
        assertEquals(false, read.app?.useOutlines)
        assertEquals(false, read.engine?.outputFolderPerApp)
    }

    @Test
    fun `rejects files that are not backups or come from a newer version`() = runBlocking {
        val invalid = File(tmpDir, "other.json").apply { writeText("""{"hello":"world"}""") }
        val invalidResult = readSettingsBackupFile(invalid)
        assertTrue(invalidResult.isFailure)
        assertEquals(SettingsBackupProblem.NOT_A_BACKUP, (invalidResult.exceptionOrNull() as SettingsBackupException).problem)

        val newer = File(tmpDir, "newer.json").apply {
            writeText("""{"format":"${SettingsBackup.FORMAT}","version":${SettingsBackup.VERSION + 1}}""")
        }
        val newerResult = readSettingsBackupFile(newer)
        assertTrue(newerResult.isFailure)
        assertEquals(SettingsBackupProblem.NEWER_VERSION, (newerResult.exceptionOrNull() as SettingsBackupException).problem)
        assertFalse(newerResult.isSuccess)
    }
}
