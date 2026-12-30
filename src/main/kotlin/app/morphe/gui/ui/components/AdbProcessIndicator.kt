/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.AdbProcessTracker
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.ui.theme.outlineStroke
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Header pill and dropdown showing currently running user-facing ADB operations
 * (excluding short-lived background polling and probes) with manual Stop / Stop all controls.
 * Hidden when no tracked operation is active.
 */
@Composable
fun AdbProcessIndicator(modifier: Modifier = Modifier) {
    val processes by AdbProcessTracker.activeProcesses.collectAsState()
    var showPopup by remember { mutableStateOf(false) }
    var showStopAllConfirm by remember { mutableStateOf(false) }
    var stoppingIds by remember { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(processes) {
        val activeIds = processes.map { it.id }.toSet()
        stoppingIds = stoppingIds.intersect(activeIds)
        if (processes.isEmpty()) {
            showPopup = false
            showStopAllConfirm = false
        }
    }

    if (processes.isEmpty()) return

    // Tick elapsed durations once per second only while the dropdown is open.
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(showPopup) {
        while (showPopup) {
            nowMs = System.currentTimeMillis()
            delay(1.seconds)
        }
    }

    val hoverInteraction = remember { MutableInteractionSource() }
    val isDark = isSystemInDarkTheme()
    val containerAlpha = if (isDark) 0.50f else 0.70f
    val containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = containerAlpha)
    val borderAlpha = if (isDark) 0.4f else 0.6f
    val borderColor by animateColorAsState(
        MaterialTheme.colorScheme.outline.copy(alpha = borderAlpha),
        animationSpec = MorpheMotion.fastTween(),
    )

    val pillLabel = if (processes.size == 1) {
        processes.first().label
    } else {
        "${processes.size} ADB tasks"
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .height(MorpheTheme.dimens.controlHeight)
                .hoverable(hoverInteraction)
                .clip(MorpheTheme.shapes.small)
                .background(containerColor)
                .outlineBorder(borderColor, MorpheTheme.shapes.small)
                .handCursor()
                .clickable { showPopup = !showPopup },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = MorpheTheme.colors.primary,
                )

                Text(
                    text = pillLabel,
                    style = MorpheTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 170.dp),
                )

                Icon(
                    imageVector = MorpheIcons.ArrowDropDown,
                    contentDescription = "Running ADB processes",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = showPopup,
            onDismissRequest = { showPopup = false },
            shape = MorpheTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            border = outlineStroke(MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        ) {
            processes.forEach { proc ->
                val isStopping = proc.id in stoppingIds
                val elapsedSec = ((nowMs - proc.startedAtMs).coerceAtLeast(0L)) / 1_000L
                val elapsedLabel = formatElapsed(elapsedSec)
                val subtitle = listOfNotNull(
                    proc.deviceLabel?.takeIf { it.isNotBlank() },
                    elapsedLabel,
                ).joinToString(" · ")

                DropdownMenuItem(
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clip(MorpheTheme.shapes.small),
                    text = {
                        Row(
                            modifier = Modifier.widthIn(min = 240.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(MorpheTheme.colors.primary.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(10.dp),
                                    strokeWidth = 1.5.dp,
                                    color = MorpheTheme.colors.primary,
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proc.label,
                                    style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitle,
                                    style = MorpheTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(MorpheTheme.shapes.small)
                                    .background(
                                        MaterialTheme.colorScheme.error.copy(
                                            alpha = if (isStopping) 0.06f else 0.12f,
                                        )
                                    )
                                    .handCursor()
                                    .clickable(enabled = !isStopping) {
                                        if (AdbProcessTracker.stop(proc.id)) {
                                            stoppingIds = stoppingIds + proc.id
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.18f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MorpheIcons.Stop,
                                        contentDescription = "Stop ${proc.label}",
                                        modifier = Modifier.size(11.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Text(
                                    text = if (isStopping) "Stopping…" else "Stop",
                                    style = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    },
                    onClick = {},
                )
            }

            if (processes.size > 1) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clip(MorpheTheme.shapes.small),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MorpheIcons.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                text = "Stop all (${processes.size})",
                                style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    onClick = {
                        showPopup = false
                        showStopAllConfirm = true
                    },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Stops the local ADB command only; device-side changes may not roll back.",
                style = MorpheTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }

    if (showStopAllConfirm) {
        AlertDialog(
            onDismissRequest = { showStopAllConfirm = false },
            title = {
                Text(
                    text = "Stop all running ADB tasks?",
                    style = MorpheTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "Stopping local ADB commands may leave partially completed changes on the device.",
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AdbProcessTracker.stopAll()
                        stoppingIds = processes.map { it.id }.toSet()
                        showStopAllConfirm = false
                    },
                ) {
                    Text(
                        text = "Stop all",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopAllConfirm = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

private fun formatElapsed(totalSeconds: Long): String {
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (minutes > 0L) {
        "${minutes}m ${seconds.toString().padStart(2, '0')}s"
    } else {
        "${seconds}s"
    }
}
