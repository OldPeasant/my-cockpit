package ch.sonensei.cockpit.calendar.agenda

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.calendar.edit.CalendarWithEditor
import ch.sonensei.cockpit.calendar.edit.NEW_EVENT_HOURS
import ch.sonensei.cockpit.gtd.task.LocalTaskOpener
import ch.sonensei.cockpit.ui.PlaceholderScreen
import dagger.hilt.internal.GeneratedComponentManagerHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * The Calendar screen. Its view model comes from Hilt, so outside a Hilt activity (the shell's navigation tests,
 * previews) it shows the placeholder instead of failing.
 */
@Composable
fun CalendarScreen(modifier: Modifier = Modifier) {
    if (LocalActivity.current is GeneratedComponentManagerHolder) {
        CalendarWithEditor(modifier)
    } else {
        PlaceholderScreen(R.string.nav_calendar, Icons.Outlined.CalendarMonth, modifier)
    }
}

@Composable
fun CalendarRoute(
    modifier: Modifier = Modifier,
    onOpen: (Occurrence) -> Unit = {},
    /** A long press asks for a new event on a day: from a time, all day, or (both absent) at the default start. */
    onCreate: (date: LocalDate, start: LocalTime?, allDay: Boolean) -> Unit = { _, _, _ -> },
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val taskOpener = LocalTaskOpener.current
    // Reloaded each time the screen is shown or the app comes back to it (also on a later day, so "today" moves on),
    // so events changed on the web or another device appear. The first resume is the first load.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    CalendarContent(
        state = state,
        callbacks =
            CalendarCallbacks(
                select = viewModel::select,
                move = viewModel::move,
                today = viewModel::goToToday,
                openDay = viewModel::openDay,
                loadMore = viewModel::loadMore,
                setVisible = viewModel::setVisible,
                retry = viewModel::refresh,
                retryTasks = viewModel::retryTasks,
                open = onOpen,
                create = onCreate,
                setOverlay = viewModel::setOverlay,
                openTask = { task -> taskOpener?.open(task.id, task.snapshot) },
            ),
        modifier = modifier,
    )
}

/** What the views can ask for, so they can be tested without a view model. */
data class CalendarCallbacks(
    val select: (CalendarView) -> Unit = {},
    /** `-1` previous, `+1` next day, week or month. */
    val move: (Int) -> Unit = {},
    val today: () -> Unit = {},
    val openDay: (LocalDate) -> Unit = {},
    val loadMore: () -> Unit = {},
    val setVisible: (UUID, Boolean) -> Unit = { _, _ -> },
    val retry: () -> Unit = {},
    /** Loads the overlay's tasks again after they could not be loaded. */
    val retryTasks: () -> Unit = {},
    /** An occurrence was tapped: the event editor opens it. */
    val open: (Occurrence) -> Unit = {},
    /** The task overlay was switched on or off. */
    val setOverlay: (Boolean) -> Unit = {},
    /** A task of the overlay was tapped: its detail screen opens. */
    val openTask: (OverlayTask) -> Unit = {},
    /**
     * A long press (or the "New event" accessibility action) asks for a new event on a day: from `start` when given,
     * all day when `allDay`, else at the add button's default start.
     */
    val create: (date: LocalDate, start: LocalTime?, allDay: Boolean) -> Unit = { _, _, _ -> },
)

internal object CalendarTags {
    const val AGENDA = "calendar-agenda"
    const val TIME_GRID = "calendar-time-grid"
    const val GRID_SCROLL = "calendar-grid-scroll"
    const val EMPTY = "calendar-empty"
    const val MORE = "calendar-more"
    const val MESSAGE = "calendar-message"
    const val RETRY = "calendar-retry"
    const val TODAY = "calendar-today"
    const val PREVIOUS = "calendar-previous"
    const val NEXT = "calendar-next"
    const val RANGE = "calendar-range"
    const val CALENDARS = "calendar-calendars"
    const val NOW = "calendar-now"
    const val OVERLAY = "calendar-overlay"
    const val MENU = "calendar-menu"
    const val MONTH = "calendar-month"
    const val TASKS_FAILED = "calendar-tasks-failed"
    const val TASKS_RETRY = "calendar-tasks-retry"
    const val PAGER = "calendar-pager"

    /** A page of the day, week or month pager, by the first day it shows. */
    fun page(first: LocalDate) = "calendar-page:$first"

    fun task(
        key: String,
        date: LocalDate,
    ) = "calendar-task:$key@$date"

    fun monthDay(date: LocalDate) = "calendar-month-day:$date"

    fun monthMore(date: LocalDate) = "calendar-month-more:$date"

    fun view(view: CalendarView) = "calendar-view:$view"

    fun day(date: LocalDate) = "calendar-day:$date"

    fun allDay(date: LocalDate) = "calendar-all-day:$date"

    /** The ghost block a recognised long press shows on [date]. */
    fun ghost(date: LocalDate) = "calendar-ghost:$date"

