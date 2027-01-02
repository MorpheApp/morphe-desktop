/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.asAwtTransferable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.Release
import app.morphe.engine.patches.BRANCH_DEV
import app.morphe.engine.patches.BRANCH_STABLE
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.patches.PatchCache
import app.morphe.engine.patches.PatchProvider
import app.morphe.engine.patches.RemotePatchSourceFactory
import app.morphe.engine.patches.SourceUrl
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.ui.components.sources.Shimmer
import app.morphe.gui.ui.components.sources.SourceAvatar
import app.morphe.gui.ui.components.sources.SourceLogo
import app.morphe.gui.ui.components.sources.rememberSourceAvatar
import app.morphe.gui.ui.components.sources.sourceAccent
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.sourceIcon
import app.morphe.gui.ui.screens.home.components.CommunityPatchesNoticeDialog
import app.morphe.gui.ui.screens.home.components.relativeOrShortDate
import app.morphe.gui.ui.theme.MorpheMonoFamily
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.patch.PatchBundleManifest
import io.ktor.client.HttpClient
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val SourceDialogWidth = 500.dp
private const val LINEUP_WINDOW = 7

@Composable
@OptIn(ExperimentalComposeUiApi::class)
internal fun PatchSourceDialog(
    sources: List<PatchSource>,
    onDismiss: () -> Unit,
    onSubmit: (source: PatchSource, position: Int) -> Unit,
    onShowExisting: (PatchSource) -> Unit,
    onSwitchExisting: (source: PatchSource, preRelease: Boolean) -> Unit,
    editing: PatchSource? = null,
    onRemove: ((PatchSource) -> Unit)? = null,
    sourceVersions: Map<String, String?> = emptyMap(),
) {
    val scope = rememberCoroutineScope()
    val engineConfigRepository: EngineConfigRepository = koinInject()
    val httpClient: HttpClient = koinInject()
    val blocklistRepository: BlocklistRepository = koinInject()
    val blocklistEntries by blocklistRepository.entries.collectAsState()
    (val developerOptions, val lastLocalPatchDir, val excludedMppPatterns) = rememberLocalSourceConfig(engineConfigRepository)
    val clipboard = LocalClipboard.current
    (val primary, val warning, val danger) = MorpheTheme.colors

    val isEdit = editing != null
    val builtIn = editing != null && !editing.deletable
    val others = remember(sources, editing) { sources.filter { it.id != editing?.id } }
    val total = if (isEdit) sources.size else sources.size + 1

    var input by remember { mutableStateOf(editing?.url.orEmpty()) }
    var filePath by remember { mutableStateOf(editing?.filePath?.takeIf { editing.type == PatchSourceType.LOCAL }) }
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var nameTouched by remember { mutableStateOf(isEdit) }
    var preRelease by remember { mutableStateOf(editing?.usePreRelease ?: false) }
    var preTouched by remember { mutableStateOf(isEdit) }
    var position by remember {
        mutableStateOf(editing?.let { e -> sources.indexOfFirst { it.id == e.id } + 1 }?.takeIf { it > 0 } ?: total)
    }
    var lookup by remember { mutableStateOf<Lookup>(Lookup.Idle) }
    var local by remember { mutableStateOf<LocalInfo?>(null) }
    var dropHover by remember { mutableStateOf(false) }
    var positionFocused by remember { mutableStateOf(false) }

    val candidate = remember(input, filePath) { classify(input, filePath) }
    val blockedEntry = remember(candidate, blocklistEntries) {
        candidate?.takeIf { it.kind.remote }?.canonicalUrl?.let(blocklistRepository::entryForUrl)
    }
    val duplicate = remember(candidate, others, preRelease) { candidate?.let { findDuplicate(others, it, preRelease) } }
    val related = remember(candidate, others) { candidate?.let { relatedOf(others, it) } }

    LaunchedEffect(candidate?.key) {
        (val kind, val canonicalUrl, val defaultPreRelease) = candidate ?: return@LaunchedEffect
        if (!preTouched && kind.remote) preRelease = defaultPreRelease
        if (!nameTouched && kind.remote) name = PatchSourceNaming.suggestNameFromUrl(canonicalUrl.orEmpty()) ?: name
    }

    LaunchedEffect(filePath, excludedMppPatterns) {
        val path = filePath ?: run { local = null; return@LaunchedEffect }
        local = withContext(Dispatchers.IO) { readLocal(File(path), excludedMppPatterns) }
        local?.let { info -> if (!nameTouched) name = info.suggestedName }
    }

    val lookupKey = candidate?.takeIf { it.kind.remote && duplicate == null && blockedEntry == null }?.canonicalUrl?.let { it to preRelease }
    LaunchedEffect(lookupKey) {
        val [url, pre] = lookupKey ?: run { lookup = Lookup.Idle; return@LaunchedEffect }
        lookup = Lookup.Loading
        delay(350.milliseconds)
        lookup = withContext(Dispatchers.IO) { lookUpLatest(url, pre, httpClient) }
    }

    fun pickFile() {
        scope.launch {
            val picked = MorpheFilePicker.pickFile(
                title = null,
                startDir = lastLocalPatchDir?.let(::File)?.takeIf { it.isDirectory },
                extensions = listOf("mpp"),
            ) ?: return@launch
            filePath = picked.absolutePath
            if (!isEdit) nameTouched = false
            engineConfigRepository.setLastLocalPatchDir(picked.parent)
        }
    }

    fun pickFolder() {
        scope.launch {
            val dir = MorpheFilePicker.pickDirectory(
                title = null,
                startDir = lastLocalPatchDir?.let(::File)?.takeIf { it.isDirectory },
            ) ?: return@launch
            filePath = dir.absolutePath
            if (!isEdit) nameTouched = false
            engineConfigRepository.setLastLocalPatchDir(dir.absolutePath)
        }
    }

    fun submit() {
        (val kind, val canonicalUrl, val candidateFilePath = filePath, val sourceType, val supportsPrerelease) = candidate ?: return
        if (blockedEntry != null) return
        if (duplicate != null) return
        if (kind.local && local?.file == null) return
        val trimmedName = name.trim().ifBlank { PatchSourceNaming.suggestNameFromUrl(canonicalUrl) ?: "Unnamed" }
        val base = editing ?: PatchSource(id = UUID.randomUUID().toString(), name = trimmedName, type = sourceType, deletable = true)
        val result = if (kind.local) {
            base.copy(name = trimmedName, type = PatchSourceType.LOCAL, url = null, filePath = candidateFilePath, usePreRelease = false)
        } else if (builtIn) {
            base.copy(usePreRelease = preRelease)
        } else {
            base.copy(
                name = trimmedName,
                type = sourceType,
                url = canonicalUrl,
                filePath = null,
                usePreRelease = supportsPrerelease && preRelease,
            )
        }
        onSubmit(result, position.coerceIn(1, total))
    }

    val canSubmit = candidate != null && blockedEntry == null && duplicate == null && (candidate.kind.remote || local?.file != null)
    val dropTarget = remember(developerOptions) {
        fileDropTarget(
            allowFolders = developerOptions,
            onHover = { dropHover = it },
            onDrop = { f -> filePath = f.absolutePath; nameTouched = isEdit && nameTouched },
        )
    }

    MorpheDialog(
        onDismiss = onDismiss,
        minWidth = SourceDialogWidth,
        maxWidth = SourceDialogWidth,
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                event.isAltPressed && event.key == Key.DirectionLeft && duplicate == null -> {
                    position = (position - 1).coerceAtLeast(1); true
                }
                event.isAltPressed && event.key == Key.DirectionRight && duplicate == null -> {
                    position = (position + 1).coerceAtMost(total); true
                }
                (event.key == Key.Enter || event.key == Key.NumPadEnter) && !positionFocused -> {
                    when {
                        blockedEntry != null -> Unit
                        duplicate != null && duplicate.channelDiffers -> onSwitchExisting(duplicate.source, preRelease)
                        duplicate != null -> onShowExisting(duplicate.source)
                        canSubmit -> submit()
                    }
                    true
                }
                else -> false
            }
        },
        actions = {
            if (isEdit && editing.deletable && onRemove != null && duplicate == null) {
                MorpheButton(
                    label = stringResource(Res.string.remove),
                    icon = MorpheIcons.Delete,
                    variant = MorpheButtonVariant.GHOST,
                    size = MorpheButtonSize.COMPACT,
                    customColor = danger,
                    onClick = { onRemove(editing) },
                )
                Spacer(Modifier.weight(1f))
            }
            when (blockedEntry) {
                null if duplicate != null && duplicate.channelDiffers -> {
                    MorpheButton(
                        label = stringResource(Res.string.patch_source_dialog_show, duplicate.position),
                        variant = MorpheButtonVariant.GHOST,
                        size = MorpheButtonSize.COMPACT,
                        onClick = { onShowExisting(duplicate.source) },
                    )
                    MorpheButton(
                        label = stringResource(
                            Res.string.patch_source_dialog_switch,
                            duplicate.position,
                            stringResource(if (preRelease) Res.string.version_label_prerelease else Res.string.version_label_stable),
                        ),
                        variant = MorpheButtonVariant.PRIMARY,
                        size = MorpheButtonSize.COMPACT,
                        customColor = warning,
                        onClick = { onSwitchExisting(duplicate.source, preRelease) },
                    )
                }
                null if duplicate != null -> {
                    MorpheDialogActions(
                        confirmLabel = stringResource(Res.string.patch_source_dialog_show, duplicate.position),
                        customConfirmColor = warning,
                        onDismiss = onDismiss,
                        onConfirm = { onShowExisting(duplicate.source) },
                    )
                }
                else -> {
                    MorpheButton(
                        label = stringResource(Res.string.cancel),
                        variant = MorpheButtonVariant.GHOST,
                        size = MorpheButtonSize.COMPACT,
                        onClick = onDismiss,
                    )
                    MorpheButton(
                        label = stringResource(if (isEdit) Res.string.save else Res.string.add_source),
                        icon = if (isEdit) null else MorpheIcons.Add,
                        variant = MorpheButtonVariant.PRIMARY,
                        size = MorpheButtonSize.COMPACT,
                        enabled = canSubmit,
                        onClick = ::submit,
                    )
                }
            }
        },
    ) {
        Header(
            isEdit = isEdit,
            onClose = onDismiss,
        ) {
            if (blockedEntry == null && duplicate == null) {
                PriorityLineup(
                    others = others,
                    position = position,
                    total = total,
                    candidate = candidate?.let { previewSource(it, name, editing) },
                    onPosition = { position = it.coerceIn(1, total) },
                    onFocusChange = { positionFocused = it },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceField(
                input = input,
                filePath = filePath,
                candidate = candidate,
                invalid = candidate == null && filePath == null && input.isNotBlank(),
                blocked = blockedEntry != null,
                duplicate = blockedEntry == null && duplicate != null,
                readOnly = builtIn,
                developerOptions = developerOptions,
                preRelease = preRelease,
                onInput = {
                    input = it
                    filePath = null
                    if (!isEdit) nameTouched = false
                    if (!isEdit) preTouched = false
                },
                onClear = {
                    input = ""
                    filePath = null
                    if (!isEdit) { nameTouched = false; preTouched = false }
                },
                onPaste = {
                    scope.launch {
                        val transferable = clipboard.getClipEntry()?.asAwtTransferable ?: return@launch
                        val text = withContext(Dispatchers.IO) {
                            if (!transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) return@withContext null
                            runCatching {
                                transferable.getTransferData(DataFlavor.stringFlavor) as? String
                            }.getOrNull()?.trim()
                        } ?: return@launch
                        input = text
                        filePath = null
                    }
                },
                onBrowse = ::pickFile,
                onFolder = ::pickFolder,
            )
            SubLine(
                candidate = candidate,
                invalid = candidate == null && filePath == null && input.isNotBlank(),
                blockedEntry = blockedEntry,
                duplicate = blockedEntry == null && duplicate != null,
                developerOptions = developerOptions,
                builtIn = builtIn,
            )
        }

        when {
            blockedEntry != null -> GhostCard(
                position = position,
                dropHover = dropHover,
                modifier = Modifier.dragAndDropTarget(shouldStartDragAndDrop = { !builtIn }, target = dropTarget),
            )
            duplicate != null -> DuplicateCard(
                duplicate = duplicate,
                total = others.size + if (isEdit) 1 else 0,
                version = sourceVersions[duplicate.source.id],
                dropHover = dropHover,
                modifier = Modifier.dragAndDropTarget(shouldStartDragAndDrop = { !builtIn }, target = dropTarget),
            )
            candidate != null -> PreviewCard(
                candidate = candidate,
                source = previewSource(candidate, name, editing),
                position = position,
                name = name,
                nameEditable = !builtIn,
                onName = { name = it; nameTouched = true },
                preRelease = preRelease,
                onPreRelease = { preRelease = it; preTouched = true },
                lookup = lookup,
                local = local,
                isNew = !isEdit,
                dropHover = dropHover,
                modifier = Modifier.dragAndDropTarget(shouldStartDragAndDrop = { !builtIn }, target = dropTarget),
            )
            else -> GhostCard(
                position = position,
                dropHover = dropHover,
                modifier = Modifier.dragAndDropTarget(shouldStartDragAndDrop = { !builtIn }, target = dropTarget),
            )
        }

        if (!isEdit) {
            val uriHandler = LocalUriHandler.current
            val configRepository: ConfigRepository = koinInject()
            var showCommunityNotice by remember { mutableStateOf(false) }
            SourceMoreAppsCard(
                onClick = {
                    scope.launch {
                        if (configRepository.loadConfig().communityNoticeAcknowledged) {
                            uriHandler.openUri(AppConstants.COMMUNITY_PATCHES_URL)
                        } else {
                            showCommunityNotice = true
                        }
                    }
                },
            )
            if (showCommunityNotice) {
                CommunityPatchesNoticeDialog(
                    onDismiss = { showCommunityNotice = false },
                    onConfirm = {
                        showCommunityNotice = false
                        scope.launch {
                            configRepository.setCommunityNoticeAcknowledged(true)
                            uriHandler.openUri(AppConstants.COMMUNITY_PATCHES_URL)
                        }
                    },
                )
            }
        }

        if (blockedEntry == null && duplicate == null && related != null) {
            Note(
                icon = MorpheIcons.Info,
                tint = primary,
                text = stringResource(Res.string.patch_source_dialog_pr_of, related.second.name, related.first),
            )
        }
    }
}

@Composable
private fun CardBanner(
    icon: ImageVector,
    text: String,
    tint: Color,
    background: Color,
    trailing: String? = null,
) {
    val labelStyle = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = labelStyle,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = labelStyle,
                color = tint.copy(alpha = 0.72f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InlineCallout(
    icon: ImageVector,
    text: String,
    tint: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text,
            style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = tint,
        )
    }
}

@Composable
private fun SourceMoreAppsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = if (MorpheTheme.corners.isSharp) RoundedCornerShape(0.dp) else RoundedCornerShape(MorpheTheme.shapes.mediumDp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .outlineBorder(scheme.outlineVariant, shape)
            .handCursor()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MorpheAppAvatar(
            name = stringResource(Res.string.home_more_apps_title),
            size = MorpheAvatarSize.ROW,
            onGradient = false,
            vectorIcon = MorpheIcons.Add,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.home_more_apps_title),
                style = MorpheTheme.typography.titleMedium.copy(
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(Res.string.home_more_apps_subtitle),
                style = MorpheTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Header(
    isEdit: Boolean,
    onClose: () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(if (isEdit) Res.string.patch_source_dialog_edit_title else Res.string.add_source),
                style = MorpheTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = scheme.onSurface,
            )
        }
        trailing()
        Box(Modifier.align(Alignment.Top)) {
            MorpheIconButton(
                icon = MorpheIcons.Close,
                contentDescription = stringResource(Res.string.close),
                size = MorpheIconButtonSize.COMPACT,
                variant = MorpheIconButtonVariant.GHOST,
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun PriorityLineup(
    others: List<PatchSource>,
    position: Int,
    total: Int,
    candidate: PatchSource?,
    onPosition: (Int) -> Unit,
    onFocusChange: (Boolean) -> Unit,
) {
    val colors = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PositionField(position, total, onPosition, onFocusChange)
        Spacer(Modifier.width(2.dp))
        LineupArrow(left = true, enabled = position > 1) { onPosition(position - 1) }
        val start = (position - 1 - LINEUP_WINDOW / 2).coerceIn(0, (total - LINEUP_WINDOW).coerceAtLeast(0))
        val end = (start + LINEUP_WINDOW).coerceAtMost(total)
        for (slot in start until end) {
            val number = slot + 1
            if (number == position) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .border(1.5.dp, colors.primary, RoundedCornerShape(9.dp))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (candidate != null) {
                        SourceLogo(candidate, 22.dp)
                    } else {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(colors.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(MorpheIcons.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            } else {
                val other = others.getOrNull(if (number < position) slot else slot - 1) ?: continue
                val hover = remember { MutableInteractionSource() }
                val hovered by hover.collectIsHoveredAsState()
                val moveRes = if (number > position) {
                    Res.string.patch_source_dialog_move_after
                } else {
                    Res.string.patch_source_dialog_move_to
                }
                MorpheTooltip(text = stringResource(moveRes, number, other.name)) {
                    Box(
                        modifier = Modifier
                            .alpha(if (hovered) 0.95f else 0.45f)
                            .hoverable(hover)
                            .handCursor()
                            .clickable(interactionSource = hover, indication = null, role = Role.Button) { onPosition(number) },
                    ) {
                        SourceLogo(other, 22.dp)
                    }
                }
            }
        }
        LineupArrow(left = false, enabled = position < total) { onPosition(position + 1) }
        if (total > LINEUP_WINDOW) {
            Text("…", color = scheme.onSurfaceVariant.copy(alpha = 0.5f), style = MorpheTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun PositionField(position: Int, total: Int, onPosition: (Int) -> Unit, onFocusChange: (Boolean) -> Unit) {
    val colors = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val textState = rememberTextFieldState(position.toString())
    val currentPosition by rememberUpdatedState(position)
    val currentTotal by rememberUpdatedState(total)
    val currentOnPosition by rememberUpdatedState(onPosition)
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(position, focused) {
        if (!focused || textState.text.toString().toIntOrNull() != null) {
            val s = position.toString()
            if (textState.text.toString() != s) textState.setTextAndPlaceCursorAtEnd(s)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .drop(1)
            .collect { digits ->
                digits.toIntOrNull()?.takeIf { it > 0 }?.let { entered ->
                    val coerced = entered.coerceAtMost(currentTotal)
                    if (coerced != currentPosition) currentOnPosition(coerced)
                }
            }
    }
    val border by animateColorAsState(if (focused) colors.primary else colors.primary.copy(alpha = 0.35f))
    val shape = RoundedCornerShape(7.dp)
    val style = TextStyle(fontFamily = MorpheMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
    MorpheTooltip(text = stringResource(Res.string.patch_source_dialog_priority_tooltip)) {
        Row(
            modifier = Modifier
                .height(26.dp)
                .clip(shape)
                .background(if (focused) colors.primary.copy(alpha = 0.08f) else Color.Transparent)
                .border(1.dp, border, shape)
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("#", style = style)
            BasicTextField(
                state = textState,
                inputTransformation = InputTransformation {
                    val digits = asCharSequence().filter(Char::isDigit).take(3)
                    if (digits.toString() != asCharSequence().toString()) {
                        replace(0, length, digits)
                    }
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = style,
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier
                    .width(IntrinsicSize.Min)
                    .widthIn(min = 8.dp)
                    .onFocusChanged {
                        focused = it.isFocused
                        onFocusChange(it.isFocused)
                        if (it.isFocused) textState.edit { selectAll() }
                    }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionUp -> { onPosition((position - 1).coerceAtLeast(1)); true }
                            Key.DirectionDown -> { onPosition((position + 1).coerceAtMost(total)); true }
                            Key.Enter, Key.NumPadEnter, Key.Escape -> { focusManager.clearFocus(); true }
                            else -> false
                        }
                    },
            )
            Text("/$total", style = style.copy(color = scheme.onSurfaceVariant.copy(alpha = 0.45f), fontWeight = FontWeight.Medium))
        }
    }
}

@Composable
private fun LineupArrow(left: Boolean, enabled: Boolean, onClick: () -> Unit) {
    MorpheIconButton(
        icon = MorpheIcons.KeyboardArrowRight,
        contentDescription = stringResource(if (left) Res.string.patch_source_dialog_priority_up else Res.string.patch_source_dialog_priority_down),
        size = MorpheIconButtonSize.COMPACT,
        variant = MorpheIconButtonVariant.GHOST,
        enabled = enabled,
        iconModifier = if (left) Modifier.rotate(180f) else Modifier,
        modifier = Modifier.width(22.dp),
        onClick = onClick,
    )
}

@Composable
private fun SourceField(
    input: String,
    filePath: String?,
    candidate: Candidate?,
    invalid: Boolean,
    blocked: Boolean,
    duplicate: Boolean,
    readOnly: Boolean,
    developerOptions: Boolean,
    preRelease: Boolean,
    onInput: (String) -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit,
    onBrowse: () -> Unit,
    onFolder: () -> Unit,
) {
    (val primary, val warning, val danger) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    val focusRequester = remember { FocusRequester() }
    val textState = rememberTextFieldState(input)
    val currentInput by rememberUpdatedState(input)
    val currentOnInput by rememberUpdatedState(onInput)
    LaunchedEffect(input) {
        if (textState.text.toString() != input) textState.setTextAndPlaceCursorAtEnd(input)
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .drop(1)
            .collect { newText ->
                if (newText != currentInput) currentOnInput(newText)
            }
    }
    val border by animateColorAsState(
        when {
            blocked || invalid -> danger.copy(alpha = 0.7f)
            duplicate -> warning.copy(alpha = 0.7f)
            focused -> primary
            else -> scheme.outlineVariant
        }
    )
    val shape = MorpheTheme.shapes.medium
    LaunchedEffect(Unit) {
        if (!readOnly && filePath == null) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(scheme.surfaceContainerLowest)
            .border(if (focused) 1.5.dp else 1.dp, border, shape)
            .padding(start = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (candidate != null) {
            KindPill(candidate, preRelease && candidate.supportsPrerelease)
        } else {
            Icon(
                MorpheIcons.Link,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 6.dp).size(18.dp),
            )
        }
        val textStyle = MorpheTheme.typography.bodyMedium.copy(color = scheme.onSurface)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (filePath != null) {
                Text(
                    text = File(filePath).name,
                    style = textStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                if (textState.text.isEmpty()) {
                    Text(
                        stringResource(Res.string.patch_source_dialog_field_placeholder),
                        style = MorpheTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    readOnly = readOnly,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(primary),
                    interactionSource = focus,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
        }
        if (readOnly) return@Row
        if (input.isNotEmpty() || filePath != null) {
            MorpheIconButton(
                icon = MorpheIcons.Close,
                contentDescription = stringResource(Res.string.clear),
                size = MorpheIconButtonSize.COMPACT,
                variant = MorpheIconButtonVariant.GHOST,
                onClick = onClear,
            )
        } else {
            FieldAction(stringResource(Res.string.patch_source_dialog_paste), null, onPaste)
            Box(Modifier.width(1.dp).height(18.dp).background(scheme.outlineVariant))
            FieldAction(".mpp", MorpheIcons.Description, onBrowse)
            if (developerOptions) {
                MorpheTooltip(text = stringResource(Res.string.patch_source_dialog_picker_select_folder)) {
                    MorpheIconButton(
                        icon = MorpheIcons.FolderOpen,
                        contentDescription = stringResource(Res.string.folder),
                        size = MorpheIconButtonSize.COMPACT,
                        variant = MorpheIconButtonVariant.GHOST,
                        onClick = onFolder,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldAction(label: String, icon: ImageVector?, onClick: () -> Unit) {
    MorpheButton(
        label = label,
        icon = icon,
        variant = MorpheButtonVariant.GHOST,
        size = MorpheButtonSize.COMPACT,
        onClick = onClick,
    )
}

@Composable
private fun KindPill(candidate: Candidate, preRelease: Boolean) {
    (val primary, val warning) = MorpheTheme.colors
    val tint = if (preRelease) warning else primary
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(MorpheTheme.shapes.small)
            .background(tint.copy(alpha = 0.13f))
            .padding(start = 8.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(candidate.icon(), contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            stringResource(candidate.kind.label),
            style = MorpheTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun SubLine(
    candidate: Candidate?,
    invalid: Boolean,
    blockedEntry: BlocklistRepository.BlockedEntry?,
    duplicate: Boolean,
    developerOptions: Boolean,
    builtIn: Boolean,
) {
    (val warning, val danger) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    when {
        builtIn -> FieldHintBar(MorpheIcons.Info, scheme.onSurfaceVariant, stringResource(Res.string.patch_source_dialog_builtin_note))
        blockedEntry != null -> {
            val reason = blockedEntry.reason?.trim()?.takeIf { it.isNotEmpty() }
                ?.replaceFirstChar { it.uppercaseChar() }
            val text = if (reason != null) {
                stringResource(Res.string.patch_source_dialog_error_blocked_with_reason, reason)
            } else {
                stringResource(Res.string.patch_source_dialog_error_blocked)
            }
            FieldHintBar(MorpheIcons.Block, danger, text)
        }
        invalid -> FieldHintBar(MorpheIcons.Error, danger, stringResource(Res.string.patch_source_dialog_error_invalid_url))
        duplicate -> return
        candidate != null -> candidate.via?.let { via ->
            val pre = via == Via.DEV_BRANCH || via == Via.DEV_BUNDLE
            FieldHintBar(
                icon = if (pre) MorpheIcons.Warning else MorpheIcons.Info,
                tint = if (pre) warning else scheme.onSurfaceVariant,
                text = viaText(via, candidate),
            )
        }
        else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Kind.entries.filter { it != Kind.FOLDER || developerOptions }.forEach { kind ->
                Row(
                    modifier = Modifier
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .outlineBorder(scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(kind.icon, contentDescription = null, tint = scheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(11.dp))
                    Text(
                        stringResource(kind.label),
                        style = MorpheTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun viaText(via: Via, candidate: Candidate): String = when (via) {
    Via.DEEP_LINK -> stringResource(Res.string.patch_source_dialog_via_deep_link)
    Via.BARE -> stringResource(Res.string.patch_source_dialog_via_bare)
    Via.DEV_BRANCH -> stringResource(Res.string.patch_source_dialog_via_dev_branch)
    Via.MAIN_BRANCH -> stringResource(Res.string.patch_source_dialog_via_main_branch)
    Via.RELEASE -> stringResource(Res.string.patch_source_dialog_via_release, candidate.viaDetail.orEmpty())
    Via.DEV_BUNDLE -> stringResource(Res.string.patch_source_dialog_via_dev_bundle)
    Via.MAIN_BUNDLE -> stringResource(Res.string.patch_source_dialog_via_main_bundle)
    Via.OTHER_BUNDLE -> stringResource(Res.string.patch_source_dialog_via_other_bundle, candidate.viaDetail.orEmpty())
}

@Composable
private fun FieldHintBar(icon: ImageVector, tint: Color, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = tint,
        )
    }
}

@Composable
internal fun Note(icon: ImageVector, tint: Color, text: String, textColor: Color? = null) {
    Row(
        modifier = Modifier.padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(top = 1.dp).size(14.dp))
        Text(
            text,
            style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = textColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PreviewCard(
    candidate: Candidate,
    source: PatchSource,
    position: Int,
    name: String,
    nameEditable: Boolean,
    onName: (String) -> Unit,
    preRelease: Boolean,
    onPreRelease: (Boolean) -> Unit,
    lookup: Lookup,
    local: LocalInfo?,
    isNew: Boolean,
    dropHover: Boolean = false,
    modifier: Modifier = Modifier,
) {
    (val primary, val warning) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val avatar = rememberSourceAvatar(source)
    val accent = sourceAccent(source, avatar)
    val fixed = fixedNote(candidate, local)
    val isPreReleaseWarning = !dropHover && preRelease && candidate.supportsPrerelease
    val bg = if (dropHover) primary.copy(alpha = 0.08f).compositeOverSurface(scheme.surfaceContainerLow) else scheme.surfaceContainerLow
    val borderColor = when {
        dropHover -> primary
        isPreReleaseWarning -> warning.copy(alpha = 0.5f)
        else -> primary.copy(alpha = 0.3f)
    }
    val borderWidth = if (dropHover) 1.5.dp else 1.dp

    Column(
        modifier
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.large)
            .background(bg)
            .border(borderWidth, borderColor, MorpheTheme.shapes.large),
    ) {
        CardBanner(
            icon = if (dropHover) MorpheIcons.CloudUpload else MorpheIcons.Info,
            text = when {
                dropHover -> stringResource(Res.string.release_to_drop)
                fixed != null -> fixed
                else -> stringResource(Res.string.source_card_loads_channel)
            },
            tint = if (dropHover) primary else scheme.onSurfaceVariant,
            background = if (dropHover) primary.copy(alpha = 0.1f) else scheme.onSurface.copy(alpha = 0.05f),
        )
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SourceAvatar(source = source, avatar = avatar, tint = accent, position = position, round = false, muted = false, ringColor = bg)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NameField(name, nameEditable, onName, Modifier.weight(1f, fill = false))
                        if (nameEditable) {
                            Icon(MorpheIcons.Edit, contentDescription = null, tint = scheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                        }
                        if (isNew) NewTag()
                    }
                    Text(
                        candidate.displayPath,
                        style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                VersionSide(candidate, lookup, local)
            }
            if (fixed == null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.heightIn(min = 28.dp)) {
                    Text(
                        stringResource(Res.string.source_card_channel),
                        style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = scheme.onSurfaceVariant,
                    )
                    MorpheChannelSwitch(preRelease = preRelease, onChange = onPreRelease, modifier = Modifier.weight(1f))
                }
            }
            if (isPreReleaseWarning) {
                InlineCallout(
                    icon = MorpheIcons.Warning,
                    text = stringResource(Res.string.patch_source_dialog_prerelease_warning),
                    tint = warning,
                )
            }
        }
    }
}

@Composable
private fun NameField(name: String, editable: Boolean, onName: (String) -> Unit, modifier: Modifier) {
    val colors = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val style = MorpheTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
    if (!editable) {
        Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
        return
    }
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    val textState = rememberTextFieldState(name)
    val currentName by rememberUpdatedState(name)
    val currentOnName by rememberUpdatedState(onName)
    LaunchedEffect(name) {
        if (textState.text.toString() != name) textState.setTextAndPlaceCursorAtEnd(name)
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .drop(1)
            .collect { newText ->
                if (newText != currentName) currentOnName(newText)
            }
    }
    BasicTextField(
        state = textState,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        interactionSource = focus,
        modifier = modifier.width(IntrinsicSize.Min).widthIn(min = 40.dp),
        decorator = { inner ->
            Column {
                inner()
                Box(
                    Modifier
                        .padding(top = 1.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (focused) colors.primary else Color.Transparent),
                )
            }
        },
    )
}

@Composable
private fun NewTag() {
    val colors = MorpheTheme.colors
    Box(
        modifier = Modifier
            .height(18.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.primary.copy(alpha = 0.1f))
            .border(1.dp, colors.primary.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(Res.string.patch_source_dialog_new_tag), style = MorpheTheme.typography.labelSmall.copy(fontSize = 10.sp), color = colors.primary)
    }
}

@Composable
private fun VersionSide(candidate: Candidate, lookup: Lookup, local: LocalInfo?) {
    (val warning, val danger) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val versionStyle = TextStyle(fontFamily = MorpheMonoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, color = scheme.onSurface)
    val metaStyle = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp)
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 180.dp)) {
        if (candidate.kind.local) {
            when {
                local == null -> Shimmer(64.dp)
                local.file == null -> StatusText(MorpheIcons.Error, stringResource(Res.string.patch_source_dialog_no_mpp), danger)
                else -> {
                    Text(local.version, style = versionStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (local.isFolder) {
                        Text(local.file.name, style = metaStyle, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            return@Column
        }
        when (lookup) {
            Lookup.Idle, Lookup.Loading -> {
                Shimmer(72.dp)
                Shimmer(52.dp, Modifier.padding(top = 7.dp).height(8.dp))
            }
            Lookup.Missing -> StatusText(MorpheIcons.Error, stringResource(Res.string.patch_source_dialog_no_releases), danger)
            Lookup.Unreachable -> StatusText(MorpheIcons.CloudOff, stringResource(Res.string.patch_source_dialog_unreachable), warning)
            is Lookup.Found -> {
                Text(lookup.version, style = versionStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                lookup.publishedAtMillis?.let {
                    Text(relativeOrShortDate(it), style = metaStyle, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusText(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = color)
    }
}

@Composable
private fun fixedNote(candidate: Candidate, local: LocalInfo?): String? = when {
    candidate.kind == Kind.FOLDER || local?.isFolder == true -> stringResource(Res.string.source_card_loads_newest)
    candidate.kind == Kind.FILE -> stringResource(Res.string.source_card_updates_manual)
    candidate.kind == Kind.PR -> stringResource(Res.string.source_card_loads_pr)
    !candidate.supportsPrerelease -> stringResource(Res.string.source_card_loads_json)
    else -> null
}

@Composable
private fun DuplicateCard(
    duplicate: Duplicate,
    total: Int,
    version: String?,
    dropHover: Boolean = false,
    modifier: Modifier = Modifier,
) {
    (val primary, val warning) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val source = duplicate.source
    val avatar = rememberSourceAvatar(source)
    val accent = sourceAccent(source, avatar)
    val baseBg = warning.copy(alpha = 0.05f).compositeOverSurface(scheme.surfaceContainerLow)
    val bg = if (dropHover) primary.copy(alpha = 0.08f).compositeOverSurface(scheme.surfaceContainerLow) else baseBg
    val border = if (dropHover) primary else warning.copy(alpha = 0.6f)
    val shape = MorpheTheme.shapes.large
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(if (dropHover) 1.5.dp else 1.dp, border, shape),
    ) {
        CardBanner(
            icon = if (dropHover) MorpheIcons.CloudUpload else MorpheIcons.ContentCopy,
            text = if (dropHover) stringResource(Res.string.release_to_drop) else stringResource(Res.string.patch_source_dialog_already_added),
            tint = if (dropHover) primary else warning,
            background = (if (dropHover) primary else warning).copy(alpha = 0.1f),
            trailing = if (!dropHover) stringResource(Res.string.patch_source_dialog_position_of, duplicate.position, total) else null,
        )
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SourceAvatar(source = source, avatar = avatar, tint = accent, position = duplicate.position, round = false, muted = false, ringColor = bg)
                Column(Modifier.weight(1f)) {
                    Text(source.name, style = MorpheTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        source.filePath ?: source.url?.substringAfter("://").orEmpty(),
                        style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    version?.let {
                        Text(it, style = TextStyle(fontFamily = MorpheMonoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface), maxLines = 1)
                    }
                    val channel = when {
                        source.type == PatchSourceType.LOCAL -> stringResource(Res.string.patch_source_dialog_kind_local)
                        source.usePreRelease -> stringResource(Res.string.version_label_prerelease)
                        else -> stringResource(Res.string.version_label_stable)
                    }
                    Text(
                        channel,
                        style = MorpheTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = if (source.usePreRelease) warning else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            if (!dropHover) {
                InlineCallout(
                    icon = MorpheIcons.Info,
                    text = if (duplicate.channelDiffers) {
                        stringResource(
                            Res.string.patch_source_dialog_duplicate_channel,
                            stringResource(if (duplicate.source.usePreRelease) Res.string.version_label_prerelease else Res.string.version_label_stable),
                        )
                    } else {
                        stringResource(Res.string.patch_source_dialog_duplicate_body)
                    },
                    tint = warning,
                )
            }
        }
    }
}

private fun Color.compositeOverSurface(surface: Color): Color {
    val a = alpha
    return Color(
        red = red * a + surface.red * (1 - a),
        green = green * a + surface.green * (1 - a),
        blue = blue * a + surface.blue * (1 - a),
        alpha = 1f,
    )
}

@Composable
private fun GhostCard(position: Int, dropHover: Boolean = false, modifier: Modifier = Modifier) {
    val colors = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val shape = MorpheTheme.shapes.large
    val dashed = if (dropHover) colors.primary else scheme.outlineVariant
    val fill by animateColorAsState(if (dropHover) colors.primary.copy(alpha = 0.06f) else Color.Transparent)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill, shape)
            .drawBehind {
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    color = dashed,
                    style = Stroke(width = if (dropHover) 1.5.dp.toPx() else 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                )
            },
    ) {
        CardBanner(
            icon = if (dropHover) MorpheIcons.CloudUpload else MorpheIcons.Description,
            text = if (dropHover) stringResource(Res.string.release_to_drop) else stringResource(Res.string.patch_source_dialog_ghost_hint),
            tint = if (dropHover) colors.primary else scheme.onSurfaceVariant,
            background = (if (dropHover) colors.primary else scheme.onSurface).copy(alpha = if (dropHover) 0.1f else 0.04f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).border(1.dp, dashed, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MorpheIcons.Link, contentDescription = null, tint = dashed, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(5.dp, 5.dp)
                        .defaultMinSize(minWidth = 17.dp)
                        .height(17.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(position.toString(), style = MorpheTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold), color = scheme.onPrimary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.fillMaxWidth(0.46f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(scheme.onSurface.copy(alpha = 0.06f)))
                Box(Modifier.fillMaxWidth(0.7f).height(7.dp).clip(RoundedCornerShape(5.dp)).background(scheme.onSurface.copy(alpha = 0.06f)))
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun fileDropTarget(
    allowFolders: Boolean,
    onHover: (Boolean) -> Unit,
    onDrop: (File) -> Unit,
): DragAndDropTarget = object : DragAndDropTarget {
    override fun onEntered(event: DragAndDropEvent) = onHover(true)
    override fun onExited(event: DragAndDropEvent) = onHover(false)
    override fun onEnded(event: DragAndDropEvent) = onHover(false)
    override fun onDrop(event: DragAndDropEvent): Boolean {
        onHover(false)
        return try {
            val transferable = event.awtTransferable
            if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return false
            @Suppress("UNCHECKED_CAST")
            val file = (transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File>).firstOrNull() ?: return false
            val ok = file.isFile && file.extension.equals("mpp", ignoreCase = true) || allowFolders && file.isDirectory
            if (ok) onDrop(file)
            ok
        } catch (_: Exception) {
            false
        }
    }
}

private enum class Kind(val label: StringResource, val icon: ImageVector) {
    GITHUB(Res.string.patch_source_dialog_kind_github, MorpheIcons.GitHub),
    GITLAB(Res.string.patch_source_dialog_kind_gitlab, MorpheIcons.GitLab),
    CODEBERG(Res.string.patch_source_dialog_kind_codeberg, MorpheIcons.Codeberg),
    PR(Res.string.patch_source_dialog_kind_pr, MorpheIcons.Route),
    JSON(Res.string.patch_source_dialog_kind_json, MorpheIcons.Link),
    FILE(Res.string.patch_source_dialog_kind_file, MorpheIcons.Description),
    FOLDER(Res.string.folder, MorpheIcons.Folder);

    val local: Boolean get() = this == FILE || this == FOLDER
    val remote: Boolean get() = !local
}

private enum class Via { DEEP_LINK, BARE, DEV_BRANCH, MAIN_BRANCH, RELEASE, DEV_BUNDLE, MAIN_BUNDLE, OTHER_BUNDLE }

private data class Candidate(
    val kind: Kind,
    val key: String,
    val canonicalUrl: String?,
    val filePath: String?,
    val displayPath: String,
    val sourceType: PatchSourceType,
    val supportsPrerelease: Boolean,
    val defaultPreRelease: Boolean,
    val repoKey: String?,
    val via: Via?,
    val viaDetail: String? = null,
) {
    fun icon(): ImageVector = when (kind) {
        Kind.PR, Kind.FILE, Kind.FOLDER -> kind.icon
        else -> sourceIcon(sourceType, canonicalUrl)
    }
}

private data class Duplicate(val source: PatchSource, val position: Int, val channelDiffers: Boolean)

private sealed interface Lookup {
    data object Idle : Lookup
    data object Loading : Lookup
    data object Missing : Lookup
    data object Unreachable : Lookup
    data class Found(val version: String, val publishedAtMillis: Long?) : Lookup
}

private class LocalInfo(val file: File?, val version: String, val suggestedName: String, val isFolder: Boolean)

private fun classify(input: String, filePath: String?): Candidate? {
    if (filePath != null) {
        val f = File(filePath)
        val folder = f.isDirectory
        return Candidate(
            kind = if (folder) Kind.FOLDER else Kind.FILE,
            key = "local:${f.absoluteFile.normalize().path.lowercase()}",
            canonicalUrl = null,
            filePath = f.absolutePath,
            displayPath = shortenHome(f.absolutePath),
            sourceType = PatchSourceType.LOCAL,
            supportsPrerelease = false,
            defaultPreRelease = false,
            repoKey = null,
            via = null,
        )
    }
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val parsed = RemotePatchSourceFactory.parse(trimmed) ?: return null
    val canonical = parsed.canonicalUrl
    val [kind, type] = when (parsed.provider) {
        PatchProvider.GITHUB -> Kind.GITHUB to PatchSourceType.GITHUB
        PatchProvider.GITLAB -> Kind.GITLAB to PatchSourceType.GITLAB
        PatchProvider.CODEBERG -> Kind.CODEBERG to PatchSourceType.CODEBERG
        PatchProvider.GITHUB_PR -> Kind.PR to PatchSourceType.GITHUB
        PatchProvider.JSON -> Kind.JSON to PatchSourceType.JSON
    }
    val normalized = RemotePatchSourceFactory.normalizeInput(trimmed)
    val inputUrl = SourceUrl.parse(if ("://" in normalized) normalized else "https://$normalized")
    var detail: String? = null
    val via = when {
        normalized.contains("morphe.software/add-source") -> Via.DEEP_LINK
        parsed.provider == PatchProvider.JSON -> when (val branch = SourceUrl.parse(canonical)?.branch) {
            null -> null
            BRANCH_DEV -> Via.DEV_BUNDLE
            BRANCH_STABLE -> Via.MAIN_BUNDLE
            else -> { detail = branch; Via.OTHER_BUNDLE }
        }
        parsed.provider == PatchProvider.GITHUB_PR -> null
        inputUrl?.codeHost == null -> Via.BARE
        inputUrl.branch == BRANCH_DEV -> Via.DEV_BRANCH
        inputUrl.branch == BRANCH_STABLE -> Via.MAIN_BRANCH
        parsed.pinnedTag != null -> { detail = parsed.pinnedTag; Via.RELEASE }
        else -> null
    }
    val display = when (parsed.provider) {
        PatchProvider.GITHUB_PR -> "${parsed.repoPath}/pull/${parsed.prNumber}"
        PatchProvider.JSON -> canonical.substringAfter("://")
        else -> parsed.repoPath
    }
    return Candidate(
        kind = kind,
        key = sourceKey(parsed),
        canonicalUrl = canonical,
        filePath = null,
        displayPath = display,
        sourceType = type,
        supportsPrerelease = parsed.supportsPrerelease,
        defaultPreRelease = parsed.defaultPreRelease,
        repoKey = if (parsed.provider == PatchProvider.GITHUB_PR) "${PatchProvider.GITHUB}:${parsed.repoPath.lowercase()}" else null,
        via = via,
        viaDetail = detail,
    )
}

private fun sourceKey(parsed: RemotePatchSourceFactory.Parsed): String = when (parsed.provider) {
    PatchProvider.JSON -> "${parsed.provider}:${parsed.canonicalUrl.lowercase()}"
    PatchProvider.GITHUB_PR -> "${parsed.provider}:${parsed.repoPath.lowercase()}#${parsed.prNumber}"
    else -> "${parsed.provider}:${parsed.repoPath.lowercase()}"
}

private fun keyOf(source: PatchSource): String? {
    if (source.type == PatchSourceType.LOCAL) {
        return source.filePath?.let { "local:${File(it).absoluteFile.normalize().path.lowercase()}" }
    }
    return source.url?.let(RemotePatchSourceFactory::parse)?.let(::sourceKey)
}

private fun findDuplicate(others: List<PatchSource>, candidate: Candidate, preRelease: Boolean): Duplicate? {
    val index = others.indexOfFirst { keyOf(it) == candidate.key }
    if (index < 0) return null
    val existing = others[index]
    val differs = candidate.supportsPrerelease && existing.type != PatchSourceType.LOCAL && existing.usePreRelease != preRelease
    return Duplicate(existing, index + 1, differs)
}

private fun relatedOf(others: List<PatchSource>, candidate: Candidate): Pair<Int, PatchSource>? {
    val repoKey = candidate.repoKey ?: return null
    val index = others.indexOfFirst { keyOf(it) == repoKey }
    return if (index < 0) null else (index + 1) to others[index]
}

private fun previewSource(candidate: Candidate, name: String, editing: PatchSource?): PatchSource = PatchSource(
    id = editing?.id ?: "preview",
    name = name.ifBlank { "?" },
    type = candidate.sourceType,
    url = candidate.canonicalUrl,
    filePath = candidate.filePath,
)

private fun readLocal(target: File, excluded: List<String>): LocalInfo {
    val folder = target.isDirectory
    val file = if (folder) PatchCache.newestMppIn(target, excluded) else target.takeIf { it.isFile }
    val manifest = file?.let { runCatching { PatchBundleManifest.of(it) }.getOrNull() }
    return LocalInfo(
        file = file,
        version = manifest?.version ?: file?.nameWithoutExtension.orEmpty(),
        suggestedName = manifest?.name?.takeIf { it.isNotBlank() } ?: if (folder) target.name else target.nameWithoutExtension,
        isFolder = folder,
    )
}

private suspend fun lookUpLatest(url: String, preRelease: Boolean, httpClient: HttpClient): Lookup {
    val remote = RemotePatchSourceFactory.from(url, httpClient) ?: return Lookup.Unreachable
    return try {
        val fromManifest = if (remote.provider != PatchProvider.GITHUB_PR) {
            remote.fetchLatestFromManifest(preRelease).getOrNull()
        } else {
            null
        }
        val release = fromManifest ?: remote.listReleases().getOrElse { return Lookup.Unreachable }
            .filter { !it.draft }
            .let { all -> all.firstOrNull { preRelease || !it.isPrerelease } ?: all.firstOrNull() }
        release?.toFound() ?: Lookup.Missing
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Lookup.Unreachable
    }
}

private fun Release.toFound(): Lookup.Found = Lookup.Found(
    version = tagName,
    publishedAtMillis = (publishedAt ?: createdAt)?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
)

private fun shortenHome(path: String): String {
    val home = System.getProperty("user.home") ?: return path
    return if (path.startsWith(home)) "~" + path.removePrefix(home) else path
}

private data class LocalSourceConfig(
    val developerOptions: Boolean,
    val lastLocalPatchDir: String?,
    val excludedMppPatterns: List<String>,
)

@Composable
private fun rememberLocalSourceConfig(engineConfigRepository: EngineConfigRepository): LocalSourceConfig {
    val config by engineConfigRepository.configFlow.collectAsState()
    LaunchedEffect(Unit) {
        engineConfigRepository.loadConfig()
    }
    return LocalSourceConfig(
        developerOptions = config?.developerOptions ?: false,
        lastLocalPatchDir = config?.lastLocalPatchDir,
        excludedMppPatterns = config?.excludedMppPatterns ?: emptyList(),
    )
}