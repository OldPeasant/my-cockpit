package ch.sonensei.cockpit.gtd.task

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.LocalFabClearance
import dagger.hilt.internal.GeneratedComponentManagerHolder

object TaskCreateTags {
    const val FAB = "task-create-fab"
    const val DIALOG = "task-create-dialog"
}

/** The "Add" button's content description per list ("Add next action", ...). */
@StringRes
fun addToListLabel(list: TaskList): Int =
    when (list) {
        TaskList.WAITING -> R.string.task_create_add_waiting
        TaskList.SCHEDULED -> R.string.task_create_add_scheduled
        TaskList.SOMEDAY -> R.string.task_create_add_someday
        else -> R.string.task_create_add_next
    }

/** The extra space the "Add" button takes above the shell's capture FAB: its 56 dp height plus 16 dp spacing. */
private val AddFabClearance = 72.dp

/**
 * A list screen with an "Add" FAB (SPEC.md §5.3 "Add directly to a list") stacked above the shell's capture button.
 * The [content] gets the clearance of both buttons ([LocalFabClearance]), so neither hides its last row or snackbar.
 * [onAdd] is the button's action; [form] shows the create form while it is open.
 */
@Composable
fun AddToListFrame(
    list: TaskList,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val below = LocalFabClearance.current
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFabClearance provides below + AddFabClearance) { content() }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = below + 16.dp).testTag(TaskCreateTags.FAB),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = stringResource(addToListLabel(list)))
        }
    }
}

/**
 * [AddToListFrame] whose button opens the task form ([TaskDetailContent], the edit form of the detail screen) in
 * create mode with [list] preset, full screen above the list. Outside a Hilt activity (screen tests) the button does
 * nothing.
 */
@Composable
fun AddToList(
    list: TaskList,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Each opening gets a fresh view model (a new form and a new task id); a configuration change keeps the open one.
    var opened by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableIntStateOf(0) }
    val hilt = LocalActivity.current is GeneratedComponentManagerHolder
    AddToListFrame(list, onAdd = {
        if (hilt) {
            opened += 1
            open = opened
        }
    }, modifier, content)
    if (open > 0) TaskCreateDialog(list, key = "task-create-${list.name}-$open", close = { open = 0 })
}

@Composable
private fun TaskCreateDialog(
    list: TaskList,
    key: String,
    close: () -> Unit,
) {
    val viewModel: TaskDetailViewModel = hiltViewModel(key = key)
    // Back is ignored while a save is in flight: the request may already be committed (Cancel is disabled then, too).
    val dismiss = { if (!viewModel.uiState.value.busy) close() }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().testTag(TaskCreateTags.DIALOG), color = MaterialTheme.colorScheme.surface) {
            // The dialog draws edge to edge: keep the form clear of the status bar, cutout, navigation bar and keyboard.
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                TaskCreateRoute(list, close, viewModel = viewModel)
            }
        }
    }
}

/** The create form for a new task on [list]; [close] leaves it (Cancel, Back, or after saving). */
@Composable
fun TaskCreateRoute(
    list: TaskList,
    close: () -> Unit,
    viewModel: TaskDetailViewModel,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(list) { viewModel.create(list) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TaskDetailContent(state, TaskDetailCallbacks.of(viewModel).copy(close = close), modifier)
}
