package ch.sonensei.cockpit.gtd.inbox

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.core.settings.userCreativityLabel
import ch.sonensei.cockpit.core.settings.userEnergyLabel
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.next.CompletionSnackbar
import ch.sonensei.cockpit.gtd.next.CompletionSnackbarEffect
import ch.sonensei.cockpit.gtd.next.HighPrioBadge
import ch.sonensei.cockpit.gtd.next.TaskHeadline
import ch.sonensei.cockpit.gtd.next.TaskListTags
import ch.sonensei.cockpit.gtd.next.opensTask
import ch.sonensei.cockpit.gtd.task.ConvertedItem
import ch.sonensei.cockpit.gtd.task.LocalConvertedOpener
import ch.sonensei.cockpit.gtd.task.NewContextDialog
import ch.sonensei.cockpit.gtd.task.ToCalendarDialog
import ch.sonensei.cockpit.gtd.task.convertedText
import ch.sonensei.cockpit.ui.LocalFabClearance
import ch.sonensei.cockpit.ui.PlaceholderScreen
import dagger.hilt.internal.GeneratedComponentManagerHolder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

/**
 * The Inbox tab. Its view model comes from Hilt, so outside a Hilt activity (the shell's navigation tests, previews)
 * it shows the placeholder instead of failing.
 */
@Composable
fun InboxScreen(modifier: Modifier = Modifier) {
    if (LocalActivity.current is GeneratedComponentManagerHolder) {
        InboxRoute(modifier)
    } else {
        PlaceholderScreen(R.string.nav_inbox, Icons.Outlined.Inbox, modifier)
    }
}

@Composable
fun InboxRoute(
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InboxContent(state, InboxCallbacks.of(viewModel), modifier)
}

/** What the Inbox screen can ask for; one function per user action, so the screen can be tested without a view model. */
data class InboxCallbacks(
    val startProcessing: () -> Unit = {},
    val stopProcessing: () -> Unit = {},
    val setEnergy: (Energy?) -> Unit = {},
    val setCreativity: (Creativity?) -> Unit = {},
    val setEstimate: (Int?) -> Unit = {},
    val toggleContext: (UUID) -> Unit = {},
    /** Chooses a project; `null` is "None". */
    val selectProject: (UUID?) -> Unit = {},
    val selectNewProject: () -> Unit = {},
    val setNewProjectName: (String) -> Unit = {},
    /** The item the buttons were shown for, and the chosen action. */
    val choose: (UUID, InboxActionKind) -> Unit = { _, _ -> },
    val updatePrompt: ((InboxPrompt) -> InboxPrompt) -> Unit = {},
    val cancelPrompt: () -> Unit = {},
    /** The item the prompt was shown for. */
    val confirmPrompt: (UUID) -> Unit = {},
    val dismissMessage: () -> Unit = {},
    val retry: () -> Unit = {},
    /** Completes a task from the list. */
    val complete: (GtdTask) -> Unit = {},
    val undo: (CompletionSnackbar.Undo) -> Unit = {},
    val dismissSnackbar: (CompletionSnackbar) -> Unit = {},
    val retryCalendars: () -> Unit = {},
    /** The converted item was shown (or opened). */
    val dismissConverted: (ConvertedItem) -> Unit = {},
    /** "New context…" of the contexts row: open the dialog, type, confirm, dismiss. */
    val openNewContext: () -> Unit = {},
    val editNewContext: (String) -> Unit = {},
    val confirmNewContext: () -> Unit = {},
    val dismissNewContext: () -> Unit = {},
    val setHighPrio: (Boolean) -> Unit = {},
    /** The "more than 3" high-prio hint with this count was shown. */
    val dismissHighPrioHint: (Int) -> Unit = {},
) {
    companion object {
        fun of(vm: InboxViewModel) =
            InboxCallbacks(
                vm::startProcessing,
                vm::stopProcessing,
                vm::setEnergy,
                vm::setCreativity,
                vm::setEstimate,
                vm::toggleContext,
                vm::selectProject,
                vm::selectNewProject,
                vm::setNewProjectName,
                vm::choose,
                vm::updatePrompt,
                vm::cancelPrompt,
                vm::confirmPrompt,
                vm::dismissMessage,
                vm::retry,
                vm::complete,
                vm::undo,
                vm::dismissSnackbar,
                vm::retryCalendars,
                vm::dismissConverted,
                vm::openNewContext,
                vm::editNewContext,
                vm::confirmNewContext,
                vm::dismissNewContext,
                vm::setHighPrio,
                vm::dismissHighPrioHint,
            )
    }
}

