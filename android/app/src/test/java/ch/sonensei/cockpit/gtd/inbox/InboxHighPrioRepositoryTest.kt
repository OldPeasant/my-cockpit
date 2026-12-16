package ch.sonensei.cockpit.gtd.inbox

import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.core.network.generated.apis.CalendarsApi
import ch.sonensei.cockpit.core.network.generated.apis.ProjectsApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi
import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdHarness
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.RoutingDispatcher
import ch.sonensei.cockpit.gtd.data.TASKS
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.json
import ch.sonensei.cockpit.gtd.data.status
import ch.sonensei.cockpit.gtd.data.taskJson
import ch.sonensei.cockpit.gtd.data.taskPage
import ch.sonensei.cockpit.gtd.data.uuid
import ch.sonensei.cockpit.gtd.task.TaskConverter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The high prio flag of the processing mode against a fake server: PATCHed with If-Match, never for Someday/Tickler. */
@RunWith(AndroidJUnit4::class)
class InboxHighPrioRepositoryTest {
    private val dispatcher = RoutingDispatcher()
    private val server = MockWebServer().apply { this.dispatcher = this@InboxHighPrioRepositoryTest.dispatcher }
    private lateinit var gtd: GtdHarness
    private lateinit var inbox: InboxRepository

    private val id = UUID.fromString(uuid(1))
    private val path = "$TASKS/$id"
    private val task = GtdTask(id = id, title = "Call the plumber", list = TaskList.INBOX, position = 1, version = 3)
    private val flagged = task.copy(highPrioSince = Instant.parse("2026-11-02T08:30:00Z"))
    private val day = LocalDate.of(2026, 11, 10)

    @Before
    fun setUp() {
        server.start()
        gtd = GtdHarness(server, dispatcher)
        val retrofit =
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
        repeat(3) { dispatcher.enqueue("$TASKS|INBOX", json(taskPage())) }
    }

    @After
    fun tearDown() {
        gtd.close()
        server.close()
    }

    private fun answer(
        version: Int,
        list: String = "INBOX",
        extra: String = "",
    ) = json(taskJson(1, "Call the plumber", list, extra = extra).replace("\"version\":1", "\"version\":$version"))

    private fun calls(): List<RecordedRequest> = dispatcher.requests.filter { it.url.encodedPath != "/api/v1/events" }

    private fun patches() = calls().filter { it.method == "PATCH" && it.url.encodedPath == path }

    private fun moves() = calls().filter { it.url.encodedPath == "$path/move" }

    private fun RecordedRequest.json(): JsonObject = Json.parseToJsonElement(body!!.utf8()).jsonObject

    private fun process(
        item: GtdTask,
        clarification: Clarification,
        action: InboxAction,
    ) = runBlocking { inbox.process(item, clarification, action) }

    @Test
    fun `next, waiting and schedule save the flag first with the cached version, then move with the new one`() {
        val actions = listOf(InboxAction.Next, InboxAction.Waiting("Mia"), InboxAction.Schedule(day))
        actions.forEach { action ->
            dispatcher.requests.clear()
            dispatcher.enqueue(path, answer(4, extra = ""","highPrio":true"""))
            dispatcher.enqueue("$path/move", answer(5, "NEXT"))
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals("$action", ProcessResult.Processed, process(task, Clarification.of(task).copy(highPrio = true), action))

            val patch = patches().single()
            assertEquals("$action", "\"3\"", patch.headers["If-Match"])
            assertEquals("$action", Json.parseToJsonElement("""{"highPrio":true}"""), patch.json())
            assertEquals("$action", "\"4\"", moves().single().headers["If-Match"])
        }
    }

    @Test
    fun `clearing the flag of a flagged item sends highPrio false`() {
        dispatcher.enqueue(path, answer(4))
        dispatcher.enqueue("$path/move", answer(5, "NEXT"))

        process(flagged, Clarification.of(flagged).copy(highPrio = false), InboxAction.Next)

        assertEquals(Json.parseToJsonElement("""{"highPrio":false}"""), patches().single().json())
    }

    @Test
    fun `someday and tickler never send the flag, the server clears it`() {
        listOf(InboxAction.Someday, InboxAction.Tickler(day)).forEach { action ->
            dispatcher.requests.clear()
            dispatcher.enqueue("$path/move", answer(4, "SOMEDAY"))
            dispatcher.enqueue("$TASKS|INBOX", json(taskPage()))

            assertEquals("$action", ProcessResult.Processed, process(task, Clarification.of(task).copy(highPrio = true), action))

            assertTrue("$action", patches().isEmpty())
            assertEquals("$action", "\"3\"", moves().single().headers["If-Match"])
        }
    }