    fun hiddenAbove(date: LocalDate) = "calendar-hidden-above:$date"

    fun hiddenBelow(date: LocalDate) = "calendar-hidden-below:$date"

    fun calendar(id: UUID) = "calendar-calendar:$id"

    fun entry(
        key: String,
        date: LocalDate,
    ) = "calendar-entry:$key@$date"
}

@Composable
fun CalendarContent(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
    modifier: Modifier = Modifier,
) {
    // Cached events are read-only: the editor needs the server to load and save them.
    val shownCallbacks = if (state.cachedAt != null) callbacks.copy(open = {}) else callbacks
    var showCalendars by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Toolbar(state, shownCallbacks, showCalendars) { showCalendars = it }
        if (showCalendars) {
            CalendarFilter(
                state.calendars,
                state.pendingVisibility.keys,
                readOnly = state.cachedAt != null,
                setVisible = shownCallbacks.setVisible,
            )
        }
        state.message?.let { Message(it, state.cachedAt, state.zone, state.loading, shownCallbacks.retry) }
        if (state.overlay && state.tasksFailed && state.message == null) TasksFailedLine(shownCallbacks.retryTasks)
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth()) else Spacer(Modifier.height(4.dp))
        when (state.view) {
            CalendarView.AGENDA -> Agenda(state, shownCallbacks)
            CalendarView.DAY, CalendarView.WEEK, CalendarView.MONTH -> {
                RangeHeader(state, shownCallbacks)
                // A pager per view: its pages are counted from the period it was opened on.
                key(state.view) { PeriodPager(state, shownCallbacks) }
            }
        }
    }
}

@Composable
private fun Toolbar(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
    showCalendars: Boolean,
    onShowCalendars: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val views = CalendarView.entries
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            views.forEachIndexed { index, view ->
                SegmentedButton(
                    selected = state.view == view,
                    onClick = { callbacks.select(view) },
                    shape = SegmentedButtonDefaults.itemShape(index, views.size),
                    icon = {},
                    label = { Text(stringResource(view.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.testTag(CalendarTags.view(view)),
                )
            }
        }
        IconButton(onClick = callbacks.today, modifier = Modifier.testTag(CalendarTags.TODAY)) {
            Icon(Icons.Outlined.Today, contentDescription = stringResource(R.string.calendar_today))
        }
        ToolbarMenu(state.overlay, callbacks.setOverlay, showCalendars, onShowCalendars)
    }
}

/**
 * The toolbar's toggles (task overlay, calendar filter) in an overflow menu, so that the four view segments keep their
 * width on a phone. Each item is a checkbox: its state is shown and announced.
 */
@Composable
private fun ToolbarMenu(
    overlay: Boolean,
    onOverlay: (Boolean) -> Unit,
    showCalendars: Boolean,
    onShowCalendars: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(CalendarTags.MENU)) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.calendar_more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuToggle(R.string.calendar_task_overlay, Icons.Outlined.TaskAlt, overlay, CalendarTags.OVERLAY) {
                open = false
                onOverlay(it)
            }
            MenuToggle(R.string.calendar_calendars, Icons.Outlined.Tune, showCalendars, CalendarTags.CALENDARS) {
                open = false
                onShowCalendars(it)
            }
        }
    }
}

@Composable
private fun MenuToggle(
    label: Int,
    icon: ImageVector,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = { onChange(!checked) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
        modifier =
            Modifier.testTag(tag).semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
            },
    )
}

private val CalendarView.label: Int
    get() =
        when (this) {
            CalendarView.AGENDA -> R.string.calendar_view_agenda
            CalendarView.DAY -> R.string.calendar_view_day
            CalendarView.WEEK -> R.string.calendar_view_week
            CalendarView.MONTH -> R.string.calendar_view_month
        }

