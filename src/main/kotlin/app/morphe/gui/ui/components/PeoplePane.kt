/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.repository.PeopleRepository
import app.morphe.gui.data.repository.PeopleRepository.Contribution
import app.morphe.gui.data.repository.PeopleRepository.People
import app.morphe.gui.data.repository.PeopleRepository.Person
import app.morphe.gui.ui.components.settings.SettingsGroup
import app.morphe.gui.ui.components.settings.SettingsGroupBuilder
import app.morphe.gui.ui.components.settings.SettingsSection
import app.morphe.gui.ui.components.settings.SettingsSubViewHeader
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.autoMirrored
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.gui.util.AvatarLoader
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import io.ktor.client.HttpClient
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Which list of people behind Morphe a [PeoplePane] displays. */
enum class PeopleList {
    CONTRIBUTORS,
    SUPPORTERS,
}

private enum class ContributorPeriod(
    val label: StringResource,
    val contributors: (People) -> List<Person>,
    /** Key of the period in the API, which keys what each contributor committed in it. */
    val key: String,
) {
    ALL_TIME(Res.string.contributors_all_time, People::contributors, PeopleRepository.PERIOD_ALL_TIME),
    SIX_MONTHS(Res.string.contributors_6_months, People::contributors6Months, PeopleRepository.PERIOD_6_MONTHS),
    THREE_MONTHS(Res.string.contributors_3_months, People::contributors3Months, PeopleRepository.PERIOD_3_MONTHS),
}

private data class Project(
    val name: String,
    val organization: String,
    val url: String,
    val ownPicture: Boolean = false,
) {
    val person = Person(
        name = name,
        url = url,
        avatar = "https://${AppConstants.GITHUB_HOST}/$organization.png?size=96".takeIf { ownPicture },
    )
}

private val currentProject = Project(
    name = "Morphe",
    organization = AppConstants.MORPHE_GITHUB_ORG,
    url = "${AppConstants.DESKTOP_REPO_URL}/graphs/contributors",
    ownPicture = true,
)

private val priorProjects = listOf(
    Project(
        name = "ReVanced",
        organization = "ReVanced",
        url = "https://github.com/ReVanced/revanced-cli/graphs/contributors",
    ),
)

private val PersonCellWidth = 84.dp
private const val MIN_PERSON_COLUMNS = 3

private val AvatarSize = 56.dp

// The size a GitHub picture is served at, which the API sets for a smaller picture than ours
private val GitHubAvatarSize = Regex("""^(https://avatars\.githubusercontent\.com/.*[?&]s=)\d+$""")
private val ProjectAvatarSize = 40.dp

private val AvatarRingWidth = 2.dp
private val AvatarRingGap = 2.dp
private val AvatarRingPulseSpread = 8.dp
private const val AVATAR_RING_PULSE_MILLIS = 2400
private const val AVATAR_RING_PULSE_ALPHA = 0.8f
private const val AVATAR_RING_WAVES = 2

private const val AVATAR_STAGGER_MILLIS = 30
private const val STAGGERED_ROWS = 8
private const val AVATAR_ENTRANCE_SCALE = 0.6f
private const val AVATAR_ANIMATION_MILLIS = 220

private val PersonCellVerticalPadding = 10.dp
private val PersonRowGap = 12.dp
private val PersonColumnGap = 4.dp
private val PeriodDropdownWidth = 160.dp
private const val PERIOD_MOVE_WINDOW_NANOS = 600_000_000L
private const val PERIOD_MOVE_MAX_ROWS = 6
private val PeriodMoveSpring = spring<Float>(stiffness = 400f, dampingRatio = 0.8f)

private val SelectedRingWidth = 2.dp
private val SelectedRingGap = 2.dp
private const val UNSELECTED_PERSON_ALPHA = 0.35f

private val CardMaxWidth = 360.dp
private val CardWindowMargin = 12.dp
private val CardGap = 8.dp
private val CardPadding = 16.dp
private val CardElevation = 12.dp
private val CardArrowWidth = 16.dp
private val CardArrowDepth = 8.dp
private val CardArrowInset = 22.dp
private val CardAvatarSize = 44.dp
private val SummaryDotSize = 6.dp
private const val COMMITS_BADGE_ALPHA = 0.15f
private const val COMMITS_BADGE_HOVER_ALPHA = 0.24f
private const val COMMITS_BADGE_PRESSED_ALPHA = 0.32f
private const val CARD_OPEN_MILLIS = 200
private const val CARD_OPEN_SCALE = 0.9f
private val CardOpenEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.05f)

