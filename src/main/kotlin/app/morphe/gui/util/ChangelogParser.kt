/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import app.morphe.engine.util.isNewerVersion
import app.morphe.engine.util.normalizeVersion

data class ChangelogEntry(
    val version: String,
    val date: String?,
    val content: String,
    val scopedBullets: Map<String, List<String>> = emptyMap(),
    val unscopedBullets: List<String> = emptyList(),
)

/**
 * Identifies an app inside a changelog: [appNames] in scopes or unscoped text,
 * distinctive segments of [packageName] in scopes, and applied [patchNames].
 * [otherAppNames] prevents unrelated apps in the same bundle from matching.
 */
data class ChangelogSubject(
    val appNames: Set<String>,
    val patchNames: Set<String> = emptySet(),
    val packageName: String? = null,
    val otherAppNames: Set<String> = emptySet(),
)

val ChangelogEntry.isPrerelease: Boolean get() = version.contains('-')

data class ChangelogSection(
    val kind: Kind,
    val title: String?,
    val items: List<ChangelogItem>,
) {
    enum class Kind { FEATURES, FIXES, IMPROVEMENTS, PERFORMANCE, APP_SUPPORT, OTHER }
}

data class ChangelogItem(
    val scope: String?,
    val text: String,
    val isBullet: Boolean = true,
)

enum class ChangelogBadge { INSTALLED, DOWNLOADED, PRERELEASE, LATEST }

val ChangelogSection.changeCount: Int get() = items.count { it.isBullet }

fun List<ChangelogSection>.countOf(kind: ChangelogSection.Kind): Int =
    sumOf { section -> if (section.kind == kind) section.changeCount else 0 }

object ChangelogParser {

    private val VERSION_HEADING = Regex(
        """^#{1,3}\s+(?:\S+\s+)?(?:\[([^]]+)]\([^)]*\)|([^\s\[(]+))\s+\((\d{4}-\d{2}-\d{2})\)""",
        RegexOption.IGNORE_CASE,
    )

    private val BULLET_SCOPE_RE = Regex("""^[*+-] \*\*(.+?):\*\*""")
    private val BULLET_RE = Regex("""^[*+-]\s""")

    private val EXPERIMENTAL_VERSION_ADDITION_RE = Regex(
        """^Add(?:ed)?\s+experimental\s+support\s+for\b""",
        RegexOption.IGNORE_CASE,
    )