/** One chip per calendar, in its color: selected ones are shown in the views. */
@Composable
private fun CalendarFilter(
    calendars: List<CalendarInfo>,
    /** Calendars whose visibility change is still being written: their chip waits for the answer. */
    pending: Set<UUID>,
    /** Cached calendars are shown: none can be changed. */
    readOnly: Boolean,
    setVisible: (UUID, Boolean) -> Unit,
) {
    if (calendars.isEmpty()) {
        Text(
            stringResource(R.string.calendar_no_calendars),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(calendars, key = { it.id }) { calendar ->
            FilterChip(
                selected = calendar.visible,
                onClick = { setVisible(calendar.id, !calendar.visible) },
                enabled = !readOnly && calendar.id !in pending,
                label = { Text(calendar.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { ColorDot(calendarColor(calendar)) },
                modifier = Modifier.testTag(CalendarTags.calendar(calendar.id)),
            )
        }
    }
}

@Composable
internal fun ColorDot(
    color: Color,
    size: Dp = 10.dp,
) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
internal fun calendarColor(calendar: CalendarInfo?): Color = calendar?.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

@Composable
private fun Message(
    message: CalendarMessage,
    /** When the shown cached occurrences were loaded; `null` when they were not loaded from the cache. */
    cachedAt: Instant?,
    zone: ZoneId,
    loading: Boolean,
    onRetry: () -> Unit,
) {
    val (text, color) =
        when (message) {
            CalendarMessage.OFFLINE -> R.string.calendar_offline to MaterialTheme.colorScheme.secondaryContainer
            CalendarMessage.FAILED -> R.string.calendar_failed to MaterialTheme.colorScheme.errorContainer
            CalendarMessage.VISIBILITY_FAILED -> R.string.calendar_visibility_failed to MaterialTheme.colorScheme.errorContainer
        }
    val locale = currentLocale()
    val label =
        if (message == CalendarMessage.OFFLINE && cachedAt != null) {
            val loadedAt =
                DateTimeFormatter
                    .ofLocalizedDateTime(
                        FormatStyle.MEDIUM,
                        FormatStyle.SHORT,
                    ).withLocale(locale)
                    .format(cachedAt.atZone(zone))
            stringResource(R.string.calendar_offline_cached, loadedAt)
        } else {
            stringResource(text)
        }
    Surface(color = color, modifier = Modifier.fillMaxWidth().testTag(CalendarTags.MESSAGE)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
            )
            TextButton(onClick = onRetry, enabled = !loading, modifier = Modifier.testTag(CalendarTags.RETRY)) {
                Text(stringResource(R.string.calendar_retry))
            }
        }
    }
}

// ---- Agenda ----

/** Item keys of the agenda list: a day header, an entry, the footer. */
private sealed interface AgendaItem {
    val key: String

    data class Header(
        val date: LocalDate,
    ) : AgendaItem {
        override val key get() = "day:$date"
    }

    data class Entry(
        val entry: DayEntry,
    ) : AgendaItem {
        override val key get() = "entry:${entry.occurrence.key}@${entry.date}"
    }

    data class Task(
        val mark: TaskMark,
    ) : AgendaItem {
        override val key get() = "${mark.key}@${mark.date}"
    }
}

/** The agenda's items: a header for each day with events or overlay tasks, then its events, then its tasks. */
private fun agendaItems(
    days: List<AgendaDay>,
    marks: Map<LocalDate, List<TaskMark>>,
): List<AgendaItem> {
    val entries = days.associate { it.date to it.entries }
    return (entries.keys + marks.keys).sorted().flatMap { date ->
        listOf(AgendaItem.Header(date)) +
            entries[date].orEmpty().map { AgendaItem.Entry(it) } +
            marks[date].orEmpty().map { AgendaItem.Task(it) }
    }
}

/** How many items before the end of the agenda the next days start loading. */
private const val LOAD_AHEAD_ITEMS = 5

@Composable
private fun Agenda(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
) {
    val days = remember(state.occurrences, state.from, state.to, state.zone) { state.agendaDays }
    val marks = remember(state.overlay, state.tasks, state.from, state.to, state.today) { state.taskMarks }
    val items = remember(days, marks) { agendaItems(days, marks) }
    val listState = rememberLazyListState()
    val loadMore by rememberUpdatedState(callbacks.loadMore)
    val busy by rememberUpdatedState(state.loading || state.loadingMore || !state.loaded)
    val rangeStart by rememberUpdatedState(state.from)
    // Infinite scroll: near the end of a list that can scroll, the next range loads by itself, once for each length of
    // the list. So it loads again when the days loaded last are reached, even if they added only a few entries, but a
    // range without events (same length) does not load range after range by itself: the footer still offers more. A
    // list that does not fill the screen (few events) loads more only on request, so an empty calendar does not load
    // day after day. While a load runs nothing is asked for, so a request is not lost to a view model that ignores it.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val scrollable = listState.canScrollForward || listState.canScrollBackward
            val nearEnd = scrollable && info.totalItemsCount > 0 && last >= info.totalItemsCount - LOAD_AHEAD_ITEMS
            if (nearEnd && !busy) rangeStart to info.totalItemsCount else null
        }.filterNotNull()
            .distinctUntilChanged()
            .collect { loadMore() }
    }
    // Before the first days arrive only the footer is shown, and the list would keep it in place when the days are
    // inserted above it, opening the agenda scrolled past today. So the agenda starts at its first day, once for each
    // first day: an agenda shown again with its days (rotation, back to the tab) keeps the position it had. Without
    // days nothing is positioned, so days that arrive later (also after a restart that restored this value but not the
    // days) open the agenda at its first day again.
    val hasItems = items.isNotEmpty()
    var positionedFrom by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.from, hasItems) {
        val from = state.from.toString()
        if (!hasItems) {
            positionedFrom = null
        } else if (positionedFrom != from) {
            listState.scrollToItem(0)
            positionedFrom = from
        }
    }
    // Today also goes back to the first day when the range stays the same (the agenda was scrolled only within its
    // first days). Each press is handled once: the agenda shown again (back from the editor, rotation) or first shown
    // after a press in another view does not move.
    var handledToday by rememberSaveable { mutableIntStateOf(state.todayRequests) }
    LaunchedEffect(state.todayRequests, hasItems) {
        if (hasItems && handledToday != state.todayRequests) {
            listState.scrollToItem(0)
            handledToday = state.todayRequests
        }
    }
    val locale = currentLocale()
    LazyColumn(Modifier.fillMaxSize().testTag(CalendarTags.AGENDA), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        items(items, key = { it.key }) { item ->
            when (item) {
                is AgendaItem.Header -> DayHeader(item.date, state.today, locale, onClick = { callbacks.openDay(item.date) })
                is AgendaItem.Entry -> AgendaRow(item.entry, state.calendar(item.entry.occurrence.calendarId), state.zone, callbacks.open)
                is AgendaItem.Task -> AgendaTaskRow(item.mark, locale, callbacks.openTask)
            }
        }
        item(key = "footer") {
            AgendaFooter(state, empty = items.isEmpty(), locale = locale, onMore = callbacks.loadMore)
        }
    }
}