@Composable
fun PeoplePane(
    list: PeopleList,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(0.dp),
    peopleRepository: PeopleRepository = koinInject(),
) {
    val uriHandler = LocalUriHandler.current
    val layoutDirection = LocalLayoutDirection.current
    val people by peopleRepository.people.collectAsState()
    var unavailable by remember { mutableStateOf(false) }

    LaunchedEffect(peopleRepository) {
        unavailable = !peopleRepository.refresh()
    }

    val periods = people?.takeIf { list == PeopleList.CONTRIBUTORS }
        ?.let { loaded -> ContributorPeriod.entries.filter { it.contributors(loaded).isNotEmpty() } }
        .orEmpty()
    var pickedPeriod by rememberSaveable { mutableStateOf(ContributorPeriod.ALL_TIME) }
    val period = pickedPeriod.takeIf { it in periods } ?: ContributorPeriod.ALL_TIME

    val persons = when (list) {
        PeopleList.CONTRIBUTORS -> people?.let(period.contributors)
        PeopleList.SUPPORTERS -> people?.supporters
    }
    val shownPlaces = remember { ShownPlaces() }
    SideEffect {
        shownPlaces.places = persons.orEmpty().withIndex().associate { (place, person) -> person.url to place }
    }
    val periodChange = remember(period) { PeriodChange(shownPlaces.places) }

    // The contributor whose card is open. Changing the period or resizing the window closes it.
    val windowSize = LocalWindowInfo.current.containerSize
    var selectedName by remember(period, windowSize) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val contributorCells = remember(listState) { ContributorCells(listState) }
    // Where the list shows on the window, which the card keeps under the top of
    val listPlace = remember { CellPlace() }
    val contributionOf: (Person) -> Contribution? = { person ->
        people?.takeIf { list == PeopleList.CONTRIBUTORS }?.contribution(period.key, person)
    }

    val count = when (list) {
        PeopleList.CONTRIBUTORS -> persons?.size
        PeopleList.SUPPORTERS -> people?.supportersTotal
    }
    val titleText = stringResource(
        when (list) {
            PeopleList.CONTRIBUTORS -> Res.string.contributors
            PeopleList.SUPPORTERS -> Res.string.supporters
        }
    )
    val summary = stringResource(
        when (list) {
            PeopleList.CONTRIBUTORS -> Res.string.contributors_ranking
            PeopleList.SUPPORTERS -> Res.string.supporters_description
        }
    )
    val periodItems = periods.map { option ->
        MorpheDropdownItem(
            label = stringResource(option.label),
            selected = option == period,
            onClick = { pickedPeriod = option },
        )
    }
    val headerTitle = listOfNotNull(titleText, count?.takeIf { it > 0 }?.toString()).joinToString(" · ")

    val startPad = horizontalPadding.calculateStartPadding(layoutDirection)
    val endPad = horizontalPadding.calculateEndPadding(layoutDirection)

    Column(modifier = modifier.fillMaxSize()) {
        SettingsSubViewHeader(
            title = headerTitle,
            backDescription = stringResource(Res.string.settings_back_to_about),
            onBack = onBack,
            modifier = Modifier.padding(horizontalPadding),
            trailing = when {
                list == PeopleList.SUPPORTERS -> {
                    {
                        MorpheButton(
                            label = stringResource(Res.string.supporters_become),
                            icon = MorpheIcons.Favorite,
                            onClick = { uriHandler.openUri(AppConstants.DONATE_URL) },
                            variant = MorpheButtonVariant.PRIMARY,
                            size = MorpheButtonSize.COMPACT,
                        )
                    }
                }

                periodItems.size > 1 -> {
                    {
                        MorpheDropdown(
                            label = stringResource(period.label),
                            items = periodItems,
                            leadingIcon = MorpheIcons.DateRange,
                            modifier = Modifier.width(PeriodDropdownWidth),
                        )
                    }
                }

                else -> null
            },
        )

        Text(
            text = summary,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = startPad, end = endPad, bottom = 12.dp),
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (people == null && !unavailable) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MorpheTheme.colors.primary,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                    )
                }
            } else {
                val availableWidth = (maxWidth - startPad - endPad).coerceAtLeast(0.dp)
                val columns = (availableWidth / PersonCellWidth).toInt().coerceAtLeast(MIN_PERSON_COLUMNS)

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { listPlace.coordinates = it },
                    verticalArrangement = Arrangement.spacedBy(PersonRowGap),
                    contentPadding = PaddingValues(start = startPad, end = endPad, top = 4.dp, bottom = 24.dp),
                ) {
                    if (persons.isNullOrEmpty() && unavailable) {
                        item(key = "unavailable") {
                            UnavailableState(
                                message = stringResource(Res.string.people_unavailable),
                            )
                        }
                    }

                    peopleGrid(
                        people = persons.orEmpty(),
                        columns = columns,
                        onOpen = { uriHandler.openUri(it) },
                        periodChange = periodChange.takeIf { list == PeopleList.CONTRIBUTORS },
                        contributionOf = contributionOf,
                        selectedName = selectedName,
                        onSelect = { selectedName = it },
                        cells = contributorCells,
                    )

                    when (list) {
                        PeopleList.CONTRIBUTORS -> if (people != null || unavailable) {
                            item(key = "prior") {
                                PriorDevelopment(
                                    showCurrent = persons.isNullOrEmpty() && unavailable,
                                    onOpen = { uriHandler.openUri(it) },
                                )
                            }
                        }

                        PeopleList.SUPPORTERS -> {
                            val unlisted = (count ?: 0) - persons.orEmpty().size
                            if (!persons.isNullOrEmpty() && unlisted > 0) {
                                item(key = "unlisted") {
                                    SettingsGroup {
                                        actionItem(
                                            key = "more_supporters",
                                            leading = {
                                                Icon(
                                                    imageVector = MorpheIcons.VolunteerActivism,
                                                    contentDescription = null,
                                                    tint = MorpheTheme.colors.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            title = stringResource(Res.string.people_more, unlisted.toString()),
                                            onClick = { uriHandler.openUri(AppConstants.SUPPORTERS_URL) },
                                            trailing = { ExternalLinkIcon() },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                VerticalScrollbar(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 4.dp, bottom = 8.dp),
                    adapter = rememberScrollbarAdapter(listState),
                    style = MorpheScrollbarStyle(),
                )
            }
        }
    }

    val selectedPerson = selectedName?.let { name -> persons?.firstOrNull { it.name == name } }
    val selectedContribution = selectedPerson?.let(contributionOf)
    if (selectedPerson != null && selectedContribution != null) {
        key(selectedPerson.name) {
            ContributionCard(
                person = selectedPerson,
                contribution = selectedContribution,
                // Read as the card is placed, so it moves with the person as the list scrolls
                anchor = { contributorCells.boundsOf(selectedPerson.name) },
                listState = listState,
                listBounds = { listPlace.coordinates?.takeIf { it.isAttached }?.boundsInWindow() },
                onPressOutside = { position ->
                    // Someone else with a card switches to theirs, the same person or anything else closes it.
                    val hit = contributorCells.nameAt(position)
                        ?.takeIf { name -> persons.orEmpty().any { it.name == name && contributionOf(it) != null } }
                    selectedName = hit?.takeIf { it != selectedName }
                },
                onDismiss = { selectedName = null },
                onOpenProfile = {
                    selectedName = null
                    uriHandler.openUri(selectedPerson.url)
                },
                onOpenCommits = {
                    selectedName = null
                    uriHandler.openUri(PeopleRepository.commitSearchUrl(selectedPerson.name, selectedContribution))
                },
            )
        }
    }
}

/** Where a cell of the grid is, and who it shows, which changes as cells are reused for other people. */
private class CellPlace {
    var name: String? = null
    var coordinates: LayoutCoordinates? = null

    /** Key of the row of the list the cell is in. */
    var rowKey: Any? = null
}

/**
 * The cells of contributors who have a card, to anchor the card and to tell who a click beside it is on.
 *
 * @param listState The list the cells are in.
 */
private class ContributorCells(private val listState: LazyListState) {
    private val places = mutableMapOf<String, CellPlace>()

    fun register(name: String, place: CellPlace) {
        places[name] = place
    }

    /**
     * @return Where the cell of [name] is in the window, or null if it is not shown. A row scrolled away
     *         can be kept laid out, unplaced, for the list to reuse, so only the rows the list shows count.
     */
    fun boundsOf(name: String): Rect? {
        val place = places[name]?.takeIf { it.name == name } ?: return null
        if (listState.layoutInfo.visibleItemsInfo.none { it.key == place.rowKey }) return null
        // Not clipped to the list, which leaves nothing of a cell scrolled out of it to point at.
        return place.coordinates?.takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()) }
    }

    /** @return Name of whoever is shown at [position] in the window, if anyone with a card is. */
    fun nameAt(position: Offset): String? = places.keys.firstOrNull { boundsOf(it)?.contains(position) == true }
}

@Composable
private fun UnavailableState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = MorpheIcons.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(30.dp),
        )
        Text(
            text = message,
            style = MorpheTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * @param contributionOf What someone committed in the period shown. Clicking someone with a contribution
 *                       opens a card of it instead of their page.
 * @param selectedName Name of the person whose card is open, if any.
 */
private fun LazyListScope.peopleGrid(
    people: List<Person>,
    columns: Int,
    onOpen: (String) -> Unit,
    periodChange: PeriodChange?,
    contributionOf: (Person) -> Contribution? = { null },
    selectedName: String? = null,
    onSelect: (String?) -> Unit = {},
    cells: ContributorCells? = null,
) {
    val rows = people.chunked(columns)
    itemsIndexed(items = rows, key = { index, _ -> "row_$index" }) { index, row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PersonColumnGap),
        ) {
            row.forEachIndexed { column, person ->
                val contribution = contributionOf(person)
                val selected = contribution != null && person.name == selectedName
                val place = remember { CellPlace() }
                SideEffect {
                    place.name = person.name
                    place.rowKey = "row_$index"
                    if (contribution != null) cells?.register(person.name, place)
                }
                // A cell scrolled away is reused for another row, so where it stood no longer says
                // where this person is.
                DisposableEffect(person.name) {
                    onDispose {
                        place.name = null
                        place.coordinates = null
                        place.rowKey = null
                    }
                }
                PersonCell(
                    person = person,
                    entranceOrder = if (index < STAGGERED_ROWS) index + column else column,
                    onClick = {
                        when {
                            contribution == null -> onOpen(person.url)
                            selected -> onSelect(null)
                            else -> onSelect(person.name)
                        }
                    },
                    selected = selected,
                    dimmed = selectedName != null && !selected,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            periodChange
                                ?.let { Modifier.movesOnPeriodChange(it, person, index * columns + column, columns) }
                                ?: Modifier
                        )
                        .onGloballyPositioned { place.coordinates = it },
                )
            }
            repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
        }
    }
}

