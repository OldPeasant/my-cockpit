package ch.sonensei.cockpit.gtd.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sonensei.cockpit.core.settings.UserSettings
import ch.sonensei.cockpit.core.settings.UserSettingsRepository
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.HighPrioCounter
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.data.highPrioFirst
import ch.sonensei.cockpit.gtd.data.highPrioHint
import ch.sonensei.cockpit.gtd.next.CompletionMessage
import ch.sonensei.cockpit.gtd.next.CompletionSnackbar
import ch.sonensei.cockpit.gtd.next.TaskCompleter
import ch.sonensei.cockpit.gtd.next.TaskCompletionRepository
import ch.sonensei.cockpit.gtd.task.CalendarChoice
import ch.sonensei.cockpit.gtd.task.ConvertedItem
import ch.sonensei.cockpit.gtd.task.EventPlan
import ch.sonensei.cockpit.gtd.task.NewContextState
import ch.sonensei.cockpit.gtd.task.after
import ch.sonensei.cockpit.gtd.task.selected
import ch.sonensei.cockpit.gtd.task.withCreated
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import javax.inject.Inject

/** The buttons of the processing mode, in the order of the GTD decision: act on it, defer it, or drop it. */
enum class InboxActionKind { DONE, NEXT, WAITING, SCHEDULE, CALENDAR, TICKLER, SOMEDAY, REFERENCE, TRASH }

/** The value an action asks for before it runs: a date, who it waits for, or where the event goes. */
data class InboxPrompt(
    val kind: InboxActionKind,
    val date: LocalDate,
    val text: String = "",
    /** Where and when "To calendar" puts the item. */
    val plan: EventPlan? = null,
    /** The calendars "To calendar" offers. */
    val calendars: CalendarChoice = CalendarChoice(),
) {
    fun isValid(today: LocalDate): Boolean =
        when (kind) {
            InboxActionKind.TICKLER -> date.isAfter(today)
            InboxActionKind.CALENDAR -> plan?.isValid == true && !calendars.calendars.isNullOrEmpty()
            else -> true
        }

    /** The action to run; timed events of "To calendar" are in [zone]. */
    fun action(zone: ZoneId = ZoneId.systemDefault()): InboxAction =
        when (kind) {
            InboxActionKind.CALENDAR -> InboxAction.ToCalendar(checkNotNull(plan).request(zone))
            InboxActionKind.WAITING -> InboxAction.Waiting(text)
            InboxActionKind.SCHEDULE -> InboxAction.Schedule(date)
            InboxActionKind.TICKLER -> InboxAction.Tickler(date)
            else -> error("$kind needs no prompt")
        }
}

/** Why the last action did not go through; the item is back in the queue. */
enum class InboxMessage { OFFLINE, CONFLICT, FAILED }

data class InboxUiState(
    /** The items still to process, in Inbox order (without those whose action is running). */
    val tasks: List<GtdTask> = emptyList(),
    /** When the shown Inbox was loaded; `null` while nothing was ever loaded. */
    val refreshedAt: Instant? = null,
    /** The server is unreachable: the cached Inbox is shown read-only, every action is disabled. */
    val offline: Boolean = false,
    val contexts: List<GtdContext> = emptyList(),
    /** The active projects, which the "Project" row offers. */
    val projects: List<GtdProject> = emptyList(),
    val processing: Boolean = false,
    /** Items processed since the processing mode started. */
    val processed: Int = 0,
    /** The attributes shown for [current]: its own, with the inline changes over them. */
    val clarification: Clarification = Clarification(),
    val prompt: InboxPrompt? = null,
    val message: InboxMessage? = null,
    /** A reload asked for by the user (the offline banner's retry) is running. */
    val retrying: Boolean = false,
    val today: LocalDate = LocalDate.MIN,
    /** The undo offer after a task was completed from the list, or why completing failed. */
    val snackbar: CompletionSnackbar? = null,
    /** Where the last converted item went ("To reference", "To calendar"), until the user saw it. */
    val converted: ConvertedItem? = null,
    /** The open "New context…" dialog of the processed item, or `null`. */
    val newContext: NewContextState? = null,
    /** The count of open high-prio tasks for the "more than 3" hint after the flag was set while processing, until shown. */
    val highPrioHint: Int? = null,
) {
    /** The item being processed. */
    val current: GtdTask? get() = tasks.firstOrNull()

    val actionsEnabled: Boolean get() = !offline && current != null

    /** Whether the [kind] button can be tapped: those that use the project wait for the name of a new one. */
    fun enabled(kind: InboxActionKind): Boolean = actionsEnabled && !(kind.usesProject() && clarification.projectIncomplete)
}

