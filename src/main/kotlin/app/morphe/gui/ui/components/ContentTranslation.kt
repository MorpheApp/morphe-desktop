/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.LanguageRepository
import app.morphe.gui.data.translation.AUTOMATIC_TRANSLATION
import app.morphe.gui.data.translation.ContentTranslator
import app.morphe.gui.data.translation.toTranslationLocale
import app.morphe.gui.data.translation.translationLanguage
import app.morphe.gui.systemDefaultLocale
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.util.ChangelogSection
import app.morphe.gui.util.mapItemTexts
import app.morphe.morphe_desktop.generated.resources.*
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

// Texts per prefetch batch before bumping revision.
private const val PREFETCH_BATCH = 50

/** App-wide translation state for changelogs and patch descriptions, persisted across launches. */
@Stable
class ContentTranslation(
    private val configRepository: ConfigRepository,
    private val translator: ContentTranslator,
    private val toast: MorpheToastState,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var isChosen by mutableStateOf(false)
    private var chosenLanguage by mutableStateOf(AUTOMATIC_TRANSLATION)
    private var appLanguage by mutableStateOf(LanguageRepository.SYSTEM_CODE)
    private var initialized = false

    /** Target language code, or null for English. */
    private val language: String?
        get() = translationLanguage(
            chosen = chosenLanguage,
            appLocale = toTranslationLocale(appLanguage),
            deviceLocales = listOf(systemDefaultLocale),
        )

    val activeLanguage: String?
        get() = language?.takeIf { isChosen }

    val isAvailable: Boolean get() = language != null

    val isEnabled: Boolean get() = isChosen && isAvailable

    /** Incremented after each prefetch batch so search matchers re-evaluate. */
    var revision by mutableIntStateOf(0)
        private set

    fun initialize(config: AppConfig) {
        if (initialized) return
        initialized = true
        isChosen = config.translateContent
        chosenLanguage = config.translationLanguage
        appLanguage = config.language
    }

    fun onAppLanguageChanged(languageCode: String) {
        appLanguage = languageCode
    }

    fun setTranslationLanguage(languageCode: String) {
        chosenLanguage = languageCode
        scope.launch { configRepository.setTranslationLanguage(languageCode) }
    }

    fun toggle() = choose(!isEnabled)

    fun cached(text: String): String? {
        val target = activeLanguage ?: return null
        return translator.cached(text, target)
    }

    suspend fun translate(text: String): String? = translateAll(listOf(text))?.single()

    /** Translates [texts]; disables translation and returns null on failure. */
    suspend fun translateAll(texts: List<String>): List<String>? {
        val target = language ?: return null
        return try {
            translator.translate(texts, target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Disable on first failure so concurrent requests don't spam error toasts.
            if (isEnabled) {
                choose(false)
                reportFailure(e)
            }
            null
        }
    }

    /** Translates uncached [texts] in batches so search can match them before they render. */
    suspend fun prefetch(texts: Collection<String>) {
        texts.filter { cached(it) == null }.chunked(PREFETCH_BATCH).forEach { batch ->
            translateAll(batch) ?: return
            revision++
        }
    }

    /** Returns translated [sections] from cache, or null if any item is uncached. */
    fun cached(sections: List<ChangelogSection>): List<ChangelogSection>? =
        sections.mapItemTexts { cached(it) ?: return null }

    suspend fun translate(sections: List<ChangelogSection>): List<ChangelogSection>? {
        val texts = sections.flatMap { section -> section.items.map { it.text } }
        if (texts.isEmpty()) return sections
        val translations = texts.zip(translateAll(texts) ?: return null).toMap()
        return sections.mapItemTexts(translations::getValue)
    }

    private fun choose(enabled: Boolean) {
        isChosen = enabled
        scope.launch { configRepository.setTranslateContent(enabled) }
    }

    private suspend fun reportFailure(error: Exception) {
        val message = if (error.isNetworkUnavailable()) {
            getString(Res.string.content_translation_no_network)
        } else {
            val detail = error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName.orEmpty()
            getString(Res.string.content_translation_failed, detail)
        }
        toast.show(message)
    }
}

private fun Throwable.isNetworkUnavailable(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        if (
            current is UnknownHostException ||
            current is ConnectException ||
            current is NoRouteToHostException ||
            current is UnresolvedAddressException
        ) {
            return true
        }
        current = current.cause
    }
    return false
}

