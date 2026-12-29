/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.CacheManager
import app.morphe.engine.MorpheData
import app.morphe.engine.util.Logger
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.translation.ContentTranslator
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.MorpheStorageCylinder
import app.morphe.gui.ui.components.MorpheStorageSegment
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.AppIconLoader
import app.morphe.gui.util.AvatarLoader
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** How each cache shows up on the Storage page. Order is the cylinder's, bottom to top. */
private enum class CacheKind(
    val category: CacheManager.Category,
    val color: Color,
    val icon: ImageVector,
    val titleRes: StringResource,
    val descriptionRes: StringResource,
    val confirmTitleRes: StringResource,
    val confirmMessageRes: StringResource,
) {
    PATCHES(
        CacheManager.Category.PATCHES, Color(0xFF66BB6A), MorpheIcons.DeployedCode,
        Res.string.settings_cache_category_patches, Res.string.settings_cache_desc_patches,
        Res.string.settings_cache_confirm_patches_title, Res.string.settings_cache_confirm_patches_message,
    ),
    TEMP(
        CacheManager.Category.TEMP, Color(0xFF78909C), MorpheIcons.LayersClear,
        Res.string.settings_cache_category_temp, Res.string.settings_cache_desc_temp,
        Res.string.settings_cache_confirm_temp_title, Res.string.settings_cache_confirm_temp_message,
    ),
    LOGS(
        CacheManager.Category.LOGS, Color(0xFFFFB300), MorpheIcons.Description,
        Res.string.settings_cache_category_logs, Res.string.settings_cache_desc_logs,
        Res.string.settings_cache_confirm_logs_title, Res.string.settings_cache_confirm_logs_message,
    ),
    APP_ICONS(
        CacheManager.Category.APP_ICONS, Color(0xFFAB47BC), MorpheIcons.Image,
        Res.string.settings_cache_category_app_icons, Res.string.settings_cache_desc_app_icons,
        Res.string.settings_cache_confirm_app_icons_title, Res.string.settings_cache_confirm_app_icons_message,
    ),
    AVATARS(
        CacheManager.Category.AVATARS, Color(0xFF26C6DA), MorpheIcons.Circle,
        Res.string.settings_cache_category_avatars, Res.string.settings_cache_desc_avatars,
        Res.string.settings_cache_confirm_avatars_title, Res.string.settings_cache_confirm_avatars_message,
    ),
    TRANSLATIONS(
        CacheManager.Category.TRANSLATIONS, Color(0xFFEC407A), MorpheIcons.Translate,
        Res.string.settings_cache_category_translations, Res.string.settings_cache_desc_translations,
        Res.string.settings_cache_confirm_translations_title, Res.string.settings_cache_confirm_translations_message,
    ),
    DOWNLOADED_APKS(
        CacheManager.Category.DOWNLOADED_APKS, Color(0xFF5C6BC0), MorpheIcons.Download,
        Res.string.settings_cache_category_downloaded_apks, Res.string.settings_cache_desc_downloaded_apks,
        Res.string.settings_cache_confirm_downloaded_apks_title, Res.string.settings_cache_confirm_downloaded_apks_message,
    ),
}

/** Cache sizes and free disk space, shared by the sidebar footer, the System page and the Storage page. */
@Stable
class SettingsStorageState internal constructor(private val scope: CoroutineScope) {
    var stats by mutableStateOf<Map<CacheManager.Category, CacheManager.DirStats>?>(null)
        private set
    var freeBytes by mutableStateOf<Long?>(null)
        private set
    var cleared by mutableStateOf<Set<CacheManager.Category>>(emptySet())
        private set
    var clearFailed by mutableStateOf<Set<CacheManager.Category>>(emptySet())
        private set

    val totalBytes: Long? get() = stats?.values?.sumOf { it.bytes }

    fun bytesOf(category: CacheManager.Category): Long = stats?.get(category)?.bytes ?: 0L

    fun refresh() {
        scope.launch {
            val [fresh, free] = withContext(Dispatchers.IO) {
                CacheManager.Category.entries.associateWith { CacheManager.getDirectoryStats(it.dir) } to
                    MorpheData.root.usableSpace
            }
            stats = fresh
            freeBytes = free
        }
    }

    internal fun clear(categories: Collection<CacheManager.Category>, afterClear: suspend (CacheManager.Category) -> Unit) {
        scope.launch {
            withContext(NonCancellable) {
                val failed = mutableSetOf<CacheManager.Category>()
                categories.forEach { category ->
                    val result = withContext(Dispatchers.IO) { category.clear() }
                    if (result.failedFiles == 0) afterClear(category) else failed += category
                }
                Logger.info("Cleared caches: ${categories.joinToString { it.label }} (${failed.size} incomplete)")
                cleared = categories.toSet() - failed
                clearFailed = failed
                refresh()
            }
        }
    }
}