internal object InboxTags {
    const val NEW_CONTEXT = "inbox-context-new"
    const val OFFLINE = "inbox-offline"
    const val RETRY = "inbox-retry"
    const val LIST = "inbox-list"
    const val PROCESS = "inbox-process"
    const val CURRENT = "inbox-current"
    const val LEFT = "inbox-left"
    const val MESSAGE = "inbox-message"
    const val PROMPT_TEXT = "inbox-prompt-text"
    const val PROMPT_CONFIRM = "inbox-prompt-confirm"
    const val PROJECT_NONE = "inbox-project-none"
    const val PROJECT_NEW = "inbox-project-new"
    const val PROJECT_NAME = "inbox-project-name"
    const val HIGH_PRIO = "inbox-high-prio"

    fun project(id: UUID) = "inbox-project-$id"

    fun action(kind: InboxActionKind) = "inbox-action-${kind.name.lowercase()}"
}

@Composable
fun InboxContent(
    state: InboxUiState,
    callbacks: InboxCallbacks,
    modifier: Modifier = Modifier,
) {
    val snackbarHost = remember { SnackbarHostState() }
    CompletionSnackbarEffect(state.snackbar, snackbarHost, callbacks.undo, callbacks.dismissSnackbar)
    ConvertedSnackbarEffect(state.converted, snackbarHost, callbacks.dismissConverted)
    HighPrioHintEffect(state.highPrioHint, snackbarHost, callbacks.dismissHighPrioHint)
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.offline) OfflineBanner(state.refreshedAt, state.retrying, callbacks.retry)
            state.message?.let { MessageBanner(it, callbacks.dismissMessage) }
            if (state.processing) {
                ProcessingMode(state, callbacks)
            } else {
                InboxList(state, callbacks)
            }
        }
        SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalFabClearance.current))
    }
}

/** Tells where a converted item went, with "Open" when the shell can open it. */
@Composable
private fun ConvertedSnackbarEffect(
    converted: ConvertedItem?,
    host: SnackbarHostState,
    dismiss: (ConvertedItem) -> Unit,
) {
    val resources = LocalResources.current
    val opener = LocalConvertedOpener.current
    LaunchedEffect(converted) {
        val item = converted ?: return@LaunchedEffect
        val result =
            host.showSnackbar(
                convertedText(resources, item),
                actionLabel = opener?.let { resources.getString(R.string.task_detail_convert_open) },
                withDismissAction = opener == null,
                duration = SnackbarDuration.Long,
            )
        dismiss(item)
        if (result == SnackbarResult.ActionPerformed) opener?.open(item)
    }
}

/** The non-blocking hint after setting the flag made more than 3 open high-prio tasks (SPEC.md §5.2). */
@Composable
private fun HighPrioHintEffect(
    count: Int?,
    host: SnackbarHostState,
    dismiss: (Int) -> Unit,
) {
    val resources = LocalResources.current
    LaunchedEffect(count) {
        val shown = count ?: return@LaunchedEffect
        host.showSnackbar(
            resources.getQuantityString(R.plurals.tasks_high_prio_hint, shown, shown),
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        dismiss(shown)
    }
}

@Composable
private fun OfflineBanner(
    refreshedAt: Instant?,
    retrying: Boolean,
    onRetry: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().testTag(InboxTags.OFFLINE)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Spacer(Modifier.padding(start = 12.dp))
            val text =
                refreshedAt?.let {
                    val time = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).format(it.atZone(ZoneId.systemDefault()))
                    stringResource(R.string.inbox_offline, time)
                } ?: stringResource(R.string.inbox_offline_never)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            TextButton(onClick = onRetry, enabled = !retrying, modifier = Modifier.testTag(InboxTags.RETRY)) {
                Text(stringResource(R.string.inbox_retry))
            }
        }
    }
}

@Composable
private fun MessageBanner(
    message: InboxMessage,
    onDismiss: () -> Unit,
) {
    val text =
        when (message) {
            InboxMessage.OFFLINE -> R.string.inbox_message_offline
            InboxMessage.CONFLICT -> R.string.inbox_message_conflict
            InboxMessage.FAILED -> R.string.inbox_message_failed
        }
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().testTag(InboxTags.MESSAGE)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(text),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.inbox_dismiss)) }
        }
    }
}

