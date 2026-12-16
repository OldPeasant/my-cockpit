package ch.sonensei.cockpit.gtd.task

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.gtd.data.ContextCreation
import ch.sonensei.cockpit.gtd.data.GtdContext

/**
 * The open "New context…" dialog of a context picker (task detail/create, Inbox processing): the typed [name], whether
 * the create runs ([busy]) and why the last try failed ([error], the name stays so the user can retry).
 */
data class NewContextState(
    val name: String = "",
    val busy: Boolean = false,
    val error: NewContextError? = null,
) {
    /** Confirm needs a name that is not blank (nor only `@`) and no create running. */
    val canConfirm: Boolean get() = !busy && name.trim().removePrefix("@").isNotBlank()
}

sealed interface NewContextError {
    data object Offline : NewContextError

    /** The server refused the name ([status], its validation [message] if any), or its answer was unreadable. */
    data class Failed(
        val status: Int?,
        val message: String? = null,
    ) : NewContextError
}

/** The context [ContextCreation] gives to select, or `null` when the dialog stays open (with [NewContextState.error]). */
internal fun ContextCreation.selected(): GtdContext? =
    when (this) {
        is ContextCreation.Created -> context
        is ContextCreation.Existing -> context
        else -> null
    }

/** The dialog state after a failed [ContextCreation]; the typed name stays. */
internal fun NewContextState.after(result: ContextCreation): NewContextState =
    copy(
        busy = false,
        error =
            when (result) {
                ContextCreation.Offline -> NewContextError.Offline
                is ContextCreation.Failed -> NewContextError.Failed(result.status, result.message)
                else -> null
            },
    )

/** [known] plus the [created] contexts the cached list does not have yet, so a new context shows at once. */
internal fun withCreated(
    known: List<GtdContext>,
    created: List<GtdContext>,
): List<GtdContext> {
    val ids = known.map { it.id }.toSet()
    return known + created.filter { it.id !in ids }
}

object NewContextTags {
    const val INPUT = "new-context-input"
    const val CONFIRM = "new-context-confirm"
    const val ERROR = "new-context-error"
}

/** Asks for the name of a new context (management such as rename, color or order stays on the web, SPEC.md §9.2). */
@Composable
fun NewContextDialog(
    state: NewContextState,
    onName: (String) -> Unit,
    confirm: () -> Unit,
    dismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) dismiss() },
        title = { Text(stringResource(R.string.new_context_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onName,
                    label = { Text(stringResource(R.string.new_context_label)) },
                    singleLine = true,
                    enabled = !state.busy,
                    isError = state.error != null,
                    modifier = Modifier.testTag(NewContextTags.INPUT),
                )
                state.error?.let { error ->
                    Text(
                        when (error) {
                            NewContextError.Offline -> stringResource(R.string.new_context_offline)
                            is NewContextError.Failed ->
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: error.status?.let { stringResource(R.string.new_context_failed, it) }
                                    ?: stringResource(R.string.new_context_failed_unknown)
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag(NewContextTags.ERROR),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = confirm,
                enabled = state.canConfirm,
                modifier = Modifier.testTag(NewContextTags.CONFIRM),
            ) { Text(stringResource(R.string.new_context_create)) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !state.busy) { Text(stringResource(R.string.new_context_cancel)) }
        },
    )
}
