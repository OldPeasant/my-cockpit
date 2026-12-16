package ch.sonensei.cockpit.gtd.data

import android.database.sqlite.SQLiteException
import ch.sonensei.cockpit.core.network.generated.apis.ProjectsApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi.DueListTasks
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi.ListListTasks
import ch.sonensei.cockpit.core.network.generated.models.CreateContextRequest
import ch.sonensei.cockpit.core.network.generated.models.TaskResponse
import ch.sonensei.cockpit.gtd.task.problem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.time.Clock
import java.time.DateTimeException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Observes the cached view as [Cached] values and, while observed, reloads it with [refresh] whenever [triggers] fire.
 * The cache is the single source: a reload replaces it, and the screen sees the new rows from Room. Every replace and
 * the logout clear write the view's [meta] row, so on each [meta] change the rows and their refresh time are [read]
 * again together. A failed reload changes no row, so its outcome comes from the [connectivity]'s failure of [key].
 */
private fun <E, T> cachedView(
    key: String,
    meta: Flow<CacheMetaEntity?>,
    read: suspend () -> CachedRows<E>,
    connectivity: GtdConnectivity,
    triggers: Flow<Unit>,
    refresh: suspend () -> RefreshResult,
    toDomain: (E) -> T,
): Flow<Cached<List<T>>> =
    channelFlow {
        launch { triggers.conflate().collect { refresh() } }
        combine(meta.map { read() }, connectivity.offline, connectivity.failure(key)) { cached, offline, failure ->
            Cached(cached.rows.map(toDomain), offline, cached.meta?.let { Instant.ofEpochMilli(it.refreshedAtEpochMs) }, failure)
        }.collect { send(it) }
    }

/** Tasks of the cached views (Inbox, Next, Today). */
@Singleton
class TaskRepository internal constructor(
    private val api: TasksApi,
    private val dao: GtdCacheDao,
    private val connectivity: GtdConnectivity,
    private val triggers: GtdRefreshTriggers,
    private val clock: Clock,
) {
    @Inject
    constructor(
        api: TasksApi,
        dao: GtdCacheDao,
        connectivity: GtdConnectivity,
        triggers: GtdRefreshTriggers,
    ) : this(api, dao, connectivity, triggers, Clock.systemUTC())

    /** The last loaded tasks of [view]; while collected, the view reloads on start and on task changes. */
    fun observe(view: TaskView): Flow<Cached<List<GtdTask>>> =
        cachedView(
            key = view.name,
            meta = dao.observeMeta(view.name),
            read = { dao.taskRows(view.name) },
            connectivity = connectivity,
            triggers = triggers.on(ChangeTypes.TASK),
            refresh = { refresh(view) },
            toDomain = CachedTaskEntity::toDomain,
        )

    /** Loads [view] from the server and, if that worked, replaces its cached copy. */
    suspend fun refresh(view: TaskView): RefreshResult =
        connectivity.refreshing(
            view.name,
            load = {
                when (view) {
                    TaskView.INBOX -> load(list = ListListTasks.INBOX)
                    TaskView.NEXT -> load(list = ListListTasks.NEXT)
                    TaskView.TODAY -> (load(due = DueListTasks.OVERDUE) + load(due = DueListTasks.TODAY)).distinctBy { it.id }
                }
            },
            store = { tasks -> dao.replaceTasks(view.name, tasks.mapIndexed { i, task -> task.toEntity(view, i) }, clock.millis()) },
        )

    private suspend fun load(
        list: ListListTasks? = null,
        due: DueListTasks? = null,
    ): List<TaskResponse> =
        allPages(
            page = { cursor -> api.listTasks(list = list, due = due, cursor = cursor, limit = PAGE_SIZE) },
            items = { it.items },
            nextCursor = { it.nextCursor },
        )
}

/** All projects (every status, ordered by title), for the Projects screen and for showing a task's project. */
@Singleton
class ProjectRepository internal constructor(
    private val api: ProjectsApi,
    private val dao: GtdCacheDao,
    private val connectivity: GtdConnectivity,
    private val triggers: GtdRefreshTriggers,
    private val clock: Clock,
) {
    @Inject
    constructor(
        api: ProjectsApi,
        dao: GtdCacheDao,
        connectivity: GtdConnectivity,
        triggers: GtdRefreshTriggers,
    ) : this(api, dao, connectivity, triggers, Clock.systemUTC())

    /** The last loaded projects; while collected, they reload on start and on project or task changes (stalled). */
    fun observe(): Flow<Cached<List<GtdProject>>> =
        cachedView(
            key = CacheMetaEntity.PROJECTS,
            meta = dao.observeMeta(CacheMetaEntity.PROJECTS),
            read = dao::projectRows,
            connectivity = connectivity,
            triggers = triggers.on(ChangeTypes.PROJECT, ChangeTypes.TASK),
            refresh = ::refresh,
            toDomain = CachedProjectEntity::toDomain,
        )

    suspend fun refresh(): RefreshResult =
        connectivity.refreshing(
            CacheMetaEntity.PROJECTS,
            load = {
                allPages(
                    page = { cursor -> api.listProjects(cursor = cursor, limit = PAGE_SIZE) },
                    items = { it.items },
                    nextCursor = { it.nextCursor },
                )
            },
            store = { projects -> dao.replaceProjects(projects.mapIndexed { i, project -> project.toEntity(i) }, clock.millis()) },
        )
}

