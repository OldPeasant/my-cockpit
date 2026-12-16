package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.core.network.generated.models.ConvertToEventRequest
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.task.ConvertedItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.util.UUID

/** What processing does with an inbox item (SPEC.md §5.3). */
sealed interface InboxAction {
    /** Do it now (< 2 min): the item is done. */
    data object Done : InboxAction

    data object Next : InboxAction

    data object Someday : InboxAction

    data class Waiting(
        val forText: String?,
    ) : InboxAction

    data class Schedule(
        val date: LocalDate,
    ) : InboxAction

    /** Hides the item in the Inbox until [date]. */
    data class Tickler(
        val date: LocalDate,
    ) : InboxAction

    data object Trash : InboxAction

    /** Not actionable but worth keeping: the item becomes a note (and leaves for the Trash). */
    data object ToReference : InboxAction

    /** The item happens at a fixed time: it becomes the event of [request] (and leaves for the Trash). */
    data class ToCalendar(
        val request: ConvertToEventRequest,
    ) : InboxAction
}

/** The attributes set inline while processing an item, before its action. */
data class Clarification(
    val energy: Energy? = null,
    val creativity: Creativity? = null,
    val timeEstimateMin: Int? = null,
    val contextIds: List<UUID> = emptyList(),
    /** The chosen project; `null` is "None" (or "+ New project…" while [newProject] is set). */
    val projectId: UUID? = null,
    /** The title typed for "+ New project…"; `null` while an existing project or "None" is chosen. */
    val newProject: String? = null,
    /** The high prio flag (SPEC.md §5.2). */
    val highPrio: Boolean = false,
) {
    /** "+ New project…" is chosen but has no name yet: the actions that use the project cannot run. */
    val projectIncomplete: Boolean get() = newProject != null && newProject.isBlank()

    /** The PATCH that turns [before] into this: only the changed fields, `null` clears one; `null` if nothing changed. */
    fun patchFrom(before: Clarification): JsonObject? {
        val patch = mutableMapOf<String, JsonElement>()
        if (energy != before.energy) patch["energy"] = energy?.let { JsonPrimitive(it.name) } ?: JsonNull
        if (creativity != before.creativity) patch["creativity"] = creativity?.let { JsonPrimitive(it.name) } ?: JsonNull
        if (timeEstimateMin != before.timeEstimateMin) patch["timeEstimateMin"] = timeEstimateMin?.let(::JsonPrimitive) ?: JsonNull
        val contextsChanged = contextIds.toSet() != before.contextIds.toSet()
        if (contextsChanged) patch["contextIds"] = JsonArray(contextIds.map { JsonPrimitive(it.toString()) })
        if (projectId != before.projectId) patch["projectId"] = projectId?.let { JsonPrimitive(it.toString()) } ?: JsonNull
        if (highPrio != before.highPrio) patch["highPrio"] = JsonPrimitive(highPrio)
        return if (patch.isEmpty()) null else JsonObject(patch)
    }

    companion object {
        fun of(task: GtdTask) =
            Clarification(task.energy, task.creativity, task.timeEstimateMin, task.contextIds, task.projectId, highPrio = task.highPrio)
    }
}

/** The outcome of processing an item. */
sealed interface ProcessResult {
    data object Processed : ProcessResult

    /** The item became [item] (a note or an event). */
    data class Converted(
        val item: ConvertedItem,
    ) : ProcessResult

    /** The server could not be reached; nothing more was changed. */
    data object Offline : ProcessResult

    /** The item was changed elsewhere (or is gone) since it was loaded; the Inbox is reloaded. */
    data object Conflict : ProcessResult

    data class Rejected(
        val status: Int?,
    ) : ProcessResult
}

/** The button that runs [this]. */
fun InboxAction.kind(): InboxActionKind =
    when (this) {
        InboxAction.Done -> InboxActionKind.DONE
        InboxAction.Next -> InboxActionKind.NEXT
        InboxAction.Someday -> InboxActionKind.SOMEDAY
        is InboxAction.Waiting -> InboxActionKind.WAITING
        is InboxAction.Schedule -> InboxActionKind.SCHEDULE
        is InboxAction.Tickler -> InboxActionKind.TICKLER
        InboxAction.Trash -> InboxActionKind.TRASH
        InboxAction.ToReference -> InboxActionKind.REFERENCE
        is InboxAction.ToCalendar -> InboxActionKind.CALENDAR
    }

/**
 * Whether [this] keeps the item open in a list where high prio is allowed ("Next", "Waiting", "Schedule"): only then is
 * the flag saved and the "more than 3" hint shown. "Someday" and "Tickler" clear the flag on the server (SPEC.md §5.2).
 */
fun InboxAction.keepsHighPrio(): Boolean = this == InboxAction.Next || this is InboxAction.Waiting || this is InboxAction.Schedule

/** Whether [this] files the item under the chosen project: the same set as [InboxActionKind.usesProject]. */
fun InboxAction.usesProject(): Boolean = kind().usesProject()

/** The estimates offered inline, in minutes (as on the web). */
val ESTIMATE_OPTIONS = listOf(5, 15, 30, 60, 120)
