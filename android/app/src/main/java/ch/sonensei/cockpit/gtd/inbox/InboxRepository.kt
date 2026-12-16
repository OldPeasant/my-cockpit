package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.core.network.generated.apis.ProjectsApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi
import ch.sonensei.cockpit.core.network.generated.models.CreateProjectRequest
import ch.sonensei.cockpit.core.network.generated.models.MoveTaskRequest
import ch.sonensei.cockpit.core.network.generated.models.NextStepRequest
import ch.sonensei.cockpit.core.network.generated.models.TaskResponse
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdConnectivity
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.HttpFailure
import ch.sonensei.cockpit.gtd.data.RefreshResult
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.data.body
import ch.sonensei.cockpit.gtd.task.ConvertedItem
import ch.sonensei.cockpit.gtd.task.TargetCalendar
import ch.sonensei.cockpit.gtd.task.TaskConverter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.Path
import java.io.IOException
import java.time.DateTimeException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * `PATCH /tasks/{id}` with a hand-built body. The generated client sends every field of `TaskPatchRequest`, and a
 * `null` there clears the field, so a patch of the energy alone would also clear the due date, notes and recurrence.
 */
interface InboxTaskPatchApi {
    @PATCH("api/v1/tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: UUID,
        @Body patch: JsonObject,
        @Header("If-Match") ifMatch: String,
    ): Response<TaskResponse>
}

@Module
@InstallIn(SingletonComponent::class)
object InboxModule {
    @Provides
    fun taskPatchApi(retrofit: Retrofit): InboxTaskPatchApi = retrofit.create(InboxTaskPatchApi::class.java)
}