@Composable
private fun DayHeader(
    date: LocalDate,
    today: LocalDate,
    locale: Locale,
    onClick: () -> Unit,
) {
    val isToday = date == today
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .testTag(CalendarTags.day(date)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val numberColor = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = numberColor)
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                if (isToday) stringResource(R.string.calendar_today) else date.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                style = MaterialTheme.typography.titleSmall,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                date.format(DateTimeFormatter.ofPattern(monthYearPattern(date, today), locale)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun monthYearPattern(
    date: LocalDate,
    today: LocalDate,
) = if (date.year == today.year) "MMMM" else "MMMM yyyy"

@Composable
private fun AgendaRow(
    entry: DayEntry,
    calendar: CalendarInfo?,
    zone: ZoneId,
    onOpen: (Occurrence) -> Unit,
) {
    val occurrence = entry.occurrence
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(occurrence) }
            .padding(start = 64.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
            .testTag(CalendarTags.entry(occurrence.key, entry.date)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(calendarColor(calendar)),
        )
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(occurrence.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(timeLabel(entry, zone), occurrence.location).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "All day", "09:00 – 10:30", or "09:00 – continues" for the parts of an event spanning days. */
@Composable
private fun timeLabel(
    entry: DayEntry,
    zone: ZoneId,
): String {
    val occurrence = entry.occurrence
    if (entry.allDay || occurrence.start == null) return stringResource(R.string.calendar_all_day)
    val continues = stringResource(R.string.calendar_continues)
    val locale = currentLocale()
    val start = if (entry.continuesBefore) "…" else formatTime(occurrence.start, zone, locale)
    val end = if (entry.continuesAfter) continues else occurrence.end?.let { formatTime(it, zone, locale) }
    return if (end == null) start else "$start – $end"
}

private fun formatTime(
    instant: Instant,
    zone: ZoneId,
    locale: Locale,
): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(instant.atZone(zone))

/** The locale of the configuration, so the dates follow a change of the system language. */
@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun AgendaFooter(
    state: CalendarUiState,
    empty: Boolean,
    locale: Locale,
    onMore: () -> Unit,
) {
    val until = state.to.minusDays(1).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.shown && !state.loading) {
            Text(
                stringResource(if (empty) R.string.calendar_agenda_empty else R.string.calendar_loaded_until, until),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (empty) Modifier.testTag(CalendarTags.EMPTY) else Modifier,
            )
        }
        if (state.loadingMore) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        } else if (state.loaded) {
            TextButton(onClick = onMore, enabled = !state.loading, modifier = Modifier.testTag(CalendarTags.MORE)) {
                Text(stringResource(R.string.calendar_load_more))
            }
        }
    }
}

// ---- Day and week ----

/** The pager's page of the period it is opened on: far enough from 0 that no one swipes back to the start. */
internal const val PAGER_START = Int.MAX_VALUE / 2

/** How many days, weeks or months the period around [anchor] is after the one around [base] in [view]. */
internal fun periodsBetween(
    view: CalendarView,
    base: LocalDate,
    anchor: LocalDate,
    firstDayOfWeek: DayOfWeek,
): Long =
    when (view) {
        CalendarView.WEEK -> {
            val adjuster = TemporalAdjusters.previousOrSame(firstDayOfWeek)
            ChronoUnit.WEEKS.between(base.with(adjuster), anchor.with(adjuster))
        }
        CalendarView.MONTH -> ChronoUnit.MONTHS.between(YearMonth.from(base), YearMonth.from(anchor))
        else -> ChronoUnit.DAYS.between(base, anchor)
    }

/**
 * The day, week or month grid in a horizontal pager: a swipe pages to the previous or next period, the content
 * following the finger, and once it settles the view model moves there. The arrows, Today and opening a day move the
 * view model, and the pager follows.
 */
@Composable
private fun PeriodPager(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
) {
    val view = state.view
    // Saveable together with the pager's page, so a pager shown again (after an entry was closed) has the same pages:
    // the grid of the shown page then gets back its saved scroll position. A restored page that differs from the shown
    // one (e.g. a new view model after a restart) is not a swipe (no drag), so the pager just follows the view model.
    val base = rememberSaveable { state.anchor }
    val firstDayOfWeek = state.firstDayOfWeek
    val shownPage = (PAGER_START + periodsBetween(view, base, state.anchor, firstDayOfWeek)).coerceIn(0L, Int.MAX_VALUE - 1L).toInt()
    val pagerState = rememberPagerState(initialPage = shownPage) { Int.MAX_VALUE }
    val latestShownPage by rememberUpdatedState(shownPage)
    val move by rememberUpdatedState(callbacks.move)
    // The page under the finger when the user started dragging during the current scroll, null without a drag: only a
    // drag that ends on another page is a swipe. An arrow slide cut short by the next tap, or a drag that catches a
    // slide and snaps back, ends on a page that must not move the view model.
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start && dragFrom == null) dragFrom = pagerState.currentPage
        }
    }
    // Decided whenever the pager comes to rest or the view model moves while it rests. A swipe moves the view model to
    // the page it ended on. Otherwise the pager follows the view model (arrows, Today, a day header), sliding when it
    // is the neighbour; this also brings back a pager whose follow slide a snapped-back drag interrupted. The follow
    // scroll runs in its own job, so a drag that preempts it does not end this collector.
    LaunchedEffect(pagerState) {
        var wasScrolling = false
        snapshotFlow { pagerState.isScrollInProgress to latestShownPage }.collect { (scrolling, target) ->
            val scrollEnded = wasScrolling && !scrolling
            wasScrolling = scrolling
            if (scrolling) return@collect
            val page = pagerState.currentPage
            val from = dragFrom
            dragFrom = null
            if (scrollEnded && from != null && page != from && page != target) {
                move(page - target)
            } else if (page != target) {
                launch {
                    if (abs(page - target) == 1) pagerState.animateScrollToPage(target) else pagerState.scrollToPage(target)
                }
            }
        }
    }
    val locale = currentLocale()
    HorizontalPager(
        state = pagerState,
        key = { it },
        modifier = Modifier.fillMaxSize().testTag(CalendarTags.PAGER),
    ) { page ->
        val pageState = if (page == shownPage) state else state.pageState(shiftPeriod(view, base, (page - PAGER_START).toLong()))
        Box(Modifier.fillMaxSize().testTag(CalendarTags.page(pageState.days.first()))) {
            if (view == CalendarView.MONTH) MonthGrid(pageState, callbacks, locale) else TimeGrid(pageState, callbacks)
        }
    }
}