@Composable
fun rememberSettingsStorageState(): SettingsStorageState {
    val scope = rememberCoroutineScope()
    val state = remember { SettingsStorageState(scope) }
    LaunchedEffect(state) { state.refresh() }
    return state
}

/** A thin bar split by cache, for the Storage row on the System page. */
@Composable
fun SettingsStorageBar(storage: SettingsStorageState, modifier: Modifier = Modifier) {
    val total = (storage.totalBytes ?: 0L).coerceAtLeast(1L)
    Row(
        modifier = modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(settingsRuleColor()),
    ) {
        CacheKind.entries.forEach { kind ->
            val fraction = storage.bytesOf(kind.category).toFloat() / total
            if (fraction > 0f) Box(Modifier.weight(fraction).fillMaxHeight().background(kind.color))
        }
        val used = CacheKind.entries.sumOf { storage.bytesOf(it.category) }.toFloat() / total
        if (used < 1f) Spacer(Modifier.weight(1f - used))
    }
}

/** Stacked cylinder segments for [SettingsStorageState], bottom to top. */
internal fun SettingsStorageState.cylinderSegments(): List<MorpheStorageSegment> =
    CacheKind.entries.map { MorpheStorageSegment(bytesOf(it.category).toFloat(), it.color) }

/** System → Storage & cache: what Morphe keeps on disk, and buttons to clear each part. */
@Composable
fun SettingsStoragePage(
    storage: SettingsStorageState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val patchSourceManager: PatchSourceManager = koinInject()
    val contentTranslator: ContentTranslator = koinInject()
    val scope = rememberCoroutineScope()
    var highlighted by remember { mutableStateOf<CacheKind?>(null) }
    var confirm by remember { mutableStateOf<CacheKind?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    val locale = currentLocale()
    val total = storage.totalBytes

    suspend fun afterClear(category: CacheManager.Category) {
        when (category) {
            CacheManager.Category.PATCHES -> patchSourceManager.notifyCacheCleared()
            CacheManager.Category.AVATARS -> AvatarLoader.clearMemoryCache()
            CacheManager.Category.APP_ICONS -> AppIconLoader.clearMemoryCache()
            CacheManager.Category.TRANSLATIONS -> contentTranslator.clearMemoryCache()
            CacheManager.Category.LOGS, CacheManager.Category.TEMP, CacheManager.Category.DOWNLOADED_APKS -> Unit
        }
    }

    fun open(dir: File) {
        scope.launch(Dispatchers.IO) {
            runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir) }
                .onFailure { Logger.error("Failed to open ${dir.path}", it) }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SettingsSubViewHeader(
            title = stringResource(Res.string.settings_section_storage),
            backDescription = stringResource(Res.string.settings_storage_back),
            onBack = onBack,
            trailing = {
                MorpheButton(
                    label = stringResource(Res.string.settings_storage_open_app_data_button),
                    icon = MorpheIcons.FolderOpen,
                    variant = MorpheButtonVariant.GHOST,
                    size = MorpheButtonSize.COMPACT,
                    onClick = { open(MorpheData.root) },
                )
            },
        )

        SettingsSegmentCard(
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                MorpheStorageCylinder(
                    segments = storage.cylinderSegments(),
                    contentDescription = stringResource(Res.string.settings_storage_chart_description),
                    highlighted = highlighted?.ordinal,
                    onHover = { index, _ -> highlighted = index?.let { CacheKind.entries[it] } },
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = total?.let { formatFileSize(it, locale) } ?: "…",
                            style = MorpheTheme.typography.codeSmall.copy(fontSize = 34.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = storage.freeBytes?.let {
                                stringResource(Res.string.settings_storage_used_free, formatFileSize(it, locale))
                            } ?: stringResource(Res.string.settings_storage_used),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column {
                        CacheKind.entries.forEach { kind ->
                            StorageLegendRow(
                                kind = kind,
                                bytes = storage.bytesOf(kind.category),
                                total = total ?: 0L,
                                highlighted = highlighted == kind,
                                onHover = { hovering ->
                                    highlighted = if (hovering) kind else highlighted.takeIf { it != kind }
                                },
                            )
                        }
                    }
                }
            }
        }

        SettingsSection(
            title = stringResource(Res.string.settings_storage_caches),
            icon = MorpheIcons.DeleteSweep,
            subtitle = stringResource(Res.string.settings_storage_caches_subtitle),
        ) {
            SettingsGroup {
                CacheKind.entries.forEach { kind ->
                    val bytes = storage.bytesOf(kind.category)
                    actionItem(
                        key = kind.name,
                        title = stringResource(kind.titleRes),
                        description = when (kind.category) {
                            in storage.cleared -> stringResource(Res.string.settings_cache_category_cleared, stringResource(kind.titleRes))
                            in storage.clearFailed -> stringResource(Res.string.settings_cache_category_clear_failed, stringResource(kind.titleRes))
                            else -> stringResource(kind.descriptionRes)
                        },
                        leading = { CacheSwatch(kind) },
                        trailing = {
                            if (kind == CacheKind.LOGS) {
                                MorpheButton(
                                    label = stringResource(Res.string.settings_storage_open_logs_button),
                                    variant = MorpheButtonVariant.GHOST,
                                    size = MorpheButtonSize.COMPACT,
                                    onClick = { open(MorpheData.logsDir) },
                                )
                            }
                            SizeText(formatFileSize(bytes, locale))
                            MorpheButton(
                                label = stringResource(if (bytes > 0) Res.string.clear else Res.string.settings_storage_empty),
                                icon = MorpheIcons.Delete,
                                variant = MorpheButtonVariant.OUTLINED,
                                size = MorpheButtonSize.COMPACT,
                                enabled = bytes > 0,
                                onClick = { confirm = kind },
                            )
                        },
                    )
                }
                actionItem(
                    key = "clear_all",
                    title = stringResource(Res.string.settings_cache_clear_all_title),
                    description = stringResource(Res.string.settings_storage_clear_all_desc),
                    leading = { ClearAllSwatch() },
                    trailing = {
                        SizeText(formatFileSize(total ?: 0L, locale))
                        MorpheButton(
                            label = stringResource(Res.string.settings_storage_clear_all_button),
                            variant = MorpheButtonVariant.DANGER,
                            size = MorpheButtonSize.COMPACT,
                            enabled = (total ?: 0L) > 0L,
                            onClick = { confirmAll = true },
                        )
                    },
                )
            }
        }
    }

    confirm?.let { kind ->
        StorageClearDialog(
            title = stringResource(kind.confirmTitleRes),
            message = stringResource(kind.confirmMessageRes),
            onDismiss = { confirm = null },
            onConfirm = {
                confirm = null
                storage.clear(listOf(kind.category), ::afterClear)
            },
        )
    }
    if (confirmAll) {
        StorageClearDialog(
            title = stringResource(Res.string.settings_cache_confirm_title),
            message = stringResource(Res.string.settings_cache_confirm_message),
            onDismiss = { confirmAll = false },
            onConfirm = {
                confirmAll = false
                storage.clear(CacheManager.Category.entries, ::afterClear)
            },
        )
    }
}

