package ch.sonensei.cockpit.calendar.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.UUID

/**
 * The event [id] in the calendar's event editor, opened outside the calendar views (search, a linked-items panel, a
 * contact's events): the same form, links, invitation answer and delete. [onClose] leaves it once the editor closes
 * (back, cancel, a save or a delete), back to the screen it was opened from.
 */
@Composable
fun EventEditorRoute(
    id: UUID,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    // Keyed by the event: an event opened from the links panel of another one gets an editor of its own.
    editor: EventEditorViewModel = hiltViewModel(key = "event-editor:$id"),
) {
    val state by editor.uiState.collectAsStateWithLifecycle()
    var started by rememberSaveable(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (!started) {
            started = true
            editor.open(id)
        }
    }
    when {
        state.open -> EventEditorContent(state = state, callbacks = EventEditorCallbacks.of(editor), modifier = modifier)
        started -> LaunchedEffect(Unit) { onClose() }
    }
}
