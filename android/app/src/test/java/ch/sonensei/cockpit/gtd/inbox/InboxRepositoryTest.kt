package ch.sonensei.cockpit.gtd.inbox

import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.core.network.generated.apis.CalendarsApi
import ch.sonensei.cockpit.core.network.generated.apis.ProjectsApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi
import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdHarness
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.PROJECTS
import ch.sonensei.cockpit.gtd.data.RoutingDispatcher
import ch.sonensei.cockpit.gtd.data.TASKS
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.json
import ch.sonensei.cockpit.gtd.data.projectJson
import ch.sonensei.cockpit.gtd.data.status
import ch.sonensei.cockpit.gtd.data.taskJson
import ch.sonensei.cockpit.gtd.data.taskPage
import ch.sonensei.cockpit.gtd.data.uuid
import ch.sonensei.cockpit.gtd.task.TaskConverter
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

/** Each processing action against a fake server: the calls it makes, their If-Match, and what it reports. */
@RunWith(AndroidJUnit4::class)
class InboxRepositoryTest {
    private val dispatcher = RoutingDispatcher()
    private val server = MockWebServer().apply { this.dispatcher = this@InboxRepositoryTest.dispatcher }
    private lateinit var gtd: GtdHarness
    private lateinit var retrofit: Retrofit
    private lateinit var inbox: InboxRepository

    private val id = UUID.fromString(uuid(1))
    private val path = "$TASKS/$id"
    private val task = GtdTask(id = id, title = "Call the plumber", list = TaskList.INBOX, position = 1, version = 3)

    @Before
    fun setUp() {
        server.start()
        gtd = GtdHarness(server, dispatcher)
        retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(Serializer.kotlinxSerializationJson.asConverterFactory("application/json".toMediaType()))
                .build()
        inbox =
            InboxRepository(
                retrofit.create(TasksApi::class.java),
                retrofit.create(InboxTaskPatchApi::class.java),
                retrofit.create(ProjectsApi::class.java),
                gtd.tasks,
                gtd.connectivity,
                TaskConverter(retrofit.create(TasksApi::class.java), retrofit.create(CalendarsApi::class.java)),
            )
        // The reload after an action.
        repeat(3) { dispatcher.enqueue("$TASKS|INBOX", json(taskPage())) }
    }

    @After
    fun tearDown() {
        gtd.close()
        server.close()
    }

    private fun taskAnswer(
        version: Int = 4,
        list: String = "NEXT",
        project: Int? = null,
    ) = json(
        taskJson(1, "Call the plumber", list, extra = project?.let { ""","projectId":"${uuid(it)}"""" } ?: "")
            .replace("\"version\":1", "\"version\":$version"),
    )

    private fun stalled(n: Int) = json(projectJson(n, "Kitchen").replace("\"stalled\":false", "\"stalled\":true"))

    private fun creates() = calls().filter { it.method == "POST" && it.url.encodedPath == PROJECTS }

    private fun moves() = calls().filter { it.url.encodedPath == "$path/move" }

    private fun patches() = calls().filter { it.method == "PATCH" }

    private val kitchen = UUID.fromString(uuid(50))

    private fun calls(): List<RecordedRequest> = dispatcher.requests.filter { it.url.encodedPath != "/api/v1/events" }

    private fun call(
        method: String,
        path: String,
    ): RecordedRequest = calls().single { it.method == method && it.url.encodedPath == path }

    private fun RecordedRequest.json(): JsonObject = Json.parseToJsonElement(body!!.utf8()).jsonObject

    private fun process(
        action: InboxAction,
        clarification: Clarification = Clarification.of(task),
    ) = runBlocking { inbox.process(task, clarification, action) }

    /** [action] for the item already filed under [project] (captured with `#project`), the project left as it is. */
    private fun processIn(
        project: UUID,
        action: InboxAction = InboxAction.Next,
    ): ProcessResult {
        val inProject = task.copy(projectId = project)
        return runBlocking { inbox.process(inProject, Clarification.of(inProject), action) }
    }

    @Test
    fun `do it completes the task and reloads the inbox`() {
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))

        assertEquals(ProcessResult.Processed, process(InboxAction.Done))

        assertEquals("\"3\"", call("POST", "$path/complete").headers["If-Match"])
        assertTrue(calls().any { it.url.queryParameter("list") == "INBOX" })
    }

