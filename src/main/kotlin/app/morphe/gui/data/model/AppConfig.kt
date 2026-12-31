/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.model

import app.morphe.gui.batch.BatchInstallPolicy
import app.morphe.gui.batch.SavedBatchQueue
import app.morphe.gui.data.translation.AUTOMATIC_TRANSLATION
import app.morphe.gui.helpers.DownloadHelperPrefs
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.backgrounds.RandomBackgroundInterval
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/** Application configuration stored in config.json. */

val DEFAULT_PATCH_SOURCE = PatchSource(
    id = "morphe-default",
    name = "Morphe Patches",
    type = PatchSourceType.DEFAULT,
    url = "https://github.com/MorpheApp/morphe-patches",
    deletable = false
)

/** Whether the app's bigger animations run. [SYSTEM] follows the OS reduce-motion setting. */
@Serializable
enum class MotionPreference { SYSTEM, FULL, REDUCED }

/** System notifications sent while Morphe isn't the focused window. */
@Serializable
data class NotificationPreferences(
    val enabled: Boolean = true,
    val patchingFinished: Boolean = true,
    val installFinished: Boolean = true,
    val playSound: Boolean = false,
)

/** Persisted window placement and un-maximized size (stored before X11 UI scaling). */
@Serializable
data class WindowPreferences(
    val maximized: Boolean = true,
    val width: Int = 1024,
    val height: Int = 768,
)

/** Release tracking mode for a patch source. */
@Serializable
enum class FollowMode { FOLLOW_STABLE, FOLLOW_DEV, PINNED }

/** Version tracking preference and optional pinned release tag for a patch source. */
@Serializable
data class SourceVersionPref(
    val mode: FollowMode,
    val pinnedTag: String? = null,
)

@Serializable
data class AppConfig(
    val language: String = "system",
    val translateContent: Boolean = false,
    val translationLanguage: String = AUTOMATIC_TRANSLATION,
    val themePreference: String = ThemePreference.SYSTEM.name,
    val themeStyle: String = ThemeStyle.MORPHE.name,
    val backgroundType: String = "CIRCLES",
    val enableParallax: Boolean = true,
    val seasonalThemes: Boolean = true,
    val randomBackgroundInterval: String = RandomBackgroundInterval.DEFAULT.name,
    val lastRandomBackground: String? = null,
    val customAccentColorArgb: Int? = null,
    val lastCliVersion: String? = null,
    /** Legacy single-source version pin kept for config migration. */
    val lastPatchesVersion: String? = null,
    /** Legacy per-source version pin map kept for config migration. */
    val lastPatchesVersionBySource: Map<String, String> = emptyMap(),
    /** Release tracking preference per patch source ID. */
    val sourceVersionPrefs: Map<String, SourceVersionPref> = emptyMap(),
    val sourceChannelFlagsSeeded: Boolean = false,
    val cardFills: Map<String, MorpheFill> = emptyMap(),
    val globalCardFill: MorpheFill? = null,
    val useSharpCorners: Boolean = false,
    val useOutlines: Boolean = true,
    @OptIn(ExperimentalSerializationApi::class)
    @JsonNames("showAppIcons")
    val downloadMissingAppIcons: Boolean = true,
    val motionPreference: MotionPreference = MotionPreference.SYSTEM,
    val notifications: NotificationPreferences = NotificationPreferences(),
    val window: WindowPreferences = WindowPreferences(),
    val showMoreAppsCard: Boolean = true,
    val showGreetingPhrases: Boolean = true,
    val communityNoticeAcknowledged: Boolean = false,
    val homeAppSortMode: String = "RECOMMENDED",
    val sourceSortMode: String = "MANUAL",
    val preferredPatchChannel: String = "STABLE",
    val useSimpleMode: Boolean = true,
    val patchSource: List<PatchSource> = listOf(DEFAULT_PATCH_SOURCE),
    val activePatchSourceId: String = "morphe-default",
    // Latest version for which update notification was dismissed.
    val dismissedUpdateVersion: String? = null,
    val updateChannelPreference: String? = null,
    // True if the update channel was explicitly chosen in settings.
    val userDidChooseUpdateChannel: Boolean = false,
    // Dismissal flag for multi-source introduction banner.
    val multiSourceHintDismissed: Boolean = false,
    // Last viewed apps filter tab.
    val homeAppListFilter: String = "ALL",
    // Group home apps catalog by primary patch source.
    val homeGroupBySource: Boolean = false,
    // Globally hidden app package names excluded from the main home catalog.
    val hiddenPackages: Set<String> = emptySet(),
    /** Preferred patch source name per app package name for Simple mode. */
    val preferredPatchSourceByPackage: Map<String, String> = emptyMap(),
    /** Last chosen post-patch install policy for batch runs. */
    val batchInstallPolicy: BatchInstallPolicy = BatchInstallPolicy.SAVE_ONLY,
    /** Pending batch queue kept for later across sessions. */
    val savedBatchQueue: SavedBatchQueue? = null,
    val downloadHelpers: DownloadHelperPrefs = DownloadHelperPrefs(),
) {

    fun getUpdateChannelPreference(): UpdateChannelPreference? {
        val raw = updateChannelPreference ?: return null
        return try {
            UpdateChannelPreference.valueOf(raw)
        } catch (_: Exception) {
            null
        }
    }
    fun getThemePreference(): ThemePreference {
        if (themePreference == "PURE_BLACK") return ThemePreference.AMOLED
        return try {
            ThemePreference.valueOf(themePreference)
        } catch (_: Exception) {
            ThemePreference.SYSTEM
        }
    }
    fun getThemeStyle(): ThemeStyle {
        return try {
            ThemeStyle.valueOf(themeStyle)
        } catch (_: Exception) {
            ThemeStyle.MORPHE
        }
    }
    fun getBackgroundType(): BackgroundType {
        return try {
            BackgroundType.valueOf(backgroundType).takeUnless { it in BackgroundType.SEASONAL }
                ?: BackgroundType.DEFAULT
        } catch (_: Exception) {
            BackgroundType.DEFAULT
        }
    }
    fun getRandomBackgroundInterval(): RandomBackgroundInterval {
        return try {
            RandomBackgroundInterval.valueOf(randomBackgroundInterval)
        } catch (_: Exception) {
            RandomBackgroundInterval.DEFAULT
        }
    }
    fun getLastRandomBackground(): BackgroundType? {
        val raw = lastRandomBackground ?: return null
        return try {
            BackgroundType.valueOf(raw).takeUnless { it in BackgroundType.SEASONAL }
        } catch (_: Exception) {
            null
        }
    }
}

@Serializable
data class PatchSource (
    val id: String,
    val name: String,
    val type: PatchSourceType,
    val url: String? = null,
    val filePath: String? = null,
    val deletable: Boolean = true,
    val enabled: Boolean = true,
    val usePreRelease: Boolean = false,
)

@Serializable
enum class PatchSourceType {
    DEFAULT, GITHUB, GITLAB, CODEBERG, JSON, LOCAL
}

/** Release channel preference for update notifications. */
enum class UpdateChannelPreference {
    STABLE,
    DEV,
    /** Disable update checking. */
    OFF,
}