/** Returns translated [text] once loaded (falling back to the original). For external content, not app UI strings. */
@Composable
fun rememberTranslated(text: String): String {
    val translation: ContentTranslation = koinInject()
    val activeLanguage = translation.activeLanguage ?: return text

    val translated by produceState(initialValue = translation.cached(text), translation, activeLanguage, text) {
        value = translation.cached(text) ?: translation.translate(text)
    }
    return translated ?: text
}

@Composable
fun rememberTranslated(sections: List<ChangelogSection>): List<ChangelogSection> {
    val translation: ContentTranslation = koinInject()
    val activeLanguage = translation.activeLanguage ?: return sections

    val translated by produceState(initialValue = translation.cached(sections), translation, activeLanguage, sections) {
        value = translation.cached(sections) ?: translation.translate(sections)
    }
    return translated ?: sections
}

@Composable
fun PrefetchTranslations(texts: Collection<String>) {
    val translation: ContentTranslation = koinInject()
    val activeLanguage = translation.activeLanguage
    LaunchedEffect(translation, activeLanguage, texts) {
        if (activeLanguage != null) translation.prefetch(texts)
    }
}

/** Returns a predicate matching [items] against [query] by [matchesOriginal] or cached translated text (prefetched in background). */
@Composable
fun <T> rememberTranslatedMatcher(
    query: String,
    items: List<T>,
    translatable: (T) -> String?,
    matchesOriginal: (item: T, query: String) -> Boolean,
): (T) -> Boolean {
    val translation: ContentTranslation = koinInject()
    val texts = remember(items) { items.mapNotNull(translatable).distinct() }
    PrefetchTranslations(texts)

    val activeLanguage = translation.activeLanguage
    // Only subscribe to revision while searching to avoid unnecessary recompositions during prefetch.
    val revision = if (query.isBlank()) 0 else translation.revision
    return remember(query, activeLanguage, revision) {
        { item ->
            query.isBlank() || matchesOriginal(item, query) ||
                translatable(item)?.let(translation::cached)?.contains(query, ignoreCase = true) == true
        }
    }
}

@Composable
fun TranslateToggleButton(modifier: Modifier = Modifier) {
    val translation: ContentTranslation = koinInject()
    if (!translation.isAvailable) return

    MorpheButton(
        label = stringResource(
            if (translation.isEnabled) Res.string.content_show_original else Res.string.content_translate
        ),
        icon = MorpheIcons.Translate,
        onClick = translation::toggle,
        variant = if (translation.isEnabled) MorpheButtonVariant.PRIMARY else MorpheButtonVariant.OUTLINED,
        size = MorpheButtonSize.COMPACT,
        modifier = modifier,
    )
}

@Composable
fun TranslateToggleIconButton(modifier: Modifier = Modifier) {
    val translation: ContentTranslation = koinInject()
    if (!translation.isAvailable) return

    val label = stringResource(
        if (translation.isEnabled) Res.string.content_show_original else Res.string.content_translate
    )
    MorpheTooltip(label) {
        MorpheIconButton(
            onClick = translation::toggle,
            icon = MorpheIcons.Translate,
            contentDescription = label,
            size = MorpheIconButtonSize.TOP_BAR,
            variant = if (translation.isEnabled) MorpheIconButtonVariant.PRIMARY else MorpheIconButtonVariant.SURFACE,
            modifier = modifier,
        )
    }
}