    @Test
    fun `next, someday, waiting, schedule and tickler move the task`() {
        val cases =
            listOf(
                InboxAction.Next to """{"list":"NEXT"}""",
                InboxAction.Someday to """{"list":"SOMEDAY"}""",
                InboxAction.Waiting(" Alex ") to """{"list":"WAITING","waitingForText":"Alex"}""",
                InboxAction.Schedule(LocalDate.of(2026, 10, 30)) to """{"list":"SCHEDULED","scheduledDate":"2026-10-30"}""",
                InboxAction.Tickler(LocalDate.of(2026, 11, 2)) to """{"list":"INBOX","ticklerDate":"2026-11-02"}""",
            )
        cases.forEach { (action, expected) ->
            dispatcher.requests.clear()
            dispatcher.enqueue("$path/move", taskAnswer())
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals(action.toString(), ProcessResult.Processed, process(action))

            val move = call("POST", "$path/move")
            assertEquals("\"3\"", move.headers["If-Match"])
            val sent = move.json().filterValues { it.toString() != "null" }
            assertEquals(action.toString(), Json.parseToJsonElement(expected), JsonObject(sent))
        }
    }

    @Test
    fun `waiting without a name sends no waiting-for text`() {
        dispatcher.enqueue("$path/move", taskAnswer())

        process(InboxAction.Waiting("  "))

        assertEquals("null", call("POST", "$path/move").json()["waitingForText"].toString())
    }

    @Test
    fun `trash deletes the task without saving the clarification`() {
        dispatcher.enqueue(path, status(204))

        assertEquals(ProcessResult.Processed, process(InboxAction.Trash, Clarification(energy = Energy.HIGH)))

        assertEquals("\"3\"", call("DELETE", path).headers["If-Match"])
        assertFalse(calls().any { it.method == "PATCH" })
    }

    @Test
    fun `a changed clarification is patched first, alone, and the action uses the new version`() {
        val context = UUID.fromString(uuid(80))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX"))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))

        val result = process(InboxAction.Next, Clarification(energy = Energy.LOW, timeEstimateMin = 15, contextIds = listOf(context)))

        assertEquals(ProcessResult.Processed, result)
        val patch = call("PATCH", path)
        assertEquals("\"3\"", patch.headers["If-Match"])
        assertEquals(
            Json.parseToJsonElement("""{"energy":"LOW","timeEstimateMin":15,"contextIds":["$context"]}"""),
            patch.json(),
        )
        assertEquals("\"4\"", call("POST", "$path/move").headers["If-Match"])
    }

    @Test
    fun `clearing an attribute sends null for it`() {
        val clarified = task.copy(energy = Energy.HIGH)
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX"))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))

        runBlocking { inbox.process(clarified, Clarification(), InboxAction.Next) }

        assertEquals(Json.parseToJsonElement("""{"energy":null}"""), call("PATCH", path).json())
    }