    private val COMMIT_LINK_REGEX = Regex("""\s*\(\[([0-9a-f]{7,})]\([^)]+/commit/[^)]+\)\)""")
    private val SECTION_HEADING_RE = Regex("""^\s*#{1,6}\s+(.+?)\s*$""")
    private val HEADING_DECORATION_RE = Regex("""^[^\p{L}\p{N}]+""")
    private val LIST_ITEM_RE = Regex("""^\s*(?:[*+-]|\d+[.)])\s+(.+?)\s*$""")
    private val SCOPED_BODY_RE = Regex("""^\*\*(.+?):\*\*\s*(.*)$""")
    private val NOISE_LINE_RE = Regex(
        """^\s*(?:[-=_*~]{3,}|[<=>]{7}.*|```.*|<[^>]+>|(?:signed-off-by|co-authored-by):.*)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val QUOTE_PREFIX_RE = Regex("""^\s*>\s?""")
    private val IMAGE_RE = Regex("""!\[[^]]*]\([^)]*\)""")
    private val LINK_TARGET_RE = Regex("""]\([^)]*\)""")
    private val SCOPE_APPS_SEPARATOR_RE = Regex("[/&,]")
    private const val MIN_MENTIONED_NAME_LENGTH = 3
    private val GENERIC_PACKAGE_SEGMENTS = setOf(
        "com", "org", "net", "app", "apps", "android", "google", "mobile", "client", "free", "pro",
        "lite", "plus", "beta", "dev", "release", "global", "official", "messenger", "music", "browser",
    )

    private fun String.sanitizeContent(): String = replace(COMMIT_LINK_REGEX, "").trimEnd()

    private fun String.compact(): String = filter(Char::isLetterOrDigit).lowercase()

    private fun String.isSubstantive(): Boolean = !EXPERIMENTAL_VERSION_ADDITION_RE.containsMatchIn(this)

    private fun resolveBullets(content: String): Pair<Map<String, List<String>>, List<String>> {
        val scoped = mutableMapOf<String, MutableList<String>>()
        val unscoped = mutableListOf<String>()
        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            val match = BULLET_SCOPE_RE.find(line)
            if (match != null) {
                val scope = match.groupValues[1]
                val body = line.substring(match.value.length).trim()
                scoped.getOrPut(scope) { mutableListOf() }.add(body)
            } else if (BULLET_RE.containsMatchIn(line)) {
                unscoped += line.replaceFirst(BULLET_RE, "").trim()
            }
        }
        return scoped to unscoped
    }

    fun parse(markdown: String): List<ChangelogEntry> {
        val entries = mutableListOf<ChangelogEntry>()

        var currentVersion: String? = null
        var currentDate: String? = null
        val currentContent = StringBuilder()

        fun flush() {
            val v = currentVersion ?: return
            val raw = currentContent.toString()
            val [scoped, unscoped] = resolveBullets(raw)
            entries += ChangelogEntry(
                version = v,
                date = currentDate,
                content = raw.sanitizeContent(),
                scopedBullets = scoped,
                unscopedBullets = unscoped,
            )
        }

        for (line in markdown.lines()) {
            val match = VERSION_HEADING.find(line)
            if (match != null) {
                flush()
                currentVersion = match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
                currentDate = match.groupValues[3]
                currentContent.clear()
            } else if (currentVersion != null) {
                currentContent.appendLine(line)
            }
        }
        flush()

        return entries
    }

    fun sections(content: String): List<ChangelogSection> {
        val sections = mutableListOf<ChangelogSection>()
        var title: String? = null
        var items = mutableListOf<ChangelogItem>()

        fun flush() {
            if (items.isEmpty()) return
            sections += ChangelogSection(sectionKindOf(title), title, items)
            items = mutableListOf()
        }

        val cleaned = content.replace(COMMIT_LINK_REGEX, "").replace(IMAGE_RE, "")
        for (rawLine in cleaned.lines()) {
            val line = rawLine.replace(QUOTE_PREFIX_RE, "")
            if (line.isBlank() || NOISE_LINE_RE.matches(line)) continue

            val heading = SECTION_HEADING_RE.matchEntire(line)
            if (heading != null) {
                flush()
                title = heading.groupValues[1].replace(HEADING_DECORATION_RE, "").ifEmpty { heading.groupValues[1] }.trim()
                continue
            }

            val body = LIST_ITEM_RE.matchEntire(line)?.groupValues?.get(1)
            if (body == null) {
                items += ChangelogItem(scope = null, text = line.trim(), isBullet = false)
                continue
            }
            val scoped = SCOPED_BODY_RE.matchEntire(body)
            items += if (scoped != null) {
                ChangelogItem(scope = scoped.groupValues[1], text = scoped.groupValues[2])
            } else {
                ChangelogItem(scope = null, text = body)
            }
        }
        flush()

        return sections.sortedBy { it.kind.ordinal }
    }

    private fun sectionKindOf(title: String?): ChangelogSection.Kind = when (title?.trim()?.lowercase()) {
        "features", "new features" -> ChangelogSection.Kind.FEATURES
        "bug fixes", "fixes" -> ChangelogSection.Kind.FIXES
        "improvements" -> ChangelogSection.Kind.IMPROVEMENTS
        "performance", "performance improvements" -> ChangelogSection.Kind.PERFORMANCE
        "updated app support", "app support" -> ChangelogSection.Kind.APP_SUPPORT
        else -> ChangelogSection.Kind.OTHER
    }

    fun entriesNewerThan(
        entries: List<ChangelogEntry>,
        installedVersion: String?,
    ): List<ChangelogEntry> {
        if (installedVersion == null) return entries
        val installedDate = findVersion(entries, installedVersion)?.date
        return entries.filter { (val version, val date) ->
            isNewerVersion(version, installedVersion) &&
                (installedDate == null || date == null || date >= installedDate)
        }
    }

    /** True when a dev changelog's oldest stable baseline is still newer than [version]. */
    fun stopsAbove(entries: List<ChangelogEntry>, version: String?): Boolean {
        val baseline = entries.lastOrNull()?.takeUnless { it.isPrerelease } ?: return false
        return version != null && isNewerVersion(baseline.version, version)
    }

    /** Entries newer than [version], filling intermediate stable releases when a dev changelog stops above it. */
    fun entriesSince(
        entries: List<ChangelogEntry>,
        version: String?,
        stableHistory: List<ChangelogEntry> = emptyList(),
    ): List<ChangelogEntry> {
        val newer = entriesNewerThan(entries, version)
        if (!stopsAbove(entries, version)) return newer
        val baseline = entries.last().version
        return newer + stableHistory.filter {
            !it.isPrerelease && isNewerVersion(it.version, version) && isNewerVersion(baseline, it.version)
        }
    }

    fun hasChangesFor(
        entries: List<ChangelogEntry>,
        installedVersion: String?,
        appNames: Collection<String>,
    ): Boolean = hasChangesFor(entries, installedVersion, ChangelogSubject(appNames.toSet()))

    fun hasChangesFor(
        entries: List<ChangelogEntry>,
        installedVersion: String?,
        subject: ChangelogSubject,
    ): Boolean {
        if (subject.appNames.isEmpty()) return false
        val matcher = SubjectMatcher(subject)
        return entriesNewerThan(entries, installedVersion).any { (val scopedBullets, val unscopedBullets) ->
            scopedBullets.any { [scope, bullets] ->
                matcher.matchesScope(scope) && bullets.any { it.isSubstantive() }
            } || unscopedBullets.any { it.isSubstantive() && matcher.mentions(it) }
        }
    }

    private class SubjectMatcher(subject: ChangelogSubject) {
        private val names = subject.appNames.map { it.compact() }.filterTo(mutableSetOf(), String::isNotEmpty)
        private val otherNames = subject.otherAppNames.mapTo(mutableSetOf()) { it.compact() }
        private val segments = subject.packageName?.split('.').orEmpty()
            .filter { it.length >= MIN_MENTIONED_NAME_LENGTH && it.lowercase() !in GENERIC_PACKAGE_SEGMENTS }
            .mapTo(mutableSetOf()) { it.compact() }

        private val nameRegex = subject.appNames
            .filter { it.length >= MIN_MENTIONED_NAME_LENGTH }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("|", prefix = "(?:", postfix = ")") { Regex.escape(it) }
            ?.let { pattern ->
                Regex(
                    """(?<![\p{L}\p{N}])(?<![\p{L}\p{N}]\.)$pattern(?![\p{L}\p{N}])(?!\.[\p{L}\p{N}])""",
                    RegexOption.IGNORE_CASE,
                )
            }

        private val shadowingNames = subject.otherAppNames.filter { other ->
            subject.appNames.any { other.length > it.length && other.contains(it, ignoreCase = true) }
        }
        private val quotedPatches = subject.patchNames.map { "`$it`" }
        private val patches = subject.patchNames.mapTo(mutableSetOf()) { it.compact() }

        fun matchesScope(scope: String): Boolean {
            val apps = scope.substringBefore(" - ")
            val keys = buildSet {
                for (part in apps.split(SCOPE_APPS_SEPARATOR_RE)) {
                    part.compact().takeIf(String::isNotEmpty)?.let(::add)
                }
                apps.compact().takeIf(String::isNotEmpty)?.let(::add)
                scope.compact().takeIf(String::isNotEmpty)?.let(::add)
            }
            if (names.any { it in keys }) return true
            if (keys.any { it in otherNames }) return false
            return keys.any { it in segments } || scope.substringAfter(" - ").compact() in patches
        }

        fun mentions(bullet: String): Boolean {
            val text = shadowingNames.fold(bullet.replace(LINK_TARGET_RE, "]")) { acc, other ->
                acc.replace(other, " ", ignoreCase = true)
            }
            return nameRegex?.containsMatchIn(text) == true ||
                quotedPatches.any { text.contains(it, ignoreCase = true) }
        }
    }

    fun findVersion(entries: List<ChangelogEntry>, version: String): ChangelogEntry? {
        val normalized = version.normalizeVersion()
        return entries.firstOrNull { it.version.normalizeVersion() == normalized }
    }
}