private class ShownPlaces {
    var places: Map<String, Int> = emptyMap()
}

private class PeriodChange(val places: Map<String, Int>) {
    val atNanos = System.nanoTime()
}

@Composable
private fun Modifier.movesOnPeriodChange(change: PeriodChange, person: Person, place: Int, columns: Int): Modifier {
    val from = change.places[person.url]
    val remaining = remember(change) {
        val moves = change.places.isNotEmpty() && from != place &&
            System.nanoTime() - change.atNanos < PERIOD_MOVE_WINDOW_NANOS
        Animatable(if (moves) 1f else 0f)
    }
    LaunchedEffect(change) { remaining.animateTo(0f, PeriodMoveSpring) }

    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val rowGap = with(density) { PersonRowGap.toPx() }
    val columnGap = with(density) { PersonColumnGap.toPx() }
    return graphicsLayer {
        val left = remaining.value
        if (left == 0f) return@graphicsLayer
        if (from == null) {
            val shown = (1f - left).coerceIn(0f, 1f)
            alpha = shown
            scaleX = AVATAR_ENTRANCE_SCALE + (1f - AVATAR_ENTRANCE_SCALE) * shown
            scaleY = scaleX
        } else {
            val columnShift = from % columns - place % columns
            val rowShift = (from / columns - place / columns).coerceIn(-PERIOD_MOVE_MAX_ROWS, PERIOD_MOVE_MAX_ROWS)
            translationX = columnShift * (size.width + columnGap) * left * if (mirrored) -1 else 1
            translationY = rowShift * (size.height + rowGap) * left
        }
    }
}

