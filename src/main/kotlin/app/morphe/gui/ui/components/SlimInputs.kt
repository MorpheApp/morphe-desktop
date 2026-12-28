/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/** Group container that pairs an input component with a top label. */
@Composable
internal fun LabeledField(
    label: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Compact single-line text input with custom decoration and optional trailing slot. */
@Composable
internal fun SlimTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val dimens = MorpheTheme.dimens
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { newText ->
                if (newText != currentValue) currentOnValueChange(newText)
            }
    }

    val borderWidth by animateDpAsState(
        if (isFocused) 1.5.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "slimFieldBorderWidth",
    )
    val containerColor by animateColorAsState(
        if (isFocused) MorpheTheme.colors.primary.copy(alpha = 0.04f) else Color.Transparent,
        animationSpec = MorpheMotion.fastTween(),
        label = "slimFieldBg",
    )
    val borderColor by animateColorAsState(
        when {
            isError -> MorpheTheme.colors.danger
            isFocused -> MorpheTheme.colors.primary.copy(alpha = MorpheTheme.alphas.borderFocus)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = MorpheTheme.alphas.borderMuted)
        },
        animationSpec = MorpheMotion.fastTween(),
        label = "slimFieldBorder",
    )

    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        readOnly = readOnly,
        enabled = enabled,
        interactionSource = interactionSource,
        textStyle = MorpheTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(if (isError) MorpheTheme.colors.danger else MorpheTheme.colors.primary),
        modifier = modifier
            .height(dimens.controlHeight)
            .clip(MorpheTheme.shapes.small)
            .background(containerColor)
            .border(borderWidth, borderColor, MorpheTheme.shapes.small),
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = if (trailing != null) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MorpheTheme.typography.bodySmall,
                            color = muted.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (trailing != null) trailing()
            }
        },
    )
}

/** Compact search field with leading search icon, placeholder, and clear button. */
@Composable
internal fun SlimSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = stringResource(Res.string.search),
    modifier: Modifier = Modifier,
    maxWidth: Dp? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val dimens = MorpheTheme.dimens
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { newText ->
                if (newText != currentValue) currentOnValueChange(newText)
            }
    }

    val borderWidth by animateDpAsState(
        if (isFocused) 1.5.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "slimSearchBorderWidth",
    )
    val searchBg by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        animationSpec = MorpheMotion.fastTween(),
        label = "slimSearchBg",
    )
    val borderColor by animateColorAsState(
        if (isFocused) MorpheTheme.colors.primary.copy(alpha = MorpheTheme.alphas.borderFocus)
        else MaterialTheme.colorScheme.outline.copy(alpha = MorpheTheme.alphas.borderMuted),
        animationSpec = MorpheMotion.fastTween(),
        label = "slimSearchBorder",
    )

    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        textStyle = MorpheTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MorpheTheme.colors.primary),
        modifier = modifier
            .then(if (maxWidth != null) Modifier.widthIn(max = maxWidth) else Modifier)
            .fillMaxWidth()
            .height(dimens.controlHeight)
            .clip(MorpheTheme.shapes.small)
            .background(searchBg)
            .outlineBorder(
                color = borderColor,
                shape = MorpheTheme.shapes.small,
                width = borderWidth,
                enabled = isFocused || MorpheTheme.outlines,
            ),
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MorpheIcons.Search,
                    contentDescription = null,
                    tint = muted.copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MorpheTheme.typography.bodySmall,
                            color = muted.copy(alpha = 0.4f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                AnimatedVisibility(
                    visible = state.text.isNotEmpty(),
                    enter = fadeIn(MorpheMotion.fastTween()) + scaleIn(MorpheMotion.fastTween()),
                    exit = fadeOut(MorpheMotion.fastTween()) + scaleOut(MorpheMotion.fastTween()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(6.dp))
                        MorpheIconButton(
                            icon = MorpheIcons.Clear,
                            contentDescription = stringResource(Res.string.clear),
                            size = MorpheIconButtonSize.TINY,
                            variant = MorpheIconButtonVariant.GHOST,
                            onClick = { onValueChange("") },
                        )
                    }
                }
                if (trailing != null) {
                    trailing()
                }
            }
        },
    )
}

/** Compact password field with integrated visibility toggle button. */
@Composable
internal fun SlimPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    showClearButton: Boolean = false,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val dimens = MorpheTheme.dimens
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { newText ->
                if (newText != currentValue) currentOnValueChange(newText)
            }
    }

    val borderWidth by animateDpAsState(
        if (isFocused || isError) 1.5.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "slimPasswordBorderWidth",
    )
    val containerColor by animateColorAsState(
        when {
            isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.04f)
            isFocused -> MorpheTheme.colors.primary.copy(alpha = 0.04f)
            else -> Color.Transparent
        },
        animationSpec = MorpheMotion.fastTween(),
        label = "slimPasswordBg",
    )
    val borderColor by animateColorAsState(
        when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> MorpheTheme.colors.primary.copy(alpha = MorpheTheme.alphas.borderFocus)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = MorpheTheme.alphas.borderMuted)
        },
        animationSpec = MorpheMotion.fastTween(),
        label = "slimPasswordBorder",
    )

    BasicSecureTextField(
        state = state,
        enabled = enabled,
        interactionSource = interactionSource,
        textObfuscationMode = if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        textStyle = MorpheTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MorpheTheme.colors.primary),
        modifier = modifier
            .height(dimens.controlHeight)
            .clip(MorpheTheme.shapes.small)
            .background(containerColor)
            .border(borderWidth, borderColor, MorpheTheme.shapes.small),
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MorpheTheme.typography.bodySmall,
                            color = muted.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (showClearButton) {
                    AnimatedVisibility(
                        visible = enabled && state.text.isNotEmpty(),
                        enter = fadeIn(MorpheMotion.fastTween()) + scaleIn(MorpheMotion.fastTween()),
                        exit = fadeOut(MorpheMotion.fastTween()) + scaleOut(MorpheMotion.fastTween()),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(4.dp))
                            MorpheIconButton(
                                icon = MorpheIcons.Clear,
                                contentDescription = stringResource(Res.string.clear),
                                size = MorpheIconButtonSize.TINY,
                                variant = MorpheIconButtonVariant.GHOST,
                                onClick = { currentOnValueChange("") },
                            )
                        }
                    }
                }
                MorpheIconButton(
                    icon = if (passwordVisible) MorpheIcons.VisibilityOff else MorpheIcons.Visibility,
                    contentDescription = stringResource(
                        if (passwordVisible) Res.string.settings_signing_password_hide
                        else Res.string.settings_signing_password_show
                    ),
                    size = MorpheIconButtonSize.COMPACT,
                    variant = MorpheIconButtonVariant.GHOST,
                    enabled = enabled,
                    onClick = { passwordVisible = !passwordVisible },
                )
            }
        },
    )
}