@Composable
private fun RangeHeader(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
) {
    val locale = currentLocale()
    val title =
        when (state.view) {
            CalendarView.WEEK -> {
                val days = state.days
                val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
                stringResource(R.string.calendar_week_range, days.first().format(format), days.last().format(format))
            }
            CalendarView.MONTH -> state.anchor.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
            else -> state.anchor.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
        }
    val (previous, next) =
        when (state.view) {
            CalendarView.WEEK -> R.string.calendar_previous_week to R.string.calendar_next_week
            CalendarView.MONTH -> R.string.calendar_previous_month to R.string.calendar_next_month
            else -> R.string.calendar_previous_day to R.string.calendar_next_day
        }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { callbacks.move(-1) }, modifier = Modifier.testTag(CalendarTags.PREVIOUS)) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(previous),
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).testTag(CalendarTags.RANGE),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { callbacks.move(1) }, modifier = Modifier.testTag(CalendarTags.NEXT)) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = stringResource(next),
            )
        }
    }
}

private val HOUR_HEIGHT = 48.dp
private val GUTTER = 48.dp

/** The hour the grid is scrolled to when the shown days have no timed entry and today is not among them. */
private const val FIRST_VISIBLE_HOUR = 7

/** The days a day or week grid shows; the grid is positioned again when it changes. */
private data class GridPeriod(
    val view: CalendarView,
    val first: LocalDate,
    val last: LocalDate,
) {
    /** A saveable form: the view name and the ISO dates. */
    val key: String get() = "${view.name}|$first|$last"
}

/**
 * The hour at the grid's top when a period opens: the full hour at or before the earliest start of a timed entry
 * (entries continuing from an earlier day and all-day ones don't count); without one the current hour if today is
 * shown, else [FIRST_VISIBLE_HOUR].
 */
internal fun firstVisibleHour(
    entriesByDay: Map<LocalDate, List<DayEntry>>,
    today: LocalDate,
    now: LocalTime,
): Int {
    val earliest =
        entriesByDay.values
            .flatten()
            .filter { !it.allDay && !it.continuesBefore }
            .minOfOrNull { it.startMinute }
    return when {
        earliest != null -> earliest / 60
        today in entriesByDay.keys -> now.hour
        else -> FIRST_VISIBLE_HOUR
    }
}