/**
 * @param selected Whether the card of this person is open, which rings their picture.
 * @param dimmed Whether the card of someone else is open, which fades this person.
 */
@Composable
private fun PersonCell(
    person: Person,
    entranceOrder: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dimmed: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isTruncated by remember(person.name) { mutableStateOf(false) }
    val cellAlpha by animateFloatAsState(
        targetValue = if (dimmed) UNSELECTED_PERSON_ALPHA else 1f,
        animationSpec = MorpheMotion.mediumTween(),
        label = "personCellDim",
    )

    val bgColor by animateColorAsState(
        targetValue = if (isHovered) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = MorpheTheme.alphas.hover)
        } else {
            Color.Transparent
        },
        animationSpec = MorpheMotion.fastTween(),
        label = "personCellHover",
    )

    MorpheTooltip(
        text = person.name,
        enabled = isTruncated && !selected,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = cellAlpha }
                .clip(MorpheTheme.shapes.medium)
                .background(bgColor)
                .hoverable(interactionSource)
                .handCursor()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(vertical = PersonCellVerticalPadding, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PersonAvatar(person = person, entranceOrder = entranceOrder, selected = selected)
            Text(
                text = person.name,
                style = MorpheTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { isTruncated = it.hasVisualOverflow },
            )
        }
    }
}

/**
 * @param animateEntrance Whether the picture pops in, staggered by [entranceOrder], when first shown.
 * @param selected Whether to ring the picture in the accent color.
 */
