package ch.sonensei.cockpit.gtd.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** "New context…" of the Android pickers: [ContextRepository.create] against a fake server and the real cache. */
@RunWith(AndroidJUnit4::class)
class ContextCreationRepositoryTest {
    private val dispatcher = RoutingDispatcher()
    private val server = MockWebServer().apply { this.dispatcher = this@ContextCreationRepositoryTest.dispatcher }
    private lateinit var gtd: GtdHarness

    private val home = GtdContext(UUID.fromString(uuid(1)), "@home", 0, 1)

    @Before
    fun setUp() {
        server.start()
        gtd = GtdHarness(server, dispatcher)
    }

    @After
    fun tearDown() {
        gtd.close()
        server.close()
    }

    private fun contexts(vararg contexts: String) = json("""{"items":[${contexts.joinToString(",")}]}""")

    private suspend fun cachedNames() =
        gtd.dao
            .observeContexts()
            .first()
            .map { it.name }

    private fun posts() = dispatcher.requests.filter { it.method == "POST" }

    private fun postedName() =
        Json
            .parseToJsonElement(posts().single().body!!.utf8())
            .jsonObject["name"]
            ?.jsonPrimitive
            ?.content

    @Test
    fun `a blank or only-at name sends nothing`() =
        runBlocking {
            listOf("", "   ", "@", "  @  ", " @ ").forEach { name ->
                assertEquals(name, ContextCreation.Blank, gtd.contexts.create(name, listOf(home)))
            }
            assertTrue(dispatcher.requests.isEmpty())
        }

    @Test
    fun `a name a known context has, regardless of case and a leading at, selects it without a POST`() =
        runBlocking {
            listOf("@home", "home", "  HOME ", "@Home", "@ home").forEach { name ->
                assertEquals(name, ContextCreation.Existing(home), gtd.contexts.create(name, listOf(home)))
            }
            assertTrue(dispatcher.requests.isEmpty())
        }

    @Test
    fun `a new name is posted trimmed and as typed, and the cached contexts are reloaded`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, json(contextJson(7, "@garage")))
            dispatcher.enqueue(CONTEXTS, contexts(contextJson(1, "@home"), contextJson(7, "@garage")))

            val result = gtd.contexts.create("  @garage  ", listOf(home))

            val created = (result as ContextCreation.Created).context
            assertEquals(UUID.fromString(uuid(7)) to "@garage", created.id to created.name)
            assertEquals("@garage", postedName())
            assertEquals(listOf("POST", "GET"), dispatcher.requests.map { it.method })
            assertEquals(listOf("@home", "@garage"), cachedNames())
        }

    @Test
    fun `a name without at is stored as typed`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, json(contextJson(8, "Errands")))
            dispatcher.enqueue(CONTEXTS, contexts(contextJson(8, "Errands")))

            val result = gtd.contexts.create("Errands", emptyList())

            assertTrue(result is ContextCreation.Created)
            assertEquals("Errands", postedName())
        }

    @Test
    fun `the server's 409 reloads the contexts and selects the existing one`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, status(409))
            dispatcher.enqueue(CONTEXTS, contexts(contextJson(1, "@home"), contextJson(4, "@Office")))

            val result = gtd.contexts.create("office", listOf(home))

            val existing = (result as ContextCreation.Existing).context
            assertEquals(UUID.fromString(uuid(4)) to "@Office", existing.id to existing.name)
            assertEquals(1, posts().size)
            assertEquals(listOf("@home", "@Office"), cachedNames())
        }

    @Test
    fun `a 409 whose context the reload does not show is a failure, not a selection`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, status(409))
            dispatcher.enqueue(CONTEXTS, contexts(contextJson(1, "@home")))

            assertEquals(ContextCreation.Failed(409), gtd.contexts.create("@office", listOf(home)))
        }

    @Test
    fun `a 5xx is offline and creates nothing`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, contexts(contextJson(1, "@home")))
            gtd.contexts.refresh()
            dispatcher.enqueue(CONTEXTS, status(503))

            assertEquals(ContextCreation.Offline, gtd.contexts.create("@garage", listOf(home)))
            assertEquals(listOf("@home"), cachedNames())
        }

    @Test
    fun `an unreachable server is offline`() =
        runBlocking {
            server.close()

            assertEquals(ContextCreation.Offline, gtd.contexts.create("@garage", listOf(home)))
        }

    @Test
    fun `a refused name reports its status`() =
        runBlocking {
            dispatcher.enqueue(CONTEXTS, status(400))

            assertEquals(ContextCreation.Failed(400), gtd.contexts.create("@garage", listOf(home)))
            assertEquals(listOf("POST"), dispatcher.requests.map { it.method })
        }

    @Test
    fun `a refused name reports the server's validation message`() =
        runBlocking {
            dispatcher.enqueue(
                CONTEXTS,
                MockResponse
                    .Builder()
                    .code(400)
                    .addHeader("Content-Type", "application/problem+json")
                    .body(
                        """{"title":"Bad Request","status":400,"detail":"Validation failed",""" +
                            """"errors":[{"field":"name","message":"must be at most 100 characters"}]}""",
                    ).build(),
            )

            assertEquals(
                ContextCreation.Failed(400, "must be at most 100 characters"),
                gtd.contexts.create("@garage", listOf(home)),
            )
        }

    @Test
    fun `a refused name without field errors reports the problem detail`() =
        runBlocking {
            dispatcher.enqueue(
                CONTEXTS,
                MockResponse
                    .Builder()
                    .code(422)
                    .addHeader("Content-Type", "application/problem+json")
                    .body("""{"title":"Unprocessable","status":422,"detail":"Context limit reached"}""")
                    .build(),
            )

            assertEquals(
                ContextCreation.Failed(422, "Context limit reached"),
                gtd.contexts.create("@garage", listOf(home)),
            )
        }

    @Test
    fun `an unreadable answer is a failure, not a crash`() =
        runBlocking {
            listOf("""{"id":""", """{"id":"not-a-uuid","name":"@garage","position":0,"version":1}""").forEach { body ->
                dispatcher.enqueue(CONTEXTS, json(body))

                assertEquals(body, ContextCreation.Failed(null), gtd.contexts.create("@garage", listOf(home)))
            }
            assertEquals(listOf("POST", "POST"), dispatcher.requests.map { it.method })
        }

    @Test
    fun `context names compare trimmed, without a leading at and ignoring case`() {
        assertEquals("home", contextKey("  @Home "))
        assertEquals("home", contextKey("@ HOME"))
        assertEquals("", contextKey(" @ "))
        assertEquals("@x", contextKey("@@X"))
    }
}