private const val MINUTE_MILLIS = 60_000L

/** The clock the "now" line of the day and week grid follows (tests provide their own). */
internal val LocalNowClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }

/** Day columns over a 24-hour grid, all-day events in a strip above it; one column for the day view, seven for the week. */
@Composable
private fun TimeGrid(
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
) {
    val days = state.days
    val entriesByDay =
        remember(state.occurrences, days, state.zone) { days.associateWith { entriesOn(state.occurrences, it, state.zone) } }
    val marks = remember(state.overlay, state.tasks, state.from, state.to, state.today) { state.taskMarks }
    val week = state.view == CalendarView.WEEK
    val locale = currentLocale()
    Column(Modifier.fillMaxSize().testTag(CalendarTags.TIME_GRID)) {
        if (week) {
            Row(Modifier.fillMaxWidth().padding(start = GUTTER)) {
                days.forEach { day ->
                    WeekDayHeader(day, day == state.today, locale, Modifier.weight(1f)) { callbacks.openDay(day) }
                }
            }
        }
        AllDayStrip(days, entriesByDay, marks, state, callbacks)
        HorizontalDivider()
        if (!week && state.shown && entriesByDay.values.all { it.isEmpty() } && days.none { marks[it].orEmpty().isNotEmpty() }) {
            Text(
                stringResource(R.string.calendar_day_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = GUTTER + 8.dp, top = 8.dp).testTag(CalendarTags.EMPTY),
            )
        }
        val hourPx = with(LocalDensity.current) { HOUR_HEIGHT.roundToPx() }
        val scroll = rememberScrollState(hourPx * FIRST_VISIBLE_HOUR)
        val clock = LocalNowClock.current
        // The period the grid was last positioned for: a reload of the same period keeps where the user scrolled to.
        // Saveable like the scroll state, so a grid shown again for its period (rotation, back to the tab) keeps the
        // restored position instead of being positioned again.
        var positionedFor by rememberSaveable { mutableStateOf<String?>(null) }
        val period = GridPeriod(state.view, days.first(), days.last()).key
        LaunchedEffect(period, state.shown, entriesByDay) {
            if (!state.shown) {
                positionedFor = null
            } else if (positionedFor != period) {
                val hour = firstVisibleHour(entriesByDay, state.today, LocalTime.now(clock.withZone(state.zone)))
                // Clamped to the scrollable range by the scroll state (an entry near midnight scrolls to the end).
                scroll.scrollTo(hourPx * hour)
                positionedFor = period
            }
        }
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize().verticalScroll(scroll).testTag(CalendarTags.GRID_SCROLL)) {
                HourLabels(locale)
                days.forEach { day ->
                    DayColumn(day, entriesByDay[day].orEmpty(), state, week, callbacks, Modifier.weight(1f))
                }
            }
            // Over the scrolling grid: per day column, how many entries are scrolled out of view above and below.
            Row(Modifier.matchParentSize().padding(start = GUTTER)) {
                days.forEach { day ->
                    HiddenEntryChips(day, entriesByDay[day].orEmpty(), scroll, week, Modifier.weight(1f))
                }
            }
        }
    }
}

/** How far an entry revealed by a chip tap is kept from the edge, so the chip still drawn there does not cover it. */
internal val HIDDEN_ENTRY_MARGIN = 32.dp

/** The chips of one day column: "▲ n" at the top edge, "▼ n" at the bottom; a tap scrolls the nearest one into view. */
@Composable
private fun HiddenEntryChips(
    day: LocalDate,
    entries: List<DayEntry>,
    scroll: ScrollState,
    week: Boolean,
    modifier: Modifier,
) {
    val pxPerMinute = with(LocalDensity.current) { HOUR_HEIGHT.toPx() } / 60f
    val margin = with(LocalDensity.current) { HIDDEN_ENTRY_MARGIN.roundToPx() }
    val hidden by remember(entries, scroll, pxPerMinute, margin) {
        derivedStateOf { hiddenEntries(entries, scroll.value, scroll.viewportSize, pxPerMinute, margin) }
    }
    val scope = rememberCoroutineScope()
    Box(modifier.fillMaxHeight()) {
        hidden.scrollToAbove?.let { target ->
            HiddenChip(
                count = hidden.above,
                earlier = true,
                week = week,
                modifier = Modifier.align(Alignment.TopCenter).testTag(CalendarTags.hiddenAbove(day)),
            ) { scope.launch { scroll.animateScrollTo(target) } }
        }
        hidden.scrollToBelow?.let { target ->
            HiddenChip(
                count = hidden.below,
                earlier = false,
                week = week,
                modifier = Modifier.align(Alignment.BottomCenter).testTag(CalendarTags.hiddenBelow(day)),
            ) { scope.launch { scroll.animateScrollTo(target) } }
        }
    }
}