@Composable
private fun InboxList(
    state: InboxUiState,
    callbacks: InboxCallbacks,
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    state.refreshedAt == null && state.tasks.isEmpty() && !state.offline -> stringResource(R.string.inbox_loading)
                    else -> pluralStringResource(R.plurals.inbox_count, state.tasks.size, state.tasks.size)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = callbacks.startProcessing,
                enabled = state.actionsEnabled,
                modifier = Modifier.testTag(InboxTags.PROCESS),
            ) { Text(stringResource(R.string.inbox_process)) }
        }
        HorizontalDivider()
        if (state.tasks.isEmpty() && state.refreshedAt != null) {
            Text(
                stringResource(R.string.inbox_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag(InboxTags.LIST),
            contentPadding = PaddingValues(bottom = LocalFabClearance.current),
        ) {
            items(state.tasks, key = { it.id }) { task ->
                InboxRow(task, readOnly = state.offline, onComplete = callbacks.complete)
                HorizontalDivider()
            }
        }
    }
}

/** An Inbox item: a checkbox to complete it (disabled offline), its title and notes; tapping it opens the task detail. */
@Composable
private fun InboxRow(
    task: GtdTask,
    readOnly: Boolean,
    onComplete: (GtdTask) -> Unit,
) {
    ListItem(
        modifier = Modifier.testTag(TaskListTags.row(task.id)).opensTask(task),
        leadingContent = {
            val label = stringResource(R.string.tasks_complete, task.title)
            Checkbox(
                checked = false,
                onCheckedChange = { onComplete(task) },
                enabled = !readOnly,
                modifier = Modifier.testTag(TaskListTags.complete(task.id)).semantics { contentDescription = label },
            )
        },
        headlineContent = { TaskHeadline(task, LocalDate.now()) { Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        supportingContent =
            task.notesMd?.takeIf { it.isNotBlank() }?.let { notes ->
                { Text(notes, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
    )
}

@Composable
private fun ProcessingMode(
    state: InboxUiState,
    callbacks: InboxCallbacks,
) {
    val left = state.tasks.size
    val total = state.processed + left
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = callbacks.stopProcessing) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.inbox_stop))
            }
            Text(
                pluralStringResource(R.plurals.inbox_left, left, left),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f).testTag(InboxTags.LEFT),
            )
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 1f else state.processed.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
        val task = state.current
        if (task == null) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.inbox_all_done), style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = callbacks.stopProcessing) { Text(stringResource(R.string.inbox_back_to_list)) }
            }
            return
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            CurrentItem(task)
            ClarificationPanel(state, callbacks)
            HorizontalDivider()
            val prompt = state.prompt
            if (prompt?.kind == InboxActionKind.CALENDAR) {
                Actions(state::enabled) { kind -> callbacks.choose(task.id, kind) }
                ToCalendarDialog(
                    plan = checkNotNull(prompt.plan),
                    choice = prompt.calendars,
                    update = { change -> callbacks.updatePrompt { p -> p.copy(plan = p.plan?.let(change)) } },
                    onConfirm = { callbacks.confirmPrompt(task.id) },
                    onDismiss = callbacks.cancelPrompt,
                    onRetry = callbacks.retryCalendars,
                    enabled = state.actionsEnabled,
                )
            } else if (prompt == null) {
                Actions(state::enabled) { kind -> callbacks.choose(task.id, kind) }
            } else {
                PromptPanel(prompt, state, callbacks.updatePrompt, callbacks.cancelPrompt) { callbacks.confirmPrompt(task.id) }
            }
        }
    }
}

