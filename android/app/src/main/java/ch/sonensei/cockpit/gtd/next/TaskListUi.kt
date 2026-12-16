package ch.sonensei.cockpit.gtd.next

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.task.LocalTaskOpener
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Test tags shared by the Next and Today screens. */
object TaskListTags {
    const val OFFLINE = "tasks-offline"
    const val ERROR = "tasks-error"
    const val RETRY = "tasks-retry"

    fun row(id: UUID) = "task-row-$id"

    fun complete(id: UUID) = "task-complete-$id"

    /** The "New today" marker of a task released from Scheduled today. */
    fun newToday(id: UUID) = "task-new-today-$id"

    /** The title of the task's project in its details line. */
    fun project(id: UUID) = "task-project-$id"
}

/** The cached list is shown read-only while the server is unreachable (SPEC.md §9.3). */
@Composable
fun OfflineBanner(
    refreshedAt: Instant?,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.fillMaxWidth().testTag(TaskListTags.OFFLINE)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Spacer(Modifier.padding(start = 12.dp))
            val text =
                refreshedAt?.let {
                    val time = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).format(it.atZone(ZoneId.systemDefault()))
                    stringResource(R.string.tasks_offline, time)
                } ?: stringResource(R.string.tasks_offline_never)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The first load of the list failed although the server was reachable (SPEC.md §9.3): says so, with a retry. */
@Composable
fun LoadFailed(
    retry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.lists_error_failed), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        TextButton(onClick = retry, modifier = Modifier.testTag(TaskListTags.RETRY)) { Text(stringResource(R.string.lists_retry)) }
    }
}

/** A list the screen needs failed its first load while another one shows: [LoadFailed] as a banner above the list. */
@Composable
fun LoadFailedBanner(
    retry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp)) {
            Text(stringResource(R.string.lists_error_failed), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = retry, modifier = Modifier.align(Alignment.End).testTag(TaskListTags.RETRY)) {
                Text(stringResource(R.string.lists_retry))
            }
        }
    }
}

/**
 * One open task: a checkbox to complete it (disabled while [readOnly]), its title, its project (title from [projects],
 * none when the project is not cached) and what it needs; [newToday] shows the "New today" marker of a task released
 * from Scheduled today.
 */
@Composable
fun TaskRow(
    task: GtdTask,
    contexts: Map<UUID, GtdContext>,
    today: LocalDate,
    readOnly: Boolean,
    onComplete: (GtdTask) -> Unit,
    modifier: Modifier = Modifier,
    newToday: Boolean = false,
    projects: Map<UUID, String> = emptyMap(),
) {
    val project = task.projectId?.let { projects[it] }
    val details =
        listOfNotNull(
            task.contextIds
                .mapNotNull { contexts[it]?.name }
                .takeIf { it.isNotEmpty() }
                ?.joinToString(" "),
            task.timeEstimateMin?.let { stringResource(R.string.tasks_estimate, it) },
        ).joinToString("   ")
    val due = task.dueDate?.let { dueText(it, task.dueTime, today) }
    ListItem(
        modifier = modifier.testTag(TaskListTags.row(task.id)).opensTask(task),
        leadingContent = {
            val label = stringResource(R.string.tasks_complete, task.title)
            Checkbox(
                checked = false,
                onCheckedChange = { onComplete(task) },
                enabled = !readOnly,
                modifier = Modifier.testTag(TaskListTags.complete(task.id)).semantics { contentDescription = label },
            )
        },
        overlineContent =
            if (newToday) {
                {
                    val label = stringResource(R.string.next_new_today_description)
                    Text(
                        stringResource(R.string.next_new_today),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag(TaskListTags.newToday(task.id)).semantics { contentDescription = label },
                    )
                }
            } else {
                null
            },
        headlineContent = { TaskHeadline(task, today) { Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        supportingContent =
            if (details.isEmpty() && due == null && project == null) {
                null
            } else {
                {
                    Row {
                        due?.let { (text, late) ->
                            Text(
                                text,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                        }
                        // The project shrinks first (weight: measured after the rest), so contexts and estimate stay in view.
                        project?.let {
                            Text(
                                it,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .weight(1f, fill = false)
                                        .padding(end = if (details.isEmpty()) 0.dp else 12.dp)
                                        .testTag(TaskListTags.project(task.id)),
                            )
                        }
                        if (details.isNotEmpty()) Text(details, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
    )
}

/** Tapping the row (outside its checkbox and buttons) opens the task's detail screen, where the shell provides that. */
@Composable
fun Modifier.opensTask(task: GtdTask): Modifier {
    val opener = LocalTaskOpener.current ?: return this
    return clickable(onClickLabel = stringResource(R.string.task_detail_open)) { opener.open(task.id, task) }
}

/** "3 days overdue", "Due today 14:30", "Due Oct 24"; the flag says whether it is late. */
@Composable
private fun dueText(
    date: LocalDate,
    time: String?,
    today: LocalDate,
): Pair<String, Boolean> {
    val late = ChronoUnit.DAYS.between(date, today).toInt()
    val clock = time?.take(TIME_LENGTH)
    return when {
        late > 0 -> pluralStringResource(R.plurals.tasks_overdue, late, late) to true
        late == 0 && clock != null -> stringResource(R.string.tasks_due_today_at, clock) to false
        late == 0 -> stringResource(R.string.tasks_due_today) to false
        else -> stringResource(R.string.tasks_due_on, DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)) to false
    }
}

private const val TIME_LENGTH = 5

/** Shows [snackbar] on [host]: the undo offer after a completion, or why an action failed. */
@Composable
fun CompletionSnackbarEffect(
    snackbar: CompletionSnackbar?,
    host: SnackbarHostState,
    onUndo: (CompletionSnackbar.Undo) -> Unit,
    onDismiss: (CompletionSnackbar) -> Unit,
) {
    val resources = LocalResources.current
    LaunchedEffect(snackbar) {
        if (snackbar == null) return@LaunchedEffect
        val result =
            when (snackbar) {
                is CompletionSnackbar.Undo ->
                    host.showSnackbar(
                        message = resources.getString(R.string.tasks_completed, snackbar.completion.title),
                        actionLabel = resources.getString(R.string.tasks_undo),
                        duration = SnackbarDuration.Long,
                    )
                is CompletionSnackbar.Failed ->
                    host.showSnackbar(
                        message =
                            resources.getString(
                                when (snackbar.message) {
                                    CompletionMessage.OFFLINE -> R.string.tasks_message_offline
                                    CompletionMessage.CONFLICT -> R.string.tasks_message_conflict
                                    CompletionMessage.FAILED -> R.string.tasks_message_failed
                                },
                            ),
                        duration = SnackbarDuration.Short,
                    )
            }
        if (result == SnackbarResult.ActionPerformed && snackbar is CompletionSnackbar.Undo) onUndo(snackbar) else onDismiss(snackbar)
    }
}