@Composable
private fun HiddenChip(
    count: Int,
    earlier: Boolean,
    week: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val label = hiddenChipLabel(count, earlier, week)
    val description =
        if (earlier) {
            pluralStringResource(R.plurals.calendar_hidden_earlier_description, count, count)
        } else {
            pluralStringResource(R.plurals.calendar_hidden_later_description, count, count)
        }
    // The narrow week columns (about 44dp on a 360dp phone) cannot hold the 48dp minimum touch target.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides if (week) Dp.Unspecified else 48.dp) {
        HiddenChipSurface(label, description, week, modifier, onClick)
    }
}

/** The visible text of a chip (TalkBack reads the description instead). */
@Composable
internal fun hiddenChipLabel(
    count: Int,
    earlier: Boolean,
    week: Boolean,
): String {
    val arrow = if (earlier) "▲" else "▼"
    // The narrow week columns get the arrow and the number only; the day view says more.
    return when {
        week -> stringResource(R.string.calendar_hidden_short, arrow, count)
        earlier -> pluralStringResource(R.plurals.calendar_hidden_earlier, count, arrow, count)
        else -> pluralStringResource(R.plurals.calendar_hidden_later, count, arrow, count)
    }
}

@Composable
private fun HiddenChipSurface(
    label: String,
    description: String,
    week: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 2.dp,
        modifier =
            modifier
                .padding(2.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    role = Role.Button
                },
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = if (week) 4.dp else 8.dp, vertical = 2.dp).clearAndSetSemantics { },
        )
    }
}

@Composable
private fun WeekDayHeader(
    day: LocalDate,
    isToday: Boolean,
    locale: Locale,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp).testTag(CalendarTags.day(day)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}",
                style = MaterialTheme.typography.labelLarge,
                color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AllDayStrip(
    days: List<LocalDate>,
    entriesByDay: Map<LocalDate, List<DayEntry>>,
    /** The overlay's tasks: all shown here, also those due at a time (their time is in the day view's label). */
    marks: Map<LocalDate, List<TaskMark>>,
    state: CalendarUiState,
    callbacks: CalendarCallbacks,
) {
    // Shown also without all-day entries, so a long press on it can create one.
    val locale = currentLocale()
    val detailed = state.view == CalendarView.DAY
    val haptics = LocalHapticFeedback.current
    val newEvent = stringResource(R.string.calendar_new_event_here)
    val allDayLabel = stringResource(R.string.calendar_all_day)
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
    // The pointerInput of a column keeps its first callbacks until the day changes: always call the latest create.
    val create by rememberUpdatedState(callbacks.create)
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = ALL_DAY_MIN_HEIGHT)
            .padding(vertical = 2.dp),
    ) {
        Text(
            allDayLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            modifier = Modifier.width(GUTTER).padding(horizontal = 4.dp),
        )
        days.forEach { day ->
            var pressed by remember(day) { mutableStateOf(false) }
            // Spoken by a screen reader, which focuses the column for its "New event" (long click) action.
            val description = "$allDayLabel, ${day.format(dateFormat)}"
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .longPressAt(
                        day,
                        onPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            pressed = true
                        },
                        onRelease = {
                            pressed = false
                            create(day, null, true)
                        },
                        onCancel = { pressed = false },
                    ).semantics {
                        contentDescription = description
                        // Unlabelled: makes the column actionable for TalkBack; the custom action announces "New event".
                        onLongClick {
                            create(day, null, true)
                            true
                        }
                        customActions =
                            listOf(
                                CustomAccessibilityAction(newEvent) {
                                    create(day, null, true)
                                    true
                                },
                            )
                    }.padding(horizontal = 1.dp)
                    .testTag(CalendarTags.allDay(day)),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    entriesByDay[day].orEmpty().filter { it.allDay }.forEach { entry ->
                        EventBlock(
                            entry,
                            state.calendar(entry.occurrence.calendarId),
                            null,
                            callbacks.open,
                            Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        )
                    }
                    marks[day].orEmpty().forEach { mark ->
                        TaskChip(mark, detailed, locale, callbacks.openTask, Modifier.fillMaxWidth().padding(vertical = 1.dp))
                    }
                }
                // An overlay, so the strip keeps its height while the finger is down.
                if (pressed) NewEventGhost(Modifier.matchParentSize().testTag(CalendarTags.ghost(day)))
            }
        }
    }
}