@Composable
private fun StorageLegendRow(
    kind: CacheKind,
    bytes: Long,
    total: Long,
    highlighted: Boolean,
    onHover: (Boolean) -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    LaunchedEffect(hovered) { onHover(hovered) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.extraSmall)
            .background(if (highlighted) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f) else Color.Transparent)
            .hoverable(hover)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(kind.color.copy(alpha = if (bytes > 0) 1f else 0.35f)))
        Text(
            text = stringResource(kind.titleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = if (bytes > 0) MaterialTheme.colorScheme.onSurface else muted,
            modifier = Modifier.weight(1f),
        )
        SizeText(formatFileSize(bytes, currentLocale()))
        Text(
            text = "${if (total > 0) (bytes * 100 / total) else 0}%",
            style = MorpheTheme.typography.codeSmall,
            color = muted.copy(alpha = MorpheTheme.alphas.secondaryText),
            modifier = Modifier.width(40.dp),
        )
    }
}

@Composable
private fun CacheSwatch(kind: CacheKind) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(MorpheTheme.shapes.small)
            .background(kind.color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon, contentDescription = null, tint = kind.color, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ClearAllSwatch() {
    val danger = MorpheTheme.colors.danger
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(MorpheTheme.shapes.small)
            .background(danger.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(MorpheIcons.DeleteSweep, contentDescription = null, tint = danger, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun SizeText(text: String) {
    Text(
        text = text,
        style = MorpheTheme.typography.codeSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(min = 64.dp),
    )
}

@Composable
private fun StorageClearDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onDismiss,
        icon = MorpheIcons.DeleteSweep,
        accent = MorpheTheme.colors.danger,
        title = title,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.clear),
                confirmVariant = MorpheButtonVariant.DANGER,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(message)
    }
}