/** All contexts in their order. */
@Singleton
class ContextRepository internal constructor(
    private val api: ProjectsApi,
    private val dao: GtdCacheDao,
    private val connectivity: GtdConnectivity,
    private val triggers: GtdRefreshTriggers,
    private val clock: Clock,
) {
    @Inject
    constructor(
        api: ProjectsApi,
        dao: GtdCacheDao,
        connectivity: GtdConnectivity,
        triggers: GtdRefreshTriggers,
    ) : this(api, dao, connectivity, triggers, Clock.systemUTC())

    /** The last loaded contexts; while collected, they reload on start and on context changes. */
    fun observe(): Flow<Cached<List<GtdContext>>> =
        cachedView(
            key = CacheMetaEntity.CONTEXTS,
            meta = dao.observeMeta(CacheMetaEntity.CONTEXTS),
            read = dao::contextRows,
            connectivity = connectivity,
            triggers = triggers.on(ChangeTypes.CONTEXT),
            refresh = ::refresh,
            toDomain = CachedContextEntity::toDomain,
        )

    suspend fun refresh(): RefreshResult =
        connectivity.refreshing(
            CacheMetaEntity.CONTEXTS,
            load = { body(api.listContexts()).items },
            store = { contexts -> dao.replaceContexts(contexts.mapIndexed { i, context -> context.toEntity(i) }, clock.millis()) },
        )

    /**
     * "New context…" of the Android pickers (SPEC.md §9.2): creates the context [name] (trimmed, kept as typed, so a
     * leading `@` is stored like the web stores it) unless one of [known] already has that name. Names match regardless
     * of case and of a leading `@`, like capture's `@name`. The server's 409 (a duplicate it knows) reloads the contexts
     * and answers with the existing one, so no duplicate is ever created. A created context reloads the cached list, so
     * every screen shows it.
     */
    suspend fun create(
        name: String,
        known: List<GtdContext>,
    ): ContextCreation {
        val trimmed = name.trim()
        if (contextKey(trimmed).isEmpty()) return ContextCreation.Blank
        known.firstOrNull { contextKey(it.name) == contextKey(trimmed) }?.let { return ContextCreation.Existing(it) }
        // Like a refresh, an unreadable answer or a cache failure is a failure the dialog shows, never a crash.
        return try {
            send(trimmed)
        } catch (_: IOException) {
            ContextCreation.Offline
        } catch (_: SerializationException) {
            ContextCreation.Failed(null)
        } catch (_: IllegalArgumentException) {
            ContextCreation.Failed(null)
        } catch (_: DateTimeException) {
            ContextCreation.Failed(null)
        } catch (_: SQLiteException) {
            ContextCreation.Failed(null)
        }
    }

    private suspend fun send(name: String): ContextCreation {
        val response = api.createContext(CreateContextRequest(name = name))
        val created = response.body()
        if (response.isSuccessful && created != null) {
            refresh()
            return ContextCreation.Created(created.toEntity(0).toDomain())
        }
        return when {
            response.code() == HTTP_CONFLICT -> {
                refresh()
                cachedByName(name)?.let { ContextCreation.Existing(it) } ?: ContextCreation.Failed(response.code())
            }
            response.code() >= HTTP_SERVER_ERROR -> ContextCreation.Offline
            else ->
                ContextCreation.Failed(
                    response.code(),
                    problem(response.errorBody()?.string())?.let { it.fields.values.firstOrNull() ?: it.message },
                )
        }
    }

    private suspend fun cachedByName(name: String): GtdContext? =
        dao
            .contextRows()
            .rows
            .map(CachedContextEntity::toDomain)
            .firstOrNull { contextKey(it.name) == contextKey(name) }

    private companion object {
        const val HTTP_CONFLICT = 409
        const val HTTP_SERVER_ERROR = 500
    }
}

/** How a context name compares: trimmed, without a leading `@`, regardless of case. */
internal fun contextKey(name: String): String =
    name
        .trim()
        .removePrefix("@")
        .trim()
        .lowercase()

/** The outcome of [ContextRepository.create]. */
sealed interface ContextCreation {
    /** The name was blank (or only `@`): nothing was sent. */
    data object Blank : ContextCreation

    data class Created(
        val context: GtdContext,
    ) : ContextCreation

    /** A context with that name already existed (locally known or the server's 409): it is used instead. */
    data class Existing(
        val context: GtdContext,
    ) : ContextCreation

    /** The server could not be reached (or answered 5xx): nothing was created. */
    data object Offline : ContextCreation

    /**
     * The server refused the name (e.g. 400 for a name too long, with its Problem Details [message] when it sent one),
     * or its answer could not be read or stored (`status == null`).
     */
    data class Failed(
        val status: Int?,
        val message: String? = null,
    ) : ContextCreation
}