@Composable
private fun PersonAvatar(
    person: Person,
    entranceOrder: Int,
    size: Dp = AvatarSize,
    animateEntrance: Boolean = true,
    selected: Boolean = false,
    httpClient: HttpClient = koinInject(),
) {
    val megaColor = MorpheTheme.colors.warning
    val ringColor = MorpheTheme.colors.primary
    val ringAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MorpheMotion.fastTween(),
        label = "avatarSelectedRing",
    )
    // Cells are reused positionally, so a period change hands this slot a different person.
    // Start from the memory cache so an already loaded picture shows on the first frame
    // instead of fading in again.
    // Fetched at the pixels of the grid's picture on this screen, which the card's smaller one
    // shares rather than downloading the same picture twice.
    val density = LocalDensity.current
    val avatar = remember(person.avatar, density) {
        person.avatar?.let { url ->
            val pixels = ceil(with(density) { AvatarSize.toPx() }).toInt()
            GitHubAvatarSize.matchEntire(url)?.let { it.groupValues[1] + pixels } ?: url
        }
    }
    val cachedPicture = remember(avatar) { avatar?.let(AvatarLoader::cachedAvatar) }
    var picture by remember(avatar) { mutableStateOf(cachedPicture) }
    LaunchedEffect(avatar) {
        if (picture == null) {
            picture = avatar?.let { AvatarLoader.loadAvatar(it, httpClient) }
        }
    }
    val pictureAlpha = remember(avatar) { Animatable(if (cachedPicture != null) 1f else 0f) }
    LaunchedEffect(picture) {
        pictureAlpha.animateTo(if (picture != null) 1f else 0f, tween(AVATAR_ANIMATION_MILLIS))
    }
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val entrance by animateFloatAsState(
        targetValue = if (entered || !animateEntrance) 1f else 0f,
        animationSpec = tween(
            durationMillis = AVATAR_ANIMATION_MILLIS,
            delayMillis = entranceOrder * AVATAR_STAGGER_MILLIS,
            easing = EaseOutBack,
        ),
        label = "avatarEntrance",
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val scale = AVATAR_ENTRANCE_SCALE + (1f - AVATAR_ENTRANCE_SCALE) * entrance
                scaleX = scale
                scaleY = scale
                alpha = entrance.coerceIn(0f, 1f)
            }
            .drawBehind {
                if (ringAlpha > 0f) {
                    val width = SelectedRingWidth.toPx()
                    drawCircle(
                        color = ringColor,
                        radius = this.size.minDimension / 2 + SelectedRingGap.toPx() + width / 2,
                        alpha = ringAlpha,
                        style = Stroke(width),
                    )
                }
            }
            .then(
                if (person.mega) {
                    Modifier
                        .pulsingRing(megaColor)
                        .padding(AvatarRingWidth + AvatarRingGap)
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        if (pictureAlpha.value < 1f) {
            Text(
                text = person.name.take(1).uppercase(),
                style = MorpheTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MorpheTheme.colors.primary,
            )
        }
        picture?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = pictureAlpha.value },
            )
        }
    }
}

@Composable
private fun Modifier.pulsingRing(color: Color): Modifier {
    val pulse by rememberInfiniteTransition(label = "avatarRing").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = AVATAR_RING_PULSE_MILLIS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "avatarRingPulse",
    )
    return drawBehind {
        val width = AvatarRingWidth.toPx()
        val radius = (size.minDimension - width) / 2
        repeat(AVATAR_RING_WAVES) { wave ->
            val progress = (pulse + wave.toFloat() / AVATAR_RING_WAVES) % 1f
            drawCircle(
                color = color,
                radius = radius + AvatarRingPulseSpread.toPx() * progress,
                alpha = AVATAR_RING_PULSE_ALPHA * (1f - progress),
                style = Stroke(width),
            )
        }
        drawCircle(color = color, radius = radius, style = Stroke(width))
    }
}

@Composable
private fun PriorDevelopment(
    showCurrent: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showCurrent) {
            SettingsGroup {
                projectItem(project = currentProject, entranceOrder = 0, onOpen = onOpen)
            }
        }
        SettingsSection(
            title = stringResource(Res.string.credits_prior_development),
        ) {
            SettingsGroup {
                priorProjects.forEachIndexed { index, project ->
                    projectItem(project = project, entranceOrder = index, onOpen = onOpen)
                }
            }
        }
    }
}

private fun SettingsGroupBuilder.projectItem(
    project: Project,
    entranceOrder: Int,
    onOpen: (String) -> Unit,
) {
    actionItem(
        key = project.name,
        leading = {
            PersonAvatar(
                person = project.person,
                entranceOrder = entranceOrder,
                size = ProjectAvatarSize,
            )
        },
        title = project.name,
        description = "${AppConstants.GITHUB_HOST}/${project.organization}",
        onClick = { onOpen(project.url) },
        trailing = { ExternalLinkIcon() },
    )
}