/** Processes inbox items on the server (SPEC.md §5.3), then reloads the cached Inbox. */
@Singleton
class InboxRepository
    @Inject
    constructor(
        private val tasksApi: TasksApi,
        private val patchApi: InboxTaskPatchApi,
        private val projectsApi: ProjectsApi,
        private val tasks: TaskRepository,
        private val connectivity: GtdConnectivity,
        private val converter: TaskConverter,
    ) {
        /**
         * Items whose clarification was saved but whose action then failed, with the server's answer: a retry patches
         * (and moves) that version instead of the older cached one, which the server would refuse as stale.
         */
        private val clarified = ConcurrentHashMap<UUID, TaskResponse>()

        /**
         * Projects created by "+ New project…" for an item whose move then failed, with their title: a retry with the same
         * title uses them instead of creating a second one. Dropped once the item is processed or moved elsewhere.
         */
        private val createdProjects = ConcurrentHashMap<UUID, CreatedProject>()

        private data class CreatedProject(
            val title: String,
            val id: UUID,
        )

        /**
         * Saves [clarification] (if it changed) and runs [action] on [task]. Trashing and converting save nothing: the
         * attributes of a task that goes to the Trash do not matter. On success the Inbox is reloaded, so the item
         * leaves the cached list.
         */
        suspend fun process(
            task: GtdTask,
            clarification: Clarification,
            action: InboxAction,
        ): ProcessResult {
            var converted: ConvertedItem? = null
            val result =
                connectivity.refreshing {
                    val chosen =
                        clarification
                            .takeUnless { action.trashes() }
                            ?.let { withProject(task, it, action) }
                            ?.let { if (action.keepsHighPrio()) it else it.copy(highPrio = savedHighPrio(task)) }
                    converted = apply(task, clarify(task, chosen), action)
                    if (action == InboxAction.Next) chosen?.projectId?.let { makeNextStepIfStalled(it, task.id) }
                }
            if (result == RefreshResult.Refreshed) {
                clarified.remove(task.id)
                createdProjects.remove(task.id)
            }
            // A conflict means the cached item is outdated: reloading shows its current state.
            if (result != RefreshResult.Offline) tasks.refresh(TaskView.INBOX)
            return when (result) {
                RefreshResult.Refreshed -> converted?.let(ProcessResult::Converted) ?: ProcessResult.Processed
                RefreshResult.Offline -> ProcessResult.Offline
                is RefreshResult.Failed -> if (result.status in CONFLICTS) ProcessResult.Conflict else ProcessResult.Rejected(result.status)
            }
        }

        /**
         * The project [action] files the item under: the chosen one, or "+ New project…" created now (a retry with the
         * same title reuses the project created by the failed attempt). Actions that do not use the project keep the
         * item's current one.
         */
        private suspend fun withProject(
            task: GtdTask,
            clarification: Clarification,
            action: InboxAction,
        ): Clarification {
            if (!action.usesProject()) {
                val saved = clarified[task.id]?.takeIf { it.version > task.version }
                val current = if (saved != null) saved.projectId else task.projectId
                return clarification.copy(projectId = current, newProject = null)
            }
            val title = clarification.newProject?.trim() ?: return clarification.also { createdProjects.remove(task.id) }
            val projectId =
                createdProjects[task.id]?.takeIf { it.title == title }?.id
                    ?: body(projectsApi.createProject(CreateProjectRequest(title)))
                        .id
                        .also { createdProjects[task.id] = CreatedProject(title, it) }
            return clarification.copy(projectId = projectId, newProject = null)
        }

        /** The flag as last saved: an action that clears it on the server ("Someday", "Tickler") does not send it. */
        private fun savedHighPrio(task: GtdTask): Boolean =
            clarified[task.id]?.takeIf { it.version > task.version }?.let { it.highPrio == true } ?: task.highPrio

        /** Saves the changed attributes (none for `null`); returns the task's version afterwards. */
        private suspend fun clarify(
            task: GtdTask,
            clarification: Clarification?,
        ): Long {
            val saved = clarified[task.id]?.takeIf { it.version > task.version }
            val before = saved?.clarification() ?: Clarification.of(task)
            val version = saved?.version ?: task.version
            val patch = clarification?.patchFrom(before) ?: return version
            val updated = body(patchApi.updateTask(task.id, patch, etag(version)))
            clarified[task.id] = updated
            return updated.version
        }

        /** The calendars "To calendar" offers; `null` when they cannot be loaded. */
        suspend fun calendars(): List<TargetCalendar>? =
            try {
                converter.calendars()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        /** Runs [action] on version [version] of [task]; returns the note or event a conversion made. */
        private suspend fun apply(
            task: GtdTask,
            version: Long,
            action: InboxAction,
        ): ConvertedItem? {
            val id = task.id
            val ifMatch = etag(version)

            suspend fun move(request: MoveTaskRequest) = body(tasksApi.moveTask(id, request, ifMatch))
            when (action) {
                InboxAction.Done -> body(tasksApi.completeTask(id, ifMatch))
                InboxAction.Next -> move(MoveTaskRequest(MoveTaskRequest.List.NEXT))
                InboxAction.Someday -> move(MoveTaskRequest(MoveTaskRequest.List.SOMEDAY))
                is InboxAction.Waiting ->
                    move(MoveTaskRequest(MoveTaskRequest.List.WAITING, waitingForText = action.forText?.trim()?.ifEmpty { null }))
                is InboxAction.Schedule -> move(MoveTaskRequest(MoveTaskRequest.List.SCHEDULED, scheduledDate = action.date))
                is InboxAction.Tickler -> move(MoveTaskRequest(MoveTaskRequest.List.INBOX, ticklerDate = action.date))
                InboxAction.Trash -> succeeded(tasksApi.deleteTask(id, ifMatch))
                InboxAction.ToReference -> return converter.toNote(task.copy(version = version))
                is InboxAction.ToCalendar -> return converter.toEvent(task.copy(version = version), action.request)
            }
            return null
        }

        /**
         * A project without a next step (e.g. a new one) gets the item as its next step. The item has moved even when
         * this fails (no connection, an error status or an unreadable answer): the project then stays stalled, which the
         * Projects screen shows.
         */
        private suspend fun makeNextStepIfStalled(
            projectId: UUID,
            taskId: UUID,
        ) {
            try {
                val project = body(projectsApi.getProject(projectId))
                if (project.stalled) body(projectsApi.setProjectNextStep(projectId, NextStepRequest(taskId), etag(project.version)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
            } catch (_: HttpFailure) {
            } catch (_: SerializationException) {
            } catch (_: IllegalArgumentException) {
            } catch (_: DateTimeException) {
            }
        }

        private companion object {
            /** Not found (trashed elsewhere), conflict, precondition failed (changed elsewhere). */
            val CONFLICTS = setOf(404, 409, 412)
        }
    }

/** Whether [this] sends the item to the Trash, so its clarification is not worth saving. */
private fun InboxAction.trashes() = this == InboxAction.Trash || this == InboxAction.ToReference || this is InboxAction.ToCalendar

/** The `If-Match` value of [version] (the server's strong ETag). */
private fun etag(version: Long) = "\"$version\""

/** Like [body], for answers without a body (`204 No Content`). */
private fun succeeded(response: Response<*>) {
    if (!response.isSuccessful) throw HttpFailure(response.code())
}

private fun TaskResponse.clarification() =
    Clarification(
        energy = energy?.let { Energy.valueOf(it.name) },
        creativity = creativity?.let { Creativity.valueOf(it.name) },
        timeEstimateMin = timeEstimateMin,
        contextIds = contextIds,
        projectId = projectId,
        highPrio = highPrio == true,
    )