@Composable
private fun HourLabels(locale: Locale) {
    val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    Column(Modifier.width(GUTTER)) {
        for (hour in 0 until 24) {
            Box(Modifier.height(HOUR_HEIGHT).fillMaxWidth().padding(end = 6.dp), contentAlignment = Alignment.TopEnd) {
                if (hour > 0) {
                    Text(
                        LocalTime.of(hour, 0).format(format),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.offset(y = (-7).dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate,
    entries: List<DayEntry>,
    state: CalendarUiState,
    week: Boolean,
    callbacks: CalendarCallbacks,
    modifier: Modifier,
) {
    val placed = remember(entries) { layoutDay(entries) }
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val pxPerMinute = with(LocalDensity.current) { HOUR_HEIGHT.toPx() } / 60f
    val haptics = LocalHapticFeedback.current
    val newEvent = stringResource(R.string.calendar_new_event_here)
    // Spoken by a screen reader, which focuses the column for its "New event" (long click) action.
    val description = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
    // The pointerInput keeps its first callbacks until the key changes: always call the latest create.
    val create by rememberUpdatedState(callbacks.create)
    // The slot a recognised long press would create, shown as a ghost block until the finger is lifted.
    var ghost by remember(day) { mutableStateOf<LocalTime?>(null) }
    BoxWithConstraints(
        modifier
            .height(HOUR_HEIGHT * 24)
            .longPressAt(
                day to pxPerMinute,
                onPress = { position ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    ghost = slotStart(position.y, pxPerMinute)
                },
                onRelease = {
                    ghost?.let { create(day, it, false) }
                    ghost = null
                },
                onCancel = { ghost = null },
            ).semantics {
                contentDescription = description
                // Unlabelled: makes the column actionable for TalkBack; "New event" is announced by the custom action.
                onLongClick {
                    create(day, null, false)
                    true
                }
                customActions =
                    listOf(
                        CustomAccessibilityAction(newEvent) {
                            create(day, null, false)
                            true
                        },
                    )
            },
    ) {
        // Hour lines, and a hairline between the days of the week.
        for (hour in 0 until 24) {
            HorizontalDivider(Modifier.offset(y = HOUR_HEIGHT * hour), color = lineColor.copy(alpha = 0.6f))
        }
        if (week) Box(Modifier.fillMaxHeight().width(0.5.dp).background(lineColor))
        val laneWidth = maxWidth
        placed.forEach { item ->
            val top = HOUR_HEIGHT * item.entry.startMinute / 60f
            val height = HOUR_HEIGHT * (visibleEnd(item.entry) - item.entry.startMinute) / 60f
            val width = laneWidth / item.lanes
            EventBlock(
                item.entry,
                state.calendar(item.entry.occurrence.calendarId),
                state.zone.takeUnless { week },
                callbacks.open,
                Modifier
                    .offset(x = width * item.lane, y = top)
                    .width(width)
                    .height(height)
                    .padding(start = 1.dp, end = 1.dp, bottom = 1.dp),
            )
        }
        if (day == state.today) NowLine(state.zone)
        ghost?.let { start ->
            NewEventGhost(
                Modifier
                    .offset(y = HOUR_HEIGHT * (start.hour * 60 + start.minute) / 60f)
                    .fillMaxWidth()
                    .height(HOUR_HEIGHT * NEW_EVENT_HOURS.toInt())
                    .padding(horizontal = 1.dp)
                    .testTag(CalendarTags.ghost(day)),
            )
        }
    }
}

/** The all-day strip's height without entries: still big enough to be long pressed. */
private val ALL_DAY_MIN_HEIGHT = 28.dp

/** The slot a long press will create: an outlined, translucent block in the primary color. */
@Composable
private fun NewEventGhost(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier
            .clip(shape)
            .background(color.copy(alpha = 0.24f))
            .border(1.5.dp, color, shape),
    )
}

@Composable
private fun NowLine(zone: ZoneId) {
    val clock = LocalNowClock.current
    var now by remember(clock, zone) { mutableStateOf(LocalTime.now(clock.withZone(zone))) }
    // The line moves with the time while the grid is shown: checked again at the start of every minute.
    LaunchedEffect(clock, zone) {
        while (true) {
            delay(MINUTE_MILLIS - clock.millis() % MINUTE_MILLIS)
            now = LocalTime.now(clock.withZone(zone))
        }
    }
    val color = MaterialTheme.colorScheme.error
    Box(
        Modifier
            .offset { IntOffset(0, (HOUR_HEIGHT * (now.hour * 60 + now.minute) / 60f).roundToPx()) }
            .fillMaxWidth()
            .height(2.dp)
            .background(color)
            .testTag(CalendarTags.NOW),
    )
}

/** An event in the grid or the all-day strip: tinted with its calendar's color, a solid stripe on its leading edge. */
@Composable
private fun EventBlock(
    entry: DayEntry,
    calendar: CalendarInfo?,
    /** Given: the time is shown under the title (there is room for it in the day view). */
    timeZone: ZoneId?,
    onOpen: (Occurrence) -> Unit,
    modifier: Modifier,
) {
    val color = calendarColor(calendar)
    val shape = RoundedCornerShape(4.dp)
    Row(
        modifier
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(color.copy(alpha = 0.18f))
            .clickable { onOpen(entry.occurrence) }
            .testTag(CalendarTags.entry(entry.occurrence.key, entry.date)),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(color))
        Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
            Text(
                entry.occurrence.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (timeZone == null) 3 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (timeZone != null && !entry.allDay) {
                Text(
                    listOfNotNull(timeLabel(entry, timeZone), entry.occurrence.location).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