@Composable
private fun ExternalLinkIcon() {
    Icon(
        imageVector = MorpheIcons.OpenInNew,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}

/** The window itself, for a popup that covers all of it. */
private object WindowOrigin : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

/** Where a [ContributionCard] was placed, for its arrow to point at the picture of the person. */
private class CardPlacement {
    /** Whether the card is under the person, pointing up. */
    var below by mutableStateOf(true)

    /** Where the arrow points, in pixels from the left of the card. */
    var arrowX by mutableStateOf(Float.NaN)

    /** Where the card is in the popup. */
    var bounds: Rect = Rect.Zero

    /** Whether the side of the person the card stands on has been picked, once, as it opened. */
    var placed = false

    /** How tall the card can be, worked out once as it opened, so it keeps its size as the list scrolls. */
    var maxHeight = 0

    /** How far the list is to scroll to bring the whole card into view, once it has been placed. */
    var scrollBy by mutableStateOf<Float?>(null)
}

/** How far a list can scroll back to its start and on to its end, in pixels. */
private class ScrollRoom(val before: Float, val after: Float)

/**
 * How far the list can scroll either way, guessed for the rows not laid out from the size of the
 * ones that are.
 */
private fun LazyListState.scrollRoom(): ScrollRoom {
    val info = layoutInfo
    val items = info.visibleItemsInfo
    if (items.isEmpty()) return ScrollRoom(0f, 0f)
    val rowSize = items.sumOf { it.size }.toFloat() / items.size + info.mainAxisItemSpacing
    val first = items.first()
    val last = items.last()
    val before = if (canScrollBackward) (-first.offset).coerceAtLeast(0) + first.index * rowSize else 0f
    val after = if (canScrollForward) {
        (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).coerceAtLeast(0) +
            (info.totalItemsCount - 1 - last.index) * rowSize
    } else {
        0f
    }
    return ScrollRoom(before, after)
}

/**
 * Whether the card stands under the person rather than over them: under them if it fits there, over
 * them if it fits there instead. A card fitting neither side goes where scrolling the list can bring
 * all of it into view, the side with more room if both can, and under the person if neither can, where
 * its top stays in view. A list near its start cannot scroll far enough to show a tall card over someone.
 */
private fun cardGoesBelow(spaceBelow: Float, spaceAbove: Float, height: Float, roomBelow: Float, roomAbove: Float): Boolean {
    if (spaceBelow >= height) return true
    if (spaceAbove >= height) return false
    val fitsBelow = spaceBelow + roomBelow >= height
    val fitsAbove = spaceAbove + roomAbove >= height
    return if (fitsBelow && fitsAbove) spaceBelow >= spaceAbove else fitsBelow || !fitsAbove
}

/**
 * How far to scroll the list to bring a card at [top] all into the room from [keptTop] to [keptBottom],
 * or for one taller than that, until its top is at [keptTop]. Zero for a card in view.
 */
private fun cardScroll(below: Boolean, top: Float, height: Float, keptTop: Float, keptBottom: Float): Float =
    if (below) {
        minOf(top + height - keptBottom, top - keptTop).coerceAtLeast(0f)
    } else {
        -(keptTop - top).coerceAtLeast(0f)
    }

/** A rounded card with an arrow on its top or bottom edge, [arrowX] pixels from its left. */
private data class ArrowCardShape(
    private val cornerRadius: Dp,
    private val below: Boolean,
    private val arrowX: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        with(density) {
            val radius = cornerRadius.toPx()
            val half = CardArrowWidth.toPx() / 2
            val depth = CardArrowDepth.toPx()
            val card = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
            }
            if (arrowX.isNaN() || size.width < 2 * (radius + half)) return Outline.Generic(card)

            val x = arrowX.coerceIn(radius + half, size.width - radius - half)
            // The base overlaps the card a little, so no seam shows where the two meet.
            val (edge, overlap, tip) = if (below) {
                Triple(0f, 1f, -depth)
            } else {
                Triple(size.height, size.height - 1f, size.height + depth)
            }
            val arrow = Path().apply {
                moveTo(x - half, edge)
                lineTo(x, tip)
                lineTo(x + half, edge)
                lineTo(x + half, overlap)
                lineTo(x - half, overlap)
                close()
            }
            return Outline.Generic(Path.combine(PathOperation.Union, card, arrow))
        }
    }
}

/**
 * Floating card of what [person] committed in the period shown: how many commits, the months of their
 * first and latest commit, a summary of the work and a link to their profile.
 *
 * It sits under the cell of the person at [anchor], in window coordinates, or over their picture, see
 * [cardGoesBelow], kept [CardWindowMargin] from the window edges and under the top of the list at
 * [listBounds]. The list scrolls to bring all of it into view, and the summary scrolls in a card taller
 * than the list can make room for. It is shown in a popup over the whole window, so a press beside the
 * card goes to [onPressOutside], with where it was in the window, and never reaches what is under it,
 * while the mouse wheel still scrolls [listState], and the card moves with the person. Escape calls
 * [onDismiss].
 *
 * @param anchor Where the cell of the person is, or null while it is scrolled away.
 */