    @Test
    fun `someday for a flagged item cleared in the panel sends no highPrio either`() {
        dispatcher.enqueue("$path/move", answer(4, "SOMEDAY"))

        process(flagged, Clarification.of(flagged).copy(highPrio = false), InboxAction.Someday)

        assertTrue(patches().isEmpty())
    }

    @Test
    fun `someday with the flag and another change patches only the other change`() {
        dispatcher.enqueue(path, answer(4, extra = ""","energy":"LOW""""))
        dispatcher.enqueue("$path/move", answer(5, "SOMEDAY"))

        process(task, Clarification.of(task).copy(highPrio = true, energy = Energy.LOW), InboxAction.Someday)

        assertEquals(Json.parseToJsonElement("""{"energy":"LOW"}"""), patches().single().json())
    }

    @Test
    fun `a retry as someday after the flag was saved does not patch it back`() {
        dispatcher.enqueue(path, answer(4, extra = ""","highPrio":true"""))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", answer(5, "SOMEDAY"))
        val chosen = Clarification.of(task).copy(highPrio = true)

        assertEquals(ProcessResult.Offline, process(task, chosen, InboxAction.Next))
        // The cached item is still version 3 without the flag; the saved version 4 has it.
        assertEquals(ProcessResult.Processed, process(task, chosen, InboxAction.Someday))

        assertEquals(1, patches().size)
        assertEquals(listOf("\"4\"", "\"4\""), moves().map { it.headers["If-Match"] })
    }

    @Test
    fun `a retry as next after the flag was saved does not send it again`() {
        dispatcher.enqueue(path, answer(4, extra = ""","highPrio":true"""))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", answer(5, "NEXT"))
        val chosen = Clarification.of(task).copy(highPrio = true)

        process(task, chosen, InboxAction.Next)
        assertEquals(ProcessResult.Processed, process(task, chosen, InboxAction.Next))

        assertEquals(1, patches().size)
    }

    @Test
    fun `done with the flag set completes without sending it`() {
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))

        assertEquals(ProcessResult.Processed, process(task, Clarification.of(task).copy(highPrio = true), InboxAction.Done))

        assertTrue(patches().isEmpty())
        assertEquals("\"3\"", calls().single { it.url.encodedPath == "$path/complete" }.headers["If-Match"])
    }

    @Test
    fun `done with the flag and another change patches only the other change`() {
        dispatcher.enqueue(path, answer(4, extra = ""","energy":"HIGH""""))
        dispatcher.enqueue("$path/complete", json(taskJson(1, "Call the plumber", extra = ""","needsNextStep":false""")))

        process(task, Clarification.of(task).copy(highPrio = true, energy = Energy.HIGH), InboxAction.Done)

        assertEquals(Json.parseToJsonElement("""{"energy":"HIGH"}"""), patches().single().json())
    }

    @Test
    fun `a retry as tickler after the flag was saved and then switched off sends nothing`() {
        dispatcher.enqueue(path, answer(4, extra = ""","highPrio":true"""))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", answer(5, "INBOX"))

        assertEquals(ProcessResult.Offline, process(task, Clarification.of(task).copy(highPrio = true), InboxAction.Next))
        // Switching the chip off before "Tickler" does not PATCH false: the server clears the flag with the move.
        assertEquals(ProcessResult.Processed, process(task, Clarification.of(task).copy(highPrio = false), InboxAction.Tickler(day)))

        assertEquals(1, patches().size)
        assertEquals(listOf("\"4\"", "\"4\""), moves().map { it.headers["If-Match"] })
    }

    @Test
    fun `a reloaded item newer than the cached save uses its own flag`() {
        dispatcher.enqueue(path, answer(4, extra = ""","highPrio":true"""))
        dispatcher.enqueue("$path/move", status(503))
        dispatcher.enqueue("$path/move", answer(6, "SOMEDAY"))

        process(task, Clarification.of(task).copy(highPrio = true), InboxAction.Next)
        // Meanwhile the item was changed elsewhere (version 5) and the flag cleared there: the stale cache is ignored.
        val reloaded = task.copy(version = 5)
        assertEquals(ProcessResult.Processed, process(reloaded, Clarification.of(reloaded).copy(highPrio = true), InboxAction.Someday))

        assertEquals(1, patches().size)
        assertEquals(listOf("\"4\"", "\"5\""), moves().map { it.headers["If-Match"] })
    }

    @Test
    fun `trash sends no flag`() {
        dispatcher.enqueue(path, status(204))

        process(task, Clarification.of(task).copy(highPrio = true), InboxAction.Trash)

        assertTrue(patches().isEmpty())
    }
}
