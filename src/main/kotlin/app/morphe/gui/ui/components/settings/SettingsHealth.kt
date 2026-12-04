/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.morphe.engine.network.GitHubTokenStatus
import app.morphe.engine.network.checkGitHubToken
import app.morphe.engine.util.KeystoreInspectionResult
import app.morphe.engine.util.KeystoreService
import app.morphe.gui.ui.components.SettingsStateHolder
import app.morphe.gui.util.DeviceMonitor
import app.morphe.morphe_desktop.generated.resources.*
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.koin.compose.koinInject

private const val TOKEN_CHECK_DEBOUNCE_MS = 800L

/** Something in the settings that would make patching or installing fail. */
enum class SettingsProblem(
    val section: SettingsSectionId,
    val messageRes: StringResource,
) {
    OUTPUT_FOLDER_MISSING(SettingsSectionId.OUTPUT_FILE, Res.string.settings_problem_output_folder),
    KEYSTORE_LOCKED(SettingsSectionId.SIGNING, Res.string.settings_problem_keystore),
    GITHUB_TOKEN_REJECTED(SettingsSectionId.GITHUB, Res.string.settings_problem_github_token),
    ADB_NOT_FOUND(SettingsSectionId.ADB, Res.string.settings_problem_adb),
}

/** The settings problems found right now, plus what was learned while looking. */
@Immutable
data class SettingsHealth(
    val problems: Set<SettingsProblem> = emptySet(),
    val gitHubToken: GitHubTokenStatus? = null,
    val signingKey: KeystoreInspectionResult? = null,
    val usesDefaultKeystore: Boolean = true,
) {
    operator fun contains(problem: SettingsProblem): Boolean = problem in problems

    fun hasProblem(section: SettingsSectionId): Boolean = problems.any { it.section == section }
}

val LocalSettingsHealth = staticCompositionLocalOf { SettingsHealth() }

/** Re-checks the settings whenever one that matters changes. */
@Composable
fun rememberSettingsHealth(settings: SettingsStateHolder): SettingsHealth {
    val config = settings.engineConfig
    val httpClient: HttpClient = koinInject()
    val monitor by DeviceMonitor.state.collectAsState()

    var outputFolderMissing by remember { mutableStateOf(false) }
    var signingKey by remember { mutableStateOf<KeystoreInspectionResult?>(null) }
    var keystoreLocked by remember { mutableStateOf(false) }
    var gitHubToken by remember { mutableStateOf<GitHubTokenStatus?>(null) }

    LaunchedEffect(config.defaultOutputDirectory) {
        outputFolderMissing = withContext(Dispatchers.IO) {
            config.resolvedDefaultOutputDirectory()?.let { !it.isDirectory } ?: false
        }
    }
    LaunchedEffect(config.keystorePath, config.keystorePassword, config.keystoreAlias, config.keystoreEntryPassword) {
        val signing = config.signingKeyStoreDetails()
        val file = signing.keyStore
        val inspected = withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext null
            KeystoreService.shared.inspectKeystore(
                keystoreFile = file,
                password = signing.keyStorePassword,
                alias = signing.alias,
                entryPassword = signing.password,
            )
        }
        signingKey = inspected?.takeIf { it.warnings.isEmpty() }
        keystoreLocked = file.isFile && (inspected == null || inspected.warnings.isNotEmpty())
    }
    LaunchedEffect(config.gitHubPat) {
        val pat = config.gitHubPat.trim()
        if (pat.isEmpty()) {
            gitHubToken = null
            return@LaunchedEffect
        }
        delay(TOKEN_CHECK_DEBOUNCE_MS)
        gitHubToken = httpClient.checkGitHubToken(pat)
    }

    val problems = buildSet {
        if (outputFolderMissing) add(SettingsProblem.OUTPUT_FOLDER_MISSING)
        if (keystoreLocked) add(SettingsProblem.KEYSTORE_LOCKED)
        if (gitHubToken == GitHubTokenStatus.Rejected) add(SettingsProblem.GITHUB_TOKEN_REJECTED)
        if (settings.autoStartAdb && monitor.isAdbAvailable == false) add(SettingsProblem.ADB_NOT_FOUND)
    }
    return SettingsHealth(
        problems = problems,
        gitHubToken = gitHubToken,
        signingKey = signingKey,
        usesDefaultKeystore = config.keystorePath == null,
    )
}