@Composable
private fun CurrentItem(task: GtdTask) {
    Column(Modifier.testTag(InboxTags.CURRENT), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(task.title, style = MaterialTheme.typography.headlineMedium)
        HighPrioBadge(task, LocalDate.now())
        task.notesMd?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ClarificationPanel(
    state: InboxUiState,
    callbacks: InboxCallbacks,
) {
    val enabled = state.actionsEnabled
    val c = state.clarification
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChipRow(stringResource(R.string.inbox_energy)) {
            Energy.entries.forEach { energy ->
                Chip(userEnergyLabel(energy.name, energy.label()), c.energy == energy, enabled) {
                    callbacks.setEnergy(
                        if (c.energy ==
                            energy
                        ) {
                            null
                        } else {
                            energy
                        },
                    )
                }
            }
        }
        ChipRow(stringResource(R.string.inbox_creativity)) {
            Creativity.entries.forEach { creativity ->
                Chip(userCreativityLabel(creativity.name, creativity.label()), c.creativity == creativity, enabled) {
                    callbacks.setCreativity(if (c.creativity == creativity) null else creativity)
                }
            }
        }
        ChipRow(stringResource(R.string.inbox_estimate)) {
            ESTIMATE_OPTIONS.forEach { minutes ->
                Chip(stringResource(R.string.inbox_estimate_minutes, minutes), c.timeEstimateMin == minutes, enabled) {
                    callbacks.setEstimate(if (c.timeEstimateMin == minutes) null else minutes)
                }
            }
        }
        ChipRow(stringResource(R.string.inbox_contexts)) {
            state.contexts.forEach { context ->
                Chip(context.name, context.id in c.contextIds, enabled) { callbacks.toggleContext(context.id) }
            }
            AssistChip(
                onClick = callbacks.openNewContext,
                label = { Text(stringResource(R.string.new_context_chip)) },
                enabled = enabled,
                modifier = Modifier.testTag(InboxTags.NEW_CONTEXT),
            )
        }
        state.newContext?.let { dialog ->
            NewContextDialog(dialog, callbacks.editNewContext, callbacks.confirmNewContext, callbacks.dismissNewContext)
        }
        ProjectRow(state, callbacks)
        Chip(stringResource(R.string.tasks_high_prio), c.highPrio, enabled, InboxTags.HIGH_PRIO) { callbacks.setHighPrio(!c.highPrio) }
    }
}

/** "None", the active projects and "+ New project…" (with its name field); exactly one is selected. */
@Composable
private fun ProjectRow(
    state: InboxUiState,
    callbacks: InboxCallbacks,
) {
    val enabled = state.actionsEnabled
    val c = state.clarification
    val creating = c.newProject != null
    ChipRow(stringResource(R.string.inbox_project)) {
        Chip(stringResource(R.string.inbox_project_none), !creating && c.projectId == null, enabled, InboxTags.PROJECT_NONE) {
            callbacks.selectProject(null)
        }
        state.projects.forEach { project ->
            Chip(project.title, !creating && c.projectId == project.id, enabled, InboxTags.project(project.id)) {
                callbacks.selectProject(project.id)
            }
        }
        Chip(stringResource(R.string.inbox_project_new), creating, enabled, InboxTags.PROJECT_NEW) { callbacks.selectNewProject() }
    }
    if (creating) {
        OutlinedTextField(
            value = c.newProject.orEmpty(),
            onValueChange = callbacks.setNewProjectName,
            label = { Text(stringResource(R.string.inbox_project_new_hint)) },
            singleLine = true,
            enabled = enabled,
            isError = c.projectIncomplete,
            modifier = Modifier.fillMaxWidth().testTag(InboxTags.PROJECT_NAME),
        )
    }
}

@Composable
private fun ChipRow(
    label: String,
    chips: @Composable () -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String? = null,
    onClick: () -> Unit,
) {
    val modifier = tag?.let { Modifier.testTag(it) } ?: Modifier
    FilterChip(selected = selected, onClick = onClick, enabled = enabled, label = { Text(label) }, modifier = modifier)
}

private val ACTION_GROUPS =
    listOf(
        R.string.inbox_group_act to listOf(InboxActionKind.DONE, InboxActionKind.NEXT),
        R.string.inbox_group_defer to
            listOf(
                InboxActionKind.WAITING,
                InboxActionKind.SCHEDULE,
                InboxActionKind.CALENDAR,
                InboxActionKind.TICKLER,
                InboxActionKind.SOMEDAY,
            ),
        R.string.inbox_group_drop to listOf(InboxActionKind.REFERENCE, InboxActionKind.TRASH),
    )

@Composable
private fun Actions(
    enabledFor: (InboxActionKind) -> Boolean,
    onChoose: (InboxActionKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ACTION_GROUPS.forEach { (group, kinds) ->
            Column {
                Text(
                    stringResource(group),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { kind ->
                        val modifier = Modifier.testTag(InboxTags.action(kind))
                        val enabled = enabledFor(kind)
                        val label = @Composable { Text(stringResource(kind.label())) }
                        when (kind) {
                            InboxActionKind.DONE, InboxActionKind.NEXT ->
                                Button(
                                    onClick = { onChoose(kind) },
                                    enabled = enabled,
                                    modifier = modifier,
                                ) { label() }
                            InboxActionKind.TRASH ->
                                OutlinedButton(
                                    onClick = { onChoose(kind) },
                                    enabled = enabled,
                                    modifier = modifier,
                                ) { label() }
                            else -> FilledTonalButton(onClick = { onChoose(kind) }, enabled = enabled, modifier = modifier) { label() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptPanel(
    prompt: InboxPrompt,
    state: InboxUiState,
    update: ((InboxPrompt) -> InboxPrompt) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (prompt.kind) {
            InboxActionKind.WAITING -> {
                Text(stringResource(R.string.inbox_prompt_waiting), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = prompt.text,
                    onValueChange = { text -> update { it.copy(text = text) } },
                    label = { Text(stringResource(R.string.inbox_prompt_waiting_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(InboxTags.PROMPT_TEXT),
                )
            }
            InboxActionKind.SCHEDULE, InboxActionKind.TICKLER -> DatePrompt(prompt, state.today, update)
            else -> Unit
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onConfirm,
                enabled = state.enabled(prompt.kind) && prompt.isValid(state.today),
                modifier = Modifier.testTag(InboxTags.PROMPT_CONFIRM),
            ) { Text(stringResource(prompt.kind.confirmLabel())) }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.inbox_cancel)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePrompt(
    prompt: InboxPrompt,
    today: LocalDate,
    update: ((InboxPrompt) -> InboxPrompt) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val title = if (prompt.kind == InboxActionKind.SCHEDULE) R.string.inbox_prompt_schedule else R.string.inbox_prompt_tickler
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    Text(
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).format(prompt.date),
        style = MaterialTheme.typography.headlineSmall,
    )
    if (prompt.kind == InboxActionKind.TICKLER) {
        Text(
            stringResource(R.string.inbox_prompt_tickler_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            R.string.inbox_date_tomorrow to today.plusDays(1),
            R.string.inbox_date_week to today.plusWeeks(1),
            R.string.inbox_date_month to today.plusMonths(1),
        ).forEach { (label, date) ->
            Chip(stringResource(label), prompt.date == date, true) { update { it.copy(date = date) } }
        }
        Chip(stringResource(R.string.inbox_date_pick), false, true) { picking = true }
    }
    if (!prompt.isValid(today)) {
        Text(
            stringResource(R.string.inbox_prompt_tickler_future),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (picking) {
        // The picker works in UTC midnights.
        val pickerState =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    prompt.date
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli(),
            )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        update { it.copy(date = date) }
                    }
                    picking = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.inbox_cancel)) } },
        ) { DatePicker(pickerState) }
    }
    Spacer(Modifier.height(4.dp))
}

private fun Energy.label() =
    when (this) {
        Energy.LOW -> R.string.inbox_energy_low
        Energy.MEDIUM -> R.string.inbox_energy_medium
        Energy.HIGH -> R.string.inbox_energy_high
    }

private fun Creativity.label() =
    when (this) {
        Creativity.ROUTINE -> R.string.inbox_creativity_routine
        Creativity.MIXED -> R.string.inbox_creativity_mixed
        Creativity.CREATIVE -> R.string.inbox_creativity_creative
    }

private fun InboxActionKind.label() =
    when (this) {
        InboxActionKind.DONE -> R.string.inbox_action_done
        InboxActionKind.NEXT -> R.string.inbox_action_next
        InboxActionKind.WAITING -> R.string.inbox_action_waiting
        InboxActionKind.SCHEDULE -> R.string.inbox_action_schedule
        InboxActionKind.TICKLER -> R.string.inbox_action_tickler
        InboxActionKind.SOMEDAY -> R.string.inbox_action_someday
        InboxActionKind.TRASH -> R.string.inbox_action_trash
        InboxActionKind.CALENDAR -> R.string.inbox_action_calendar
        InboxActionKind.REFERENCE -> R.string.inbox_action_reference
    }

private fun InboxActionKind.confirmLabel() =
    when (this) {
        InboxActionKind.WAITING -> R.string.inbox_confirm_waiting
        InboxActionKind.SCHEDULE -> R.string.inbox_confirm_schedule
        InboxActionKind.TICKLER -> R.string.inbox_confirm_tickler
        else -> error("$this needs no prompt")
    }
