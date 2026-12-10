/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.morphe.engine.network.AccessTokens
import app.morphe.engine.network.HttpService
import app.morphe.engine.network.TokenCheck
import app.morphe.engine.network.TokenHost
import app.morphe.gui.ui.components.LabeledField
import app.morphe.gui.ui.components.MorpheBannerTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.SlimPasswordField
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.autoMirrored
import app.morphe.gui.ui.icons.icon
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import io.ktor.client.HttpClient
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Stable
private class TokenForm(initialSaved: String) {
    var saved by mutableStateOf(initialSaved)
    var input by mutableStateOf(initialSaved)
    private var lastCheck by mutableStateOf<Pair<String, TokenCheck>?>(null)
    var checking by mutableStateOf(false)
        private set

    val token: String get() = input.trim()
    val check: TokenCheck? get() = lastCheck?.takeIf { it.first == token }?.second
    val isDirty: Boolean get() = token != saved

    suspend fun verdict(ask: suspend (String) -> TokenCheck): TokenCheck? {
        val asked = token
        if (asked.isEmpty()) return null
        check?.let { return it }
        checking = true
        return try {
            ask(asked).also { lastCheck = asked to it }
        } finally {
            checking = false
        }
    }
}

@Composable
internal fun AccessTokensSection(
    enabled: Boolean = true,
    problem: String? = null,
    tokens: AccessTokens = AccessTokens.shared,
) {
    val httpClient: HttpClient = koinInject()
    val http = remember(httpClient) { HttpService(httpClient) }
    val savedTokens by tokens.savedTokens.collectAsState(emptyMap())
    val rejectedHosts by tokens.rejectedHosts.collectAsState(emptySet())
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    val forms = remember(tokens) {
        TokenHost.entries.associateWith { TokenForm(savedTokens[it].orEmpty()) }
    }
    var shownHost by remember(tokens) {
        mutableStateOf(rejectedHosts.firstOrNull() ?: TokenHost.entries.first())
    }

    LaunchedEffect(savedTokens) {
        TokenHost.entries.forEach { host ->
            val form = forms.getValue(host)
            val next = savedTokens[host].orEmpty()
            val wasDirty = form.isDirty
            form.saved = next
            if (!wasDirty) form.input = next
        }
    }

    val hasUnsavedChanges = forms.values.any { it.isDirty }
    LaunchedEffect(rejectedHosts) {
        val rejected = rejectedHosts.firstOrNull()
        if (rejected != null && !hasUnsavedChanges) shownHost = rejected
    }

    val form = forms.getValue(shownHost)
    val hostName = shownHost.codeHost.label
    val anyChecking = forms.values.any { it.checking }

    LaunchedEffect(shownHost, enabled) {
        if (enabled) form.verdict { tokens.check(http, shownHost, it) }
    }

    suspend fun store(next: Map<TokenHost, String>) {
        tokens.save(next)
        TokenHost.entries.forEach { host ->
            val value = next[host].orEmpty()
            forms.getValue(host).apply {
                saved = value
                input = value
            }
        }
    }

    SettingsGroup {
        blockItem(
            key = "access_tokens_editor",
            title = stringResource(Res.string.settings_section_access_tokens),
            keywords = listOf("github", "gitlab", "pat", "token", "private", "pull request"),
            problem = problem,
        ) {
            val alpha = if (enabled) 1f else 0.5f

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TokenHost.entries.forEach { host ->
                        val isRejected = host in rejectedHosts
                        val dotColor = when {
                            isRejected -> MorpheTheme.colors.warning
                            forms.getValue(host).saved.isNotBlank() -> MorpheTheme.colors.primary
                            else -> null
                        }
                        MorpheChoiceChip(
                            text = host.codeHost.label,
                            active = host == shownHost,
                            icon = host.codeHost.icon(),
                            accent = if (isRejected) MorpheTheme.colors.warning else null,
                            trailingContent = dotColor?.let { color ->
                                { Box(Modifier.size(6.dp).clip(CircleShape).background(color)) }
                            },
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                            onClick = { shownHost = host },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$hostName Personal Access Token",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                    )
                    Text(
                        text = if (!enabled) {
                            stringResource(Res.string.disabled_while_patching)
                        } else {
                            stringResource(
                                when (shownHost) {
                                    TokenHost.GITHUB -> Res.string.settings_access_tokens_github_description
                                    TokenHost.GITLAB -> Res.string.settings_access_tokens_gitlab_description
                                }
                            )
                        },
                        style = MorpheTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    )
                }

                Column {
                    // Reset field state (e.g. password visibility) when switching hosts.
                    key(shownHost) {
                        LabeledField(label = "$hostName PAT") {
                            SlimPasswordField(
                                value = form.input,
                                onValueChange = { form.input = it },
                                placeholder = "${shownHost.tokenPrefix}xxxxxxxxxxxxxxx",
                                enabled = enabled,
                                leadingIcon = {
                                    Icon(
                                        imageVector = MorpheIcons.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                isError = form.check == TokenCheck.Rejected,
                                showClearButton = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    TokenCheckFooter(
                        hostName = hostName,
                        check = form.check,
                        checking = form.checking,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MorpheButton(
                        label = stringResource(Res.string.save),
                        icon = MorpheIcons.Save,
                        variant = MorpheButtonVariant.PRIMARY,
                        size = MorpheButtonSize.COMPACT,
                        enabled = enabled && !anyChecking && hasUnsavedChanges,
                        onClick = {
                            scope.launch {
                                val turnedDown = forms.entries.firstOrNull { (host, hostForm) ->
                                    hostForm.verdict { tokens.check(http, host, it) } == TokenCheck.Rejected
                                }
                                if (turnedDown != null) shownHost = turnedDown.key
                                else store(forms.mapValues { it.value.token })
                            }
                        },
                    )
                    if (form.saved.isNotBlank()) {
                        MorpheButton(
                            label = stringResource(Res.string.remove),
                            icon = MorpheIcons.Delete,
                            variant = MorpheButtonVariant.DANGER,
                            size = MorpheButtonSize.COMPACT,
                            enabled = enabled && !anyChecking,
                            onClick = {
                                scope.launch {
                                    val hostToRemove = shownHost
                                    store(forms.mapValues { (host, hostForm) -> if (host == hostToRemove) "" else hostForm.saved })
                                }
                            },
                        )
                    }
                }
            }
        }

        actionItem(
            key = "access_tokens_create",
            leading = {
                Icon(
                    imageVector = shownHost.codeHost.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            title = stringResource(Res.string.settings_access_token_create, hostName),
            description = stringResource(
                Res.string.settings_access_token_create_description,
                hostName,
                shownHost.scope,
            ),
            enabled = enabled,
            trailing = {
                Icon(
                    imageVector = MorpheIcons.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).autoMirrored(),
                )
            },
            onClick = { uriHandler.openUri(shownHost.createUrl) },
        )
    }
}

private data class CheckFooter(
    val text: String,
    val icon: ImageVector?,
    val tone: MorpheBannerTone,
    val loading: Boolean = false,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TokenCheckFooter(
    hostName: String,
    check: TokenCheck?,
    checking: Boolean,
) {
    val footer = when {
        checking -> CheckFooter(
            text = stringResource(Res.string.settings_access_token_checking, hostName),
            icon = null,
            tone = MorpheBannerTone.Neutral,
            loading = true,
        )
        check is TokenCheck.Valid -> CheckFooter(
            text = stringResource(Res.string.settings_access_token_account, hostName, check.account),
            icon = MorpheIcons.CheckCircle,
            tone = MorpheBannerTone.Success,
        )
        check == TokenCheck.Rejected -> CheckFooter(
            text = stringResource(Res.string.settings_access_token_rejected, hostName),
            icon = MorpheIcons.Error,
            tone = MorpheBannerTone.Error,
        )
        check == TokenCheck.Unreachable -> CheckFooter(
            text = stringResource(Res.string.settings_access_token_unreachable, hostName),
            icon = MorpheIcons.CloudOff,
            tone = MorpheBannerTone.Neutral,
        )
        else -> null
    }

    var latestFooter by remember { mutableStateOf<CheckFooter?>(null) }
    if (footer != null) latestFooter = footer

    AnimatedVisibility(
        visible = footer != null,
        enter = expandVertically(MorpheMotion.mediumTween()) + fadeIn(MorpheMotion.fastTween()),
        exit = shrinkVertically(MorpheMotion.mediumTween()) + fadeOut(MorpheMotion.fastTween()),
    ) {
        AnimatedContent(
            targetState = latestFooter,
            transitionSpec = { fadeIn(MorpheMotion.fastTween()) togetherWith fadeOut(MorpheMotion.fastTween()) },
            label = "tokenCheck",
        ) { shown ->
            if (shown != null) {
                // Keep top padding inside AnimatedVisibility so collapsing doesn't jump.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tint = shown.tone.accent
                    if (shown.loading) {
                        LoadingIndicator(modifier = Modifier.size(14.dp), color = tint)
                    } else if (shown.icon != null) {
                        Icon(
                            imageVector = shown.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = shown.text,
                        style = MorpheTheme.typography.labelSmall,
                        color = tint,
                    )
                }
            }
        }
    }
}