    @Test
    fun `next under an existing project patches the project first and makes the item the next step of a stalled project`() {
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))
        dispatcher.enqueue("$PROJECTS/$kitchen", stalled(50))
        dispatcher.enqueue("$PROJECTS/$kitchen/next-step", json(projectJson(50, "Kitchen")))

        assertEquals(ProcessResult.Processed, process(InboxAction.Next, Clarification(projectId = kitchen)))

        val patch = call("PATCH", path)
        assertEquals("\"3\"", patch.headers["If-Match"])
        assertEquals(Json.parseToJsonElement("""{"projectId":"$kitchen"}"""), patch.json())
        val move = call("POST", "$path/move")
        assertEquals("\"4\"", move.headers["If-Match"])
        assertEquals("\"NEXT\"", move.json()["list"].toString())
        assertEquals("null", move.json()["projectId"].toString())
        val nextStep = call("POST", "$PROJECTS/$kitchen/next-step")
        assertEquals("\"2\"", nextStep.headers["If-Match"])
        assertEquals("\"$id\"", nextStep.json()["taskId"].toString())
    }

    @Test
    fun `waiting, schedule and someday keep the chosen project but never set the next step`() {
        val cases =
            listOf(
                InboxAction.Waiting("Alex") to "WAITING",
                InboxAction.Schedule(LocalDate.of(2026, 10, 30)) to "SCHEDULED",
                InboxAction.Someday to "SOMEDAY",
            )
        cases.forEach { (action, list) ->
            dispatcher.requests.clear()
            dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
            dispatcher.enqueue("$path/move", taskAnswer(version = 5, list = list))
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals(action.toString(), ProcessResult.Processed, process(action, Clarification(projectId = kitchen)))

            assertEquals(action.toString(), Json.parseToJsonElement("""{"projectId":"$kitchen"}"""), call("PATCH", path).json())
            val move = call("POST", "$path/move")
            assertEquals(action.toString(), "\"$list\"", move.json()["list"].toString())
            assertEquals(action.toString(), "\"4\"", move.headers["If-Match"])
            assertFalse(action.toString(), calls().any { it.url.encodedPath.startsWith("$PROJECTS/") })
        }
    }

    @Test
    fun `next, waiting, schedule and someday without a project send no project`() {
        val actions =
            listOf(InboxAction.Next, InboxAction.Waiting(null), InboxAction.Schedule(LocalDate.of(2026, 10, 30)), InboxAction.Someday)
        actions.forEach { action ->
            dispatcher.requests.clear()
            dispatcher.enqueue("$path/move", taskAnswer())
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals(action.toString(), ProcessResult.Processed, process(action, Clarification()))

            assertTrue(action.toString(), patches().isEmpty())
            assertEquals(action.toString(), "null", call("POST", "$path/move").json()["projectId"].toString())
            assertFalse(action.toString(), calls().any { it.url.encodedPath.startsWith(PROJECTS) })
        }
    }

    @Test
    fun `a captured project kept as it is is not patched`() {
        listOf(InboxAction.Waiting("Alex"), InboxAction.Someday, InboxAction.Schedule(LocalDate.of(2026, 10, 30))).forEach { action ->
            dispatcher.requests.clear()
            dispatcher.enqueue("$path/move", taskAnswer())
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals(action.toString(), ProcessResult.Processed, processIn(kitchen, action))

            assertTrue(action.toString(), patches().isEmpty())
        }
    }

    @Test
    fun `choosing none for an item with a project clears it with projectId null`() {
        val captured = task.copy(projectId = kitchen)
        val actions =
            listOf(InboxAction.Next, InboxAction.Waiting("Alex"), InboxAction.Schedule(LocalDate.of(2026, 10, 30)), InboxAction.Someday)
        actions.forEach { action ->
            dispatcher.requests.clear()
            dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX"))
            dispatcher.enqueue("$path/move", taskAnswer(version = 5))
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            val result = runBlocking { inbox.process(captured, Clarification.of(captured).copy(projectId = null), action) }

            assertEquals(action.toString(), ProcessResult.Processed, result)
            assertEquals(action.toString(), Json.parseToJsonElement("""{"projectId":null}"""), call("PATCH", path).json())
            assertEquals(action.toString(), "\"4\"", call("POST", "$path/move").headers["If-Match"])
            assertFalse(action.toString(), calls().any { it.url.encodedPath.startsWith(PROJECTS) })
        }
    }

    @Test
    fun `done and tickler keep the item's project even when none is shown`() {
        val captured = task.copy(projectId = kitchen)
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))
        dispatcher.enqueue("$path/move", taskAnswer(list = "INBOX"))

        assertEquals(ProcessResult.Processed, runBlocking { inbox.process(captured, Clarification(), InboxAction.Done) })
        val tickler = InboxAction.Tickler(LocalDate.of(2026, 11, 2))
        assertEquals(ProcessResult.Processed, runBlocking { inbox.process(captured, Clarification(newProject = "Kitchen"), tickler) })

        assertTrue(patches().isEmpty())
        assertTrue(creates().isEmpty())
    }

    @Test
    fun `done after a failed next that cleared the project keeps it cleared`() {
        // The failed "Next" with None saved projectId null (version 4); the cached item still names the project.
        val captured = task.copy(projectId = kitchen)
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX"))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))

        val none = Clarification.of(captured).copy(projectId = null)
        assertEquals(ProcessResult.Offline, runBlocking { inbox.process(captured, none, InboxAction.Next) })
        val done = runBlocking { inbox.process(captured, none, InboxAction.Done) }

        // No second PATCH that puts the cleared project back.
        assertEquals(listOf(Json.parseToJsonElement("""{"projectId":null}""")), patches().map { it.json() })
        assertEquals(ProcessResult.Processed, done)
        assertEquals("\"4\"", call("POST", "$path/complete").headers["If-Match"])
    }

    @Test
    fun `next with a new project creates it once, also when the move is retried, and makes it the next step`() {
        dispatcher.enqueue(PROJECTS, json(projectJson(50, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))
        dispatcher.enqueue("$PROJECTS/$kitchen", stalled(50))
        dispatcher.enqueue("$PROJECTS/$kitchen/next-step", json(projectJson(50, "Kitchen")))
        val clarification = Clarification(newProject = " Kitchen ")

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, clarification))
        assertEquals(ProcessResult.Processed, process(InboxAction.Next, clarification))

        assertEquals(listOf("\"Kitchen\""), creates().map { it.json()["title"].toString() })
        assertEquals(listOf(Json.parseToJsonElement("""{"projectId":"$kitchen"}""")), patches().map { it.json() })
        assertEquals(listOf("\"4\"", "\"4\""), moves().map { it.headers["If-Match"] })
        assertEquals("\"$id\"", call("POST", "$PROJECTS/$kitchen/next-step").json()["taskId"].toString())
    }

    @Test
    fun `waiting with a new project creates it and files the item under it without a next step`() {
        dispatcher.enqueue(PROJECTS, json(projectJson(50, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5, list = "WAITING"))

        assertEquals(ProcessResult.Processed, process(InboxAction.Waiting("Alex"), Clarification(newProject = "Kitchen")))

        assertEquals(1, creates().size)
        assertEquals(Json.parseToJsonElement("""{"projectId":"$kitchen"}"""), call("PATCH", path).json())
        assertFalse(calls().any { it.url.encodedPath.startsWith("$PROJECTS/") })
    }

    @Test
    fun `a retry with another new project title creates that project instead of reusing the first`() {
        dispatcher.enqueue(PROJECTS, json(projectJson(50, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(PROJECTS, json(projectJson(51, "Bathroom")))
        dispatcher.enqueue(path, taskAnswer(version = 5, list = "INBOX", project = 51))
        dispatcher.enqueue("$path/move", taskAnswer(version = 6))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(newProject = "Kitchen")))
        assertEquals(ProcessResult.Processed, process(InboxAction.Next, Clarification(newProject = "Bathroom")))

        assertEquals(listOf("\"Kitchen\"", "\"Bathroom\""), creates().map { it.json()["title"].toString() })
        assertEquals(Json.parseToJsonElement("""{"projectId":"${uuid(51)}"}"""), patches().last().json())
        assertEquals("\"5\"", moves().last().headers["If-Match"])
    }

    @Test
    fun `choosing an existing project forgets the project created for the item`() {
        val existing = UUID.fromString(uuid(60))
        dispatcher.enqueue(PROJECTS, json(projectJson(50, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(path, taskAnswer(version = 5, list = "INBOX", project = 60))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(PROJECTS, json(projectJson(52, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 6, list = "INBOX", project = 52))
        dispatcher.enqueue("$path/move", taskAnswer(version = 7))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(newProject = "Kitchen")))
        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(projectId = existing)))
        assertEquals(ProcessResult.Processed, process(InboxAction.Next, Clarification(newProject = "Kitchen")))

        assertEquals(2, creates().size)
        assertEquals(
            listOf("\"${uuid(50)}\"", "\"$existing\"", "\"${uuid(52)}\""),
            patches().map { it.json()["projectId"].toString() },
        )
    }

    @Test
    fun `processing the item another way forgets the project created for it`() {
        dispatcher.enqueue(PROJECTS, json(projectJson(50, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 50))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))
        dispatcher.enqueue(PROJECTS, json(projectJson(52, "Kitchen")))
        dispatcher.enqueue(path, taskAnswer(version = 4, list = "INBOX", project = 52))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(newProject = "Kitchen")))
        // "Done" keeps the project the failed attempt saved: nothing more to patch.
        assertEquals(ProcessResult.Processed, process(InboxAction.Done, Clarification(newProject = "Kitchen")))
        assertEquals(ProcessResult.Processed, process(InboxAction.Next, Clarification(newProject = "Kitchen")))

        assertEquals(2, creates().size)
        assertEquals(2, patches().size)
        assertEquals("\"4\"", call("POST", "$path/complete").headers["If-Match"])
    }

    @Test
    fun `a failed next step still counts as processed`() {
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$kitchen", status(500))

        assertEquals(ProcessResult.Processed, processIn(kitchen))
    }

    @Test
    fun `an unreachable server reports offline and marks the views offline`() {
        dispatcher.enqueue("$path/move", status(502))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next))
        assertTrue(gtd.connectivity.offline.value)
    }

    @Test
    fun `a stale version reports a conflict and reloads the inbox`() {
        dispatcher.enqueue("$path/move", status(412))

        assertEquals(ProcessResult.Conflict, process(InboxAction.Next))
        assertTrue(calls().any { it.url.queryParameter("list") == "INBOX" })
    }

    @Test
    fun `a refused action reports its status`() {
        dispatcher.enqueue("$path/move", status(400))

        assertEquals(ProcessResult.Rejected(400), process(InboxAction.Next))
    }

    @Test
    fun `a retry after a saved clarification uses the saved version instead of patching again`() {
        val saved =
            taskJson(1, "Call the plumber", extra = ""","energy":"LOW"""").replace("\"version\":1", "\"version\":4")
        dispatcher.enqueue(path, json(saved))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", taskAnswer(version = 5))
        val clarification = Clarification(energy = Energy.LOW)

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, clarification))
        // The cached task is still version 3 without energy.
        assertEquals(ProcessResult.Processed, process(InboxAction.Next, clarification))

        assertEquals(1, calls().count { it.method == "PATCH" })
        val moves = calls().filter { it.url.encodedPath == "$path/move" }
        assertEquals(listOf("\"4\"", "\"4\""), moves.map { it.headers["If-Match"] })
    }

    @Test
    fun `an unchanged clarification is not patched`() {
        dispatcher.enqueue("$path/move", taskAnswer())

        assertEquals(ProcessResult.Processed, process(InboxAction.Next))

        assertFalse(calls().any { it.method == "PATCH" })
    }

    @Test
    fun `an item trashed or changed elsewhere reports a conflict`() {
        listOf(404, 409).forEach { code ->
            dispatcher.requests.clear()
            dispatcher.enqueue("$path/complete", status(code))
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals("status $code", ProcessResult.Conflict, process(InboxAction.Done))
            assertTrue(calls().any { it.url.queryParameter("list") == "INBOX" })
        }
    }

    @Test
    fun `offline does not reload the inbox, so the cached list stays`() {
        dispatcher.enqueue("$path/move", status(503))

        assertEquals(ProcessResult.Offline, process(InboxAction.Someday))

        assertFalse(calls().any { it.url.queryParameter("list") == "INBOX" })
    }

    @Test
    fun `a refused clarification stops before the action`() {
        dispatcher.enqueue(path, status(412))

        assertEquals(ProcessResult.Conflict, process(InboxAction.Next, Clarification(energy = Energy.HIGH)))

        assertFalse(calls().any { it.url.encodedPath == "$path/move" })
    }

    @Test
    fun `a malformed answer is reported as refused without a status`() {
        dispatcher.enqueue("$path/move", json("""{"unexpected":true}"""))

        assertEquals(ProcessResult.Rejected(null), process(InboxAction.Next))
    }

    @Test
    fun `trash after a saved clarification deletes the saved version`() {
        val saved =
            taskJson(1, "Call the plumber", extra = ""","energy":"LOW"""").replace("\"version\":1", "\"version\":4")
        dispatcher.enqueue(path, json(saved))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(path, status(204))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(energy = Energy.LOW)))
        assertEquals(ProcessResult.Processed, process(InboxAction.Trash, Clarification(energy = Energy.LOW)))

        assertEquals("\"4\"", call("DELETE", path).headers["If-Match"])
    }

    @Test
    fun `a newer cached version wins over a saved clarification`() {
        val saved =
            taskJson(1, "Call the plumber", extra = ""","energy":"LOW"""").replace("\"version\":1", "\"version\":4")
        dispatcher.enqueue(path, json(saved))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(path, taskAnswer(version = 8, list = "INBOX"))
        dispatcher.enqueue("$path/move", taskAnswer(version = 9))

        assertEquals(ProcessResult.Offline, process(InboxAction.Next, Clarification(energy = Energy.LOW)))
        // Meanwhile the item was reloaded at version 7 (changed elsewhere, without energy).
        val reloaded = task.copy(version = 7)
        val result = runBlocking { inbox.process(reloaded, Clarification(energy = Energy.LOW), InboxAction.Next) }

        assertEquals(ProcessResult.Processed, result)
        val patches = calls().filter { it.method == "PATCH" }
        assertEquals(listOf("\"3\"", "\"7\""), patches.map { it.headers["If-Match"] })
        assertEquals("\"8\"", calls().last { it.url.encodedPath == "$path/move" }.headers["If-Match"])
    }

    @Test
    fun `a project that already has a next step is left alone`() {
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$project", json(projectJson(50, "Kitchen")))

        assertEquals(ProcessResult.Processed, processIn(project))

        assertFalse(calls().any { it.url.encodedPath.endsWith("/next-step") })
    }

    @Test
    fun `a refused next step still counts as processed`() {
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$project", json(projectJson(50, "Kitchen").replace("\"stalled\":false", "\"stalled\":true")))
        dispatcher.enqueue("$PROJECTS/$project/next-step", status(412))

        assertEquals(ProcessResult.Processed, processIn(project))
        assertFalse(gtd.connectivity.offline.value)
    }

    @Test
    fun `trashing an item changed elsewhere reports a conflict`() {
        dispatcher.enqueue(path, status(412))

        assertEquals(ProcessResult.Conflict, process(InboxAction.Trash))

        assertEquals("\"3\"", call("DELETE", path).headers["If-Match"])
        assertTrue(calls().any { it.url.queryParameter("list") == "INBOX" })
    }

    @Test
    fun `trashing while the server is down reports offline`() {
        dispatcher.enqueue(path, status(503))

        assertEquals(ProcessResult.Offline, process(InboxAction.Trash))
        assertTrue(gtd.connectivity.offline.value)
    }

    @Test
    fun `a malformed project answer after the move still counts as processed`() {
        // The move worked, so the item has left the Inbox; only the stalled check got an unreadable answer.
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$project", json("""{"unexpected":true}"""))

        assertEquals(ProcessResult.Processed, processIn(project))
    }

    @Test
    fun `a project answer with an unreadable date after the move still counts as processed`() {
        // Same rule as the malformed answer above: the item has moved, only the stalled check could not be read.
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        val badDate = projectJson(50, "Kitchen").replace("\"updatedAt\":\"2026-10-01T08:00:00Z\"", "\"updatedAt\":\"yesterday\"")
        dispatcher.enqueue("$PROJECTS/$project", json(badDate))

        assertEquals(ProcessResult.Processed, processIn(project))
    }

    @Test
    fun `a project answer with a malformed id after the move still counts as processed`() {
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$project", json(projectJson(50, "Kitchen").replace("\"id\":\"${uuid(50)}\"", "\"id\":\"not-an-id\"")))

        assertEquals(ProcessResult.Processed, processIn(project))
    }

    @Test
    fun `a next-step answer with an unreadable due date still counts as processed`() {
        // The next step was set; only its answer could not be read (a LocalDate field this time, not a date-time).
        val project = UUID.fromString(uuid(50))
        dispatcher.enqueue("$path/move", taskAnswer())
        dispatcher.enqueue("$PROJECTS/$project", json(projectJson(50, "Kitchen").replace("\"stalled\":false", "\"stalled\":true")))
        val badDueDate = projectJson(50, "Kitchen").replace("\"stalled\":false", "\"stalled\":false,\"dueDate\":\"someday\"")
        dispatcher.enqueue("$PROJECTS/$project/next-step", json(badDueDate))

        assertEquals(ProcessResult.Processed, processIn(project))

        assertEquals("\"$id\"", call("POST", "$PROJECTS/$project/next-step").json()["taskId"].toString())
        assertFalse(gtd.connectivity.offline.value)
    }

    @Test
    fun `a connection lost during the stalled check after the move still counts as processed`() {
        val project = UUID.fromString(uuid(50))
        val projects = mockk<ProjectsApi> { coEvery { getProject(project) } throws IOException("connection reset") }
        val repository =
            InboxRepository(
                retrofit.create(TasksApi::class.java),
                retrofit.create(InboxTaskPatchApi::class.java),
                projects,
                gtd.tasks,
                gtd.connectivity,
                TaskConverter(retrofit.create(TasksApi::class.java), retrofit.create(CalendarsApi::class.java)),
            )
        dispatcher.enqueue("$path/move", taskAnswer())

        val inProject = task.copy(projectId = project)
        val result = runBlocking { repository.process(inProject, Clarification.of(inProject), InboxAction.Next) }

        assertEquals(ProcessResult.Processed, result)
        assertFalse(gtd.connectivity.offline.value)
        assertTrue(calls().any { it.url.queryParameter("list") == "INBOX" })
    }

    @Test
    fun `waiting without anyone named sends no waiting-for text`() {
        dispatcher.enqueue("$path/move", taskAnswer())

        assertEquals(ProcessResult.Processed, process(InboxAction.Waiting(null)))

        val move = call("POST", "$path/move").json()
        assertEquals("\"WAITING\"", move["list"].toString())
        assertEquals("null", move["waitingForText"].toString())
    }

    @Test
    fun `a retry with a further change patches only that change against the saved version`() {
        val saved =
            taskJson(1, "Call the plumber", extra = ""","energy":"LOW","creativity":"MIXED"""")
                .replace("\"version\":1", "\"version\":4")
        dispatcher.enqueue(path, json(saved))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue(path, taskAnswer(version = 5, list = "INBOX"))
        dispatcher.enqueue("$path/move", taskAnswer(version = 6))

        assertEquals(
            ProcessResult.Offline,
            process(InboxAction.Next, Clarification(energy = Energy.LOW, creativity = Creativity.MIXED)),
        )
        // The cached task is still version 3 without attributes; the user now also raises the energy.
        assertEquals(
            ProcessResult.Processed,
            process(InboxAction.Next, Clarification(energy = Energy.HIGH, creativity = Creativity.MIXED)),
        )

        val patches = calls().filter { it.method == "PATCH" }
        assertEquals(listOf("\"3\"", "\"4\""), patches.map { it.headers["If-Match"] })
        assertEquals(Json.parseToJsonElement("""{"energy":"HIGH"}"""), patches.last().json())
        assertEquals("\"5\"", calls().last { it.url.encodedPath == "$path/move" }.headers["If-Match"])
    }

    @Test
    fun `a project that cannot be created leaves the item where it is`() {
        dispatcher.enqueue(PROJECTS, status(400))

        assertEquals(ProcessResult.Rejected(400), process(InboxAction.Next, Clarification(newProject = "Kitchen")))

        assertFalse(calls().any { it.url.encodedPath == "$path/move" })
    }
}