@Composable
private fun ContributionCard(
    person: Person,
    contribution: Contribution,
    anchor: () -> Rect?,
    listState: LazyListState,
    listBounds: () -> Rect?,
    onPressOutside: (Offset) -> Unit,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCommits: () -> Unit,
) {
    val placement = remember { CardPlacement() }
    LaunchedEffect(placement) {
        val distance = snapshotFlow { placement.scrollBy }.filterNotNull().first()
        listState.animateScrollBy(distance)
    }
    val currentOnPressOutside by rememberUpdatedState(onPressOutside)
    val opening = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        opening.animateTo(1f, tween(durationMillis = CARD_OPEN_MILLIS, easing = CardOpenEasing))
    }

    Popup(
        popupPositionProvider = WindowOrigin,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
        onPreviewKeyEvent = { event ->
            if (event.key == Key.Escape) {
                if (event.type == KeyEventType.KeyDown) onDismiss()
                true
            } else {
                false
            }
        },
    ) {
        var origin by remember { mutableStateOf(Offset.Zero) }
        val currentOnDismiss by rememberUpdatedState(onDismiss)
        // Closed once the list scrolls it out of view, or the person it points at with it.
        LaunchedEffect(Unit) {
            snapshotFlow { listState.layoutInfo }.collect {
                val list = listBounds() ?: return@collect
                val cell = anchor()
                val card = placement.bounds
                if (cell == null || (card != Rect.Zero && !card.translate(origin).overlaps(list))) currentOnDismiss()
            }
        }
        val cornerRadius = MorpheTheme.shapes.largeDp
        val shape = ArrowCardShape(
            cornerRadius = cornerRadius,
            below = placement.below,
            arrowX = placement.arrowX,
        )
        val outline = outlineStroke(MaterialTheme.colorScheme.outlineVariant)

        Layout(
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { origin = it.positionInWindow() }
                // The list under the popup scrolls as it would without the card
                .scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    reverseDirection = ScrollableDefaults.reverseDirection(
                        LocalLayoutDirection.current,
                        Orientation.Vertical,
                        reverseScrolling = false,
                    ),
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (placement.bounds.contains(down.position)) return@awaitEachGesture

                        down.consume()
                        currentOnPressOutside(down.position + origin)
                        // Take the rest of the click too, so nothing under the popup acts on it.
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
            content = {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            val progress = opening.value
                            alpha = progress.coerceIn(0f, 1f)
                            scaleX = CARD_OPEN_SCALE + (1f - CARD_OPEN_SCALE) * progress
                            scaleY = scaleX
                            transformOrigin = TransformOrigin(
                                pivotFractionX = if (placement.arrowX.isNaN() || size.width == 0f) {
                                    0.5f
                                } else {
                                    placement.arrowX / size.width
                                },
                                pivotFractionY = if (placement.below) 0f else 1f,
                            )
                        }
                        .shadow(CardElevation, RoundedCornerShape(cornerRadius), clip = false)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                        .then(if (outline != null) Modifier.border(outline, shape) else Modifier),
                ) {
                    ContributionHeader(
                        person = person,
                        contribution = contribution,
                        onOpenCommits = onOpenCommits,
                        modifier = Modifier.padding(start = CardPadding, end = CardPadding, top = CardPadding),
                    )
                    if (contribution.summary.isNotEmpty()) {
                        ContributionSummary(
                            lines = contribution.summary,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(start = CardPadding, end = CardPadding, top = 14.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    ProfileRow(
                        cornerRadius = cornerRadius,
                        onClick = onOpenProfile,
                    )
                }
            },
        ) { measurables, constraints ->
            val margin = CardWindowMargin.roundToPx()
            val gap = CardGap.roundToPx()
            val arrowDepth = CardArrowDepth.roundToPx()
            val arrowInset = CardArrowInset.roundToPx()
            val windowWidth = constraints.maxWidth
            val windowHeight = constraints.maxHeight

            // Placed again as the list scrolls, to move with the person
            listState.firstVisibleItemIndex
            listState.firstVisibleItemScrollOffset
            val shownAt = anchor()
            if (shownAt == null) {
                placement.bounds = Rect.Zero
                return@Layout layout(windowWidth, windowHeight) {}
            }
            val cell = shownAt.translate(-origin)
            val pictureTop = cell.top + PersonCellVerticalPadding.toPx()
            val keptTop = max(margin.toFloat(), (listBounds()?.top ?: 0f) - origin.y)
            val keptBottom = (windowHeight - margin).toFloat()
            val spaceBelow = keptBottom - cell.bottom - gap
            val spaceAbove = pictureTop - gap - keptTop

            val width = minOf(CardMaxWidth.roundToPx(), windowWidth - 2 * margin).coerceAtLeast(0)
            val measurable = measurables.single()
            if (!placement.placed) {
                val room = listState.scrollRoom()
                val below = cardGoesBelow(
                    spaceBelow = spaceBelow,
                    spaceAbove = spaceAbove,
                    height = (measurable.maxIntrinsicHeight(width) + arrowDepth).toFloat(),
                    roomBelow = room.after,
                    roomAbove = room.before,
                )
                // No taller than scrolling the list can make room for, where the summary scrolls instead.
                val reach = if (below) {
                    spaceBelow + min(room.after, cell.bottom + gap - keptTop)
                } else {
                    spaceAbove + min(room.before, keptBottom - pictureTop + gap)
                }
                placement.below = below
                placement.maxHeight = (min(reach, keptBottom - keptTop) - arrowDepth).toInt().coerceAtLeast(0)
            }
            val below = placement.below
            val card = measurable.measure(
                Constraints(minWidth = width, maxWidth = width, maxHeight = placement.maxHeight),
            )

            val center = cell.center.x
            val left = (center - card.width / 2f).toInt()
                .coerceIn(margin, max(margin, windowWidth - margin - card.width))
            val top = (if (below) cell.bottom + gap + arrowDepth else pictureTop - gap - arrowDepth - card.height)
                .toInt()
            if (!placement.placed) {
                placement.placed = true
                placement.scrollBy = cardScroll(
                    below = below,
                    top = (top - if (below) arrowDepth else 0).toFloat(),
                    height = (card.height + arrowDepth).toFloat(),
                    keptTop = keptTop,
                    keptBottom = keptBottom,
                )
            }
            val arrowX = (center - left).coerceIn(arrowInset.toFloat(), max(arrowInset, card.width - arrowInset).toFloat())

            if (placement.below != below) placement.below = below
            if (placement.arrowX != arrowX) placement.arrowX = arrowX
            placement.bounds = Rect(
                left = left.toFloat(),
                top = (top - arrowDepth).toFloat(),
                right = (left + card.width).toFloat(),
                bottom = (top + card.height + arrowDepth).toFloat(),
            )
            layout(windowWidth, windowHeight) {
                card.place(left, top)
            }
        }
    }
}

