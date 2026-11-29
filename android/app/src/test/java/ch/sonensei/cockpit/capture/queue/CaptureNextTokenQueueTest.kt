package ch.sonensei.cockpit.capture.queue

import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.capture.share.CaptureSyntax
import ch.sonensei.cockpit.capture.share.CaptureVocabulary
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * A capture with `>next` made offline is queued as typed and, once synced, lands in NEXT: the fake server parses the
 * text like the real one (with the device's port of the syntax) and files the task in the list it names.
 */
@RunWith(AndroidJUnit4::class)
class CaptureNextTokenQueueTest {
    private val server = MockWebServer()

    /** The tasks the fake server created, by id, with the list each one went to. */
    private val lists = mutableMapOf<String, String>()

    private val fakeServer =
        object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.url.encodedPath != CAPTURE) return answer(404)
                val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
                val id = body["id"]!!.jsonPrimitive.content
                val parsed = CaptureSyntax.parse(body["text"]!!.jsonPrimitive.content, LocalDate.of(2026, 10, 20), CaptureVocabulary.EMPTY)
                val list =
                    when {
                        parsed.next -> "NEXT"
                        parsed.waiting -> "WAITING"
                        else -> "INBOX"
                    }
                synchronized(lists) { lists[id] = list }
                return answer(201, captureTaskJson(id).replace("\"INBOX\"", "\"$list\""))
            }
        }

    @After
    fun tearDown() = server.close()

    @Test
    fun `an offline capture with next is queued and lands in NEXT after sync`() =
        runBlocking {
            server.dispatcher = fakeServer
            server.start()
            QueueHarness(server).use { q ->
                // Offline: the capture only goes to the queue.
                val next = q.queue.capture("Call the plumber >next", null, emptyList())
                val inbox = q.queue.capture("Someday maybe", null, emptyList())
                assertEquals(2, q.dao.sendable().size)
                assertEquals(0, server.requestCount)

                // Back online: the sync sends the queue.
                assertEquals(SendResult.DONE, q.uploader.sendAll())

                assertTrue(q.dao.sendable().isEmpty())
                assertEquals(mapOf(next.toString() to "NEXT", inbox.toString() to "INBOX"), lists.toMap())
            }
        }
}
