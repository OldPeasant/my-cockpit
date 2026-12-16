package ch.sonensei.cockpit.gtd.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.data.highPrioFirst
import ch.sonensei.cockpit.gtd.next.CompletionSnackbar
import ch.sonensei.cockpit.gtd.next.TaskCompleter
import ch.sonensei.cockpit.gtd.next.TaskCompletionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** The task sections of the Today view, in this order. */
enum class TodaySectionKind { OVERDUE, DUE, SCHEDULED }

data class TodaySection(
    val kind: TodaySectionKind,
    val tasks: List<GtdTask>,
)

data class TodayUiState(
    /** The sections that have tasks; a task shows in the first section it belongs to. */
    val sections: List<TodaySection> = emptyList(),
    val contexts: List<GtdContext> = emptyList(),
    /** The title of every cached project (any status), by id: the rows show their task's project. */
    val projectTitles: Map<UUID, String> = emptyMap(),
    /** When the shown lists were loaded (the older of the two); `null` while one was never loaded. */
    val refreshedAt: Instant? = null,
    /** The server is unreachable: the cached lists are shown read-only, completing is disabled. */
    val offline: Boolean = false,
    val snackbar: CompletionSnackbar? = null,
    val today: LocalDate = LocalDate.MIN,
    /** The last load of one of the two lists failed although the server was reachable. */
    val loadFailed: Boolean = false,
) {
    val loading: Boolean get() = refreshedAt == null && sections.isEmpty() && !offline && !loadFailed

    /**
     * A list the screen needs was never loaded because its load failed: the screen shows an error with a retry, in
     * full when there is nothing to show, else as a banner above the sections of the other list.
     */
    val firstLoadFailed: Boolean get() = refreshedAt == null && loadFailed
}

/**
 * The Today view (SPEC.md §5.3): overdue tasks and tasks due today (the cached Today view), then the Next tasks
 * scheduled for today: the server moves due SCHEDULED tasks to NEXT, clears their scheduled date and marks them
 * `releasedOn` that day. With completion and undo.
 */
@HiltViewModel
class TodayViewModel internal constructor(
    private val tasks: TaskRepository,
    contexts: ContextRepository,
    completion: TaskCompletionRepository,
    private val clock: Clock,
    projects: Flow<Cached<List<GtdProject>>> = emptyFlow(),
) : ViewModel() {
    @Inject
    constructor(
        tasks: TaskRepository,
        contexts: ContextRepository,
        completion: TaskCompletionRepository,
        projects: ProjectRepository,
    ) : this(tasks, contexts, completion, Clock.systemDefaultZone(), projects.observe())

    /** The project titles by id; empty until the projects are loaded, so the lists don't wait for them. */
    private val projectTitles: Flow<Map<UUID, String>> =
        projects.map { cached -> cached.data.associate { it.id to it.title } }.onStart { emit(emptyMap()) }

    private val completer = TaskCompleter(viewModelScope, completion)

    val uiState: StateFlow<TodayUiState> =
        combine(
            tasks.observe(TaskView.TODAY),
            tasks.observe(TaskView.NEXT),
            contexts.observe(),
            projectTitles,
            completer.state,
        ) { due, next, contextList, titles, done ->
            val today = LocalDate.now(clock)
            val open = (due.data + next.data).filterNot(done::hides).distinctBy { it.id }
            val kinds = open.groupBy { sectionOf(it, today) }
            TodayUiState(
                sections = TodaySectionKind.entries.mapNotNull { kind -> kinds[kind]?.let { TodaySection(kind, highPrioFirst(it)) } },
                contexts = contextList.data,
                projectTitles = titles,
                refreshedAt = if (due.refreshedAt == null || next.refreshedAt == null) null else minOf(due.refreshedAt, next.refreshedAt),
                offline = due.offline || next.offline,
                snackbar = done.snackbar,
                today = today,
                loadFailed = due.failure != null || next.failure != null,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TodayUiState(today = LocalDate.now(clock)))

    /** Loads both lists again after a failed load; the screen shows them loading meanwhile. */
    fun retry() {
        viewModelScope.launch { tasks.refresh(TaskView.TODAY) }
        viewModelScope.launch { tasks.refresh(TaskView.NEXT) }
    }

    fun complete(task: GtdTask) {
        if (!uiState.value.offline) completer.complete(task)
    }

    fun undo(offer: CompletionSnackbar.Undo) = completer.undo(offer)

    fun dismiss(shown: CompletionSnackbar) = completer.dismiss(shown)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * The section [task] belongs to on [today], or `null` when it is not for today (a Next task without a date, or one
 * released on an earlier day). Like `GET /tasks?scheduled=today`: released today, or still scheduled for today or earlier.
 */
internal fun sectionOf(
    task: GtdTask,
    today: LocalDate,
): TodaySectionKind? {
    val dueDate = task.dueDate
    val scheduledDate = task.scheduledDate
    return when {
        dueDate != null && dueDate.isBefore(today) -> TodaySectionKind.OVERDUE
        dueDate == today -> TodaySectionKind.DUE
        task.releasedOn == today -> TodaySectionKind.SCHEDULED
        scheduledDate != null && !scheduledDate.isAfter(today) -> TodaySectionKind.SCHEDULED
        else -> null
    }
}