@Composable
private fun ContributionHeader(
    person: Person,
    contribution: Contribution,
    onOpenCommits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val months = monthRange(contribution.first, contribution.latest, locale)
        ?.let { (first, latest) ->
            if (latest == null) first else stringResource(Res.string.contributor_months, first, latest)
        }
    val commits = pluralStringResource(
        Res.plurals.contributor_commits,
        contribution.commits,
        FormatUtils.formatCount(contribution.commits.toLong(), locale),
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PersonAvatar(
            person = person,
            entranceOrder = 0,
            size = CardAvatarSize,
            animateEntrance = false,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .align(Alignment.CenterVertically),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = person.name,
                style = MorpheTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (months != null) {
                Text(
                    text = months,
                    style = MorpheTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        CommitsBadge(text = commits, onClick = onOpenCommits)
    }
}

/** Pill of how many commits someone made, which opens a search of those commits. */
@Composable
private fun CommitsBadge(
    text: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val accent = MorpheTheme.colors.primary
    val bgColor by animateColorAsState(
        targetValue = accent.copy(
            alpha = when {
                isPressed -> COMMITS_BADGE_PRESSED_ALPHA
                isHovered -> COMMITS_BADGE_HOVER_ALPHA
                else -> COMMITS_BADGE_ALPHA
            },
        ),
        animationSpec = MorpheMotion.fastTween(),
        label = "commitsBadgeHover",
    )

    Text(
        text = text,
        style = MorpheTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = accent,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
private fun ContributionSummary(
    lines: List<String>,
    modifier: Modifier = Modifier,
) {
    val dotColor = MorpheTheme.colors.primary
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(SummaryDotSize)
                        .background(dotColor, CircleShape),
                )
                Text(
                    text = line,
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ProfileRow(
    cornerRadius: Dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val bgColor by animateColorAsState(
        targetValue = if (isHovered) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = MorpheTheme.alphas.hover)
        } else {
            Color.Transparent
        },
        animationSpec = MorpheMotion.fastTween(),
        label = "contributionProfileHover",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius))
            .background(bgColor)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = CardPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MorpheIcons.GitHub,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(MorpheTheme.dimens.iconStandard),
        )
        Text(
            text = stringResource(Res.string.contributor_profile),
            style = MorpheTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = MorpheIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
                .size(18.dp)
                .autoMirrored(),
        )
    }
}

/**
 * @return The month of [first] and, if [latest] is in a later month, the month of [latest], both
 *         written the way [locale] writes a month and year. Null if either is unknown.
 */
private fun monthRange(first: Instant?, latest: Instant?, locale: Locale): Pair<String, String?>? {
    if (first == null || latest == null) return null
    val formatter = DateTimeFormatter.ofLocalizedPattern("yMMM").withLocale(locale)
    val zone = ZoneId.systemDefault()
    val firstMonth = first.atZone(zone).truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1)
    val latestMonth = latest.atZone(zone).truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1)
    val firstText = formatter.format(firstMonth)
    return firstText to formatter.format(latestMonth).takeIf { latestMonth != firstMonth }
}