/** Whether [this] files the item under the chosen project ("Next", "Waiting", "Schedule", "Someday"); the only definition of that set. */
fun InboxActionKind.usesProject(): Boolean = this in PROJECT_KINDS

private val PROJECT_KINDS = setOf(InboxActionKind.NEXT, InboxActionKind.WAITING, InboxActionKind.SCHEDULE, InboxActionKind.SOMEDAY)

/** The Inbox and its processing mode (SPEC.md §5.3): one item at a time, clarified inline, then moved out. */
@HiltViewModel
class InboxViewModel internal constructor(
    private val inbox: InboxRepository,
    private val tasks: TaskRepository,
    projects: ProjectRepository,
    private val contexts: ContextRepository,
    completion: TaskCompletionRepository,
    private val clock: Clock,
    /** The synced settings: "To calendar" puts timed events in their time zone (else the [clock]'s, SPEC.md §5.3). */
    private val settings: StateFlow<UserSettings?> = MutableStateFlow(null),
    /** Counts the open high-prio tasks for the "more than 3" hint; `null` when it cannot be had (then no hint). */
    private val highPrioCount: suspend () -> Int? = { null },
    /** Monotonic milliseconds, for the double-tap guard. */
    private val uptimeMs: () -> Long,
) : ViewModel() {
    @Inject
    constructor(
        inbox: InboxRepository,
        tasks: TaskRepository,
        projects: ProjectRepository,
        contexts: ContextRepository,
        completion: TaskCompletionRepository,
        settings: UserSettingsRepository,
        highPrio: HighPrioCounter,
    ) : this(
        inbox,
        tasks,
        projects,
        contexts,
        completion,
        Clock.systemDefaultZone(),
        settings.settings,
        highPrio::openHighPrioCount,
        { System.nanoTime() / 1_000_000 },
    )

    private val completer = TaskCompleter(viewModelScope, completion)

    /** When the last action started: taps right after it belong to the item that just left (see [choose]). */
    private var lastRunAt: Long? = null

    /** Counts the started actions: "where it went" describes only the latest action, whatever answers last (as on the web). */
    private var runSeq = 0

    /** The running load of the "To calendar" calendars: a newer load cancels it, so an older answer never wins. */
    private var calendarsJob: Job? = null

    /** The zone of timed events: the user's synced time zone, else the device's. */
    private val zone: ZoneId get() = settings.value?.timeZone ?: clock.zone

    private data class Local(
        val processing: Boolean = false,
        val processed: Int = 0,
        /** Items whose action is running: they are no longer offered. */
        val busy: Set<UUID> = emptySet(),
        /** The inline changes, for the item they were made on. */
        val edit: Pair<UUID, Clarification>? = null,
        /** The open prompt, for the item it was opened on. */
        val prompt: Pair<UUID, InboxPrompt>? = null,
        val message: InboxMessage? = null,
        val retrying: Boolean = false,
        val converted: ConvertedItem? = null,
        /** The open "New context…" dialog, for the item it was opened on. */
        val newContext: Pair<UUID, NewContextState>? = null,
        /** Contexts made here: the chips show them before the contexts have reloaded. */
        val createdContexts: List<GtdContext> = emptyList(),
        val highPrioHint: Int? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<InboxUiState> =
        combine(
            tasks.observe(TaskView.INBOX),
            projects.observe(),
            contexts.observe(),
            local,
            completer.state,
        ) { inbox, projectList, contextList, l, done ->
            val queue = highPrioFirst(inbox.data.filter { it.id !in l.busy && !done.hides(it) })
            val current = queue.firstOrNull()
            val active = projectList.data.filter { it.status == ProjectStatus.ACTIVE }
            InboxUiState(
                tasks = queue,
                refreshedAt = inbox.refreshedAt,
                offline = inbox.offline,
                contexts = withCreated(contextList.data, l.createdContexts),
                projects = active,
                processing = l.processing,
                processed = l.processed,
                clarification = current?.let { clarificationOf(it, l, active) } ?: Clarification(),
                prompt = l.prompt?.takeIf { it.first == current?.id }?.second,
                message = l.message,
                retrying = l.retrying,
                today = today(),
                snackbar = done.snackbar,
                converted = l.converted,
                newContext = l.newContext?.takeIf { it.first == current?.id }?.second,
                highPrioHint = l.highPrioHint,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), InboxUiState(today = today()))

    fun startProcessing() = local.update { it.copy(processing = true, processed = 0, prompt = null, message = null) }

    fun stopProcessing() = local.update { it.copy(processing = false, prompt = null) }

    fun setEnergy(energy: Energy?) = edit { it.copy(energy = energy) }

    fun setCreativity(creativity: Creativity?) = edit { it.copy(creativity = creativity) }

    fun setEstimate(minutes: Int?) = edit { it.copy(timeEstimateMin = minutes) }

    /** Sets or clears the high prio flag; it is saved with the action ("Someday" and "Tickler" clear it). */
    fun setHighPrio(on: Boolean) = edit { it.copy(highPrio = on) }

    /** The "more than 3" hint was shown. */
    fun dismissHighPrioHint(shown: Int) = local.update { if (it.highPrioHint == shown) it.copy(highPrioHint = null) else it }

    fun toggleContext(id: UUID) = edit { it.copy(contextIds = if (id in it.contextIds) it.contextIds - id else it.contextIds + id) }

    /** "New context…" of the contexts row: opens the name dialog for the processed item. */
    fun openNewContext() {
        val state = uiState.value
        val task = state.current ?: return
        if (!state.actionsEnabled) return
        local.update { it.copy(newContext = task.id to NewContextState()) }
    }

    fun editNewContext(name: String) =
        local.update { l -> l.copy(newContext = l.newContext?.let { (id, d) -> id to d.copy(name = name, error = null) }) }

    fun dismissNewContext() = local.update { if (it.newContext?.second?.busy == true) it else it.copy(newContext = null) }

    /**
     * Creates the typed context (or finds the existing one with that name) and selects it on the item the dialog was
     * opened on. A failure keeps the dialog with the typed name and an error, and selects nothing.
     */
    fun confirmNewContext() {
        val (itemId, dialog) = local.value.newContext ?: return
        if (!dialog.canConfirm) return
        local.update { it.copy(newContext = itemId to dialog.copy(busy = true, error = null)) }
        viewModelScope.launch {
            val result = contexts.create(dialog.name, uiState.value.contexts)
            val context = result.selected()
            if (context == null) {
                local.update { l -> l.copy(newContext = l.newContext?.let { (id, d) -> id to d.after(result) }) }
                return@launch
            }
            val state = uiState.value
            val task = state.tasks.firstOrNull { it.id == itemId }
            local.update { l ->
                val created = l.createdContexts.filter { it.id != context.id } + context
                val edit =
                    task?.let {
                        val c = clarificationOf(it, l, state.projects)
                        it.id to if (context.id in c.contextIds) c else c.copy(contextIds = c.contextIds + context.id)
                    } ?: l.edit
                l.copy(newContext = null, createdContexts = created, edit = edit)
            }
        }
    }

    /** Chooses the project the item goes to; `null` is "None". */
    fun selectProject(id: UUID?) = edit { it.copy(projectId = id, newProject = null) }

    /** Chooses "+ New project…" (an empty name until typed). */
    fun selectNewProject() = edit { it.copy(projectId = null, newProject = it.newProject ?: "") }

    /** The name typed for "+ New project…". */
    fun setNewProjectName(name: String) = edit { if (it.newProject == null) it else it.copy(newProject = name) }

    /**
     * Reloads the Inbox from the server. A reload that works clears the offline state, so the actions are enabled
     * again without waiting for the next automatic sync.
     */
    fun retry() {
        if (local.value.retrying) return
        local.update { it.copy(retrying = true) }
        viewModelScope.launch {
            try {
                tasks.refresh(TaskView.INBOX)
            } finally {
                local.update { it.copy(retrying = false) }
            }
        }
    }

    /**
     * Runs [kind] on the current item, or opens its prompt first. [itemId] is the item the button was shown for: a
     * tap that arrives after that item left the queue (a double tap) is dropped instead of acting on the next item.
     * Taps within [TAP_GUARD_MS] of the last action are dropped too: by then the buttons may already show the next
     * item, which the user has not seen yet.
     */
    fun choose(
        itemId: UUID,
        kind: InboxActionKind,
    ) {
        val state = uiState.value
        val task = state.current?.takeIf { it.id == itemId } ?: return
        if (!state.enabled(kind) || justRan()) return
        val action =
            when (kind) {
                InboxActionKind.DONE -> InboxAction.Done
                InboxActionKind.NEXT -> InboxAction.Next
                InboxActionKind.SOMEDAY -> InboxAction.Someday
                InboxActionKind.TRASH -> InboxAction.Trash
                InboxActionKind.REFERENCE -> InboxAction.ToReference
                else -> null
            }
        if (action != null) {
            run(task, action)
            return
        }
        val plan = if (kind == InboxActionKind.CALENDAR) EventPlan.startingAfter(ZonedDateTime.now(clock.withZone(zone))) else null
        val prompt = InboxPrompt(kind, date = state.today.plusDays(1), plan = plan)
        local.update { it.copy(prompt = task.id to prompt, message = null) }
        if (kind == InboxActionKind.CALENDAR) loadCalendars()
    }

    /** Loads the calendars of the open "To calendar" prompt again, after they failed to load. */
    fun retryCalendars() = loadCalendars()

    private fun loadCalendars() {
        val itemId = local.value.prompt?.first ?: return
        updatePrompt { it.copy(calendars = CalendarChoice()) }
        calendarsJob?.cancel()
        calendarsJob =
            viewModelScope.launch {
                val calendars = inbox.calendars()
                local.update { l ->
                    val (id, prompt) =
                        l.prompt?.takeIf { it.first == itemId && it.second.kind == InboxActionKind.CALENDAR }
                            ?: return@update l
                    val choice = CalendarChoice(calendars, failed = calendars == null)
                    val plan = calendars?.let { prompt.plan?.withCalendarOf(it) } ?: prompt.plan
                    l.copy(prompt = id to prompt.copy(calendars = choice, plan = plan))
                }
            }
    }

    /** The converted item was shown (or opened). */
    fun dismissConverted(shown: ConvertedItem) = local.update { if (it.converted == shown) it.copy(converted = null) else it }

    fun updatePrompt(change: (InboxPrompt) -> InboxPrompt) =
        local.update { l -> l.copy(prompt = l.prompt?.let { (id, p) -> id to change(p) }) }

    fun cancelPrompt() = local.update { it.copy(prompt = null) }

    /** Runs the open prompt's action on [itemId], if that still is the current item (see [choose]). */
    fun confirmPrompt(itemId: UUID) {
        val state = uiState.value
        val task = state.current?.takeIf { it.id == itemId } ?: return
        val prompt = state.prompt ?: return
        if (!state.enabled(prompt.kind) || justRan() || !prompt.isValid(state.today)) return
        run(task, prompt.action(zone))
    }

    fun dismissMessage() = local.update { it.copy(message = null) }

    /** Completes [task] from the list (not while offline): it disappears at once, the snackbar offers to undo it. */
    fun complete(task: GtdTask) {
        if (uiState.value.offline || completer.state.value.hides(task)) return
        completer.complete(task)
        refreshInboxAfter(task.id)
    }

    fun undo(offer: CompletionSnackbar.Undo) {
        completer.undo(offer)
        refreshInboxAfter(offer.completion.taskId)
    }

    fun dismissSnackbar(shown: CompletionSnackbar) = completer.dismiss(shown)

    /** The item leaves the queue at once; if the server refuses, it comes back with a message. */
    private fun run(
        task: GtdTask,
        action: InboxAction,
    ) {
        lastRunAt = uptimeMs()
        val seq = ++runSeq
        val clarification = clarificationOf(task, local.value, uiState.value.projects)
        local.update { it.copy(busy = it.busy + task.id, prompt = null, message = null) }
        viewModelScope.launch {
            val result = inbox.process(task, clarification, action)
            val flagged = result == ProcessResult.Processed && action.keepsHighPrio() && clarification.highPrio && !task.highPrio
            val hint = if (flagged) highPrioHint(highPrioCount) else null
            local.update {
                val message =
                    when (result) {
                        ProcessResult.Processed, is ProcessResult.Converted -> null
                        ProcessResult.Offline -> InboxMessage.OFFLINE
                        ProcessResult.Conflict -> InboxMessage.CONFLICT
                        is ProcessResult.Rejected -> InboxMessage.FAILED
                    }
                it.copy(
                    busy = it.busy - task.id,
                    processed = if (message == null) it.processed + 1 else it.processed,
                    edit = it.edit?.takeIf { (id, _) -> id != task.id || message != null },
                    message = message ?: it.message,
                    converted = (result as? ProcessResult.Converted)?.item?.takeIf { seq == runSeq } ?: it.converted,
                    highPrioHint = hint ?: it.highPrioHint,
                )
            }
        }
    }

    /**
     * Reloads the Inbox once the completion or undo of [taskId] has an answer from the server. The shared completion
     * reloads only Next and Today; without this the Inbox keeps the version from before, and the next completion or
     * undo of the task is refused as changed elsewhere (412). Not after an offline failure: nothing reached the server.
     */
    private fun refreshInboxAfter(taskId: UUID) {
        viewModelScope.launch {
            val answered = completer.state.first { taskId !in it.pending }
            if (answered.snackbar != CompletionSnackbar.Failed(CompletionMessage.OFFLINE)) tasks.refresh(TaskView.INBOX)
        }
    }

    private fun edit(change: (Clarification) -> Clarification) {
        val state = uiState.value
        val task = state.current ?: return
        local.update { it.copy(edit = task.id to change(clarificationOf(task, it, state.projects))) }
    }

    /**
     * The attributes shown for [task]: the inline changes, else its own. The project starts as "None" unless the item
     * already has one of the [active] projects (captured with `#project`): no project is ever chosen for the user.
     */
    private fun clarificationOf(
        task: GtdTask,
        l: Local,
        active: List<GtdProject>,
    ): Clarification =
        l.edit?.takeIf { it.first == task.id }?.second
            ?: Clarification.of(task).let { c -> if (active.any { it.id == c.projectId }) c else c.copy(projectId = null) }

    private fun justRan(): Boolean = lastRunAt?.let { uptimeMs() - it < TAP_GUARD_MS } ?: false

    private fun today(): LocalDate = LocalDate.now(clock)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val TAP_GUARD_MS = 500L
    }
}
