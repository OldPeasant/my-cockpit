package ch.sonensei.cockpit.gtd.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.next.newTodayFirst
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** The Room cache keeps `highPrioSince`, so cached lists sort high prio first offline too (SPEC.md §5.3, §9.3). */
@RunWith(AndroidJUnit4::class)
class HighPrioCacheTest {
    private val dispatcher = RoutingDispatcher()
    private val server = MockWebServer().apply { this.dispatcher = this@HighPrioCacheTest.dispatcher }
    private lateinit var gtd: GtdHarness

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

    @Test
    fun `cached next actions keep highPrioSince and sort the same way offline`() =
        runBlocking {
            val today = LocalDate.of(2026, 10, 20)
            dispatcher.enqueue(
                "$TASKS|NEXT",
                json(
                    taskPage(
                        taskJson(1, "Sort the photos", "NEXT"),
                        taskJson(2, "Book the train", "NEXT", ""","releasedOn":"2026-10-20""""),
                        taskJson(3, "Renew the passport", "NEXT", ""","highPrio":true,"highPrioSince":"2026-10-15T07:00:00Z""""),
                        taskJson(4, "File the tax return", "NEXT", ""","highPrio":true,"highPrioSince":"2026-10-02T09:00:00+02:00""""),
                    ),
                ),
            )
            assertEquals(RefreshResult.Refreshed, gtd.tasks.refresh(TaskView.NEXT))
            val online = gtd.tasks.observe(TaskView.NEXT).first()

            // The rows as Room stored them: what the screens read when there is no connection.
            val offline =
                gtd.dao
                    .observeTasks("NEXT")
                    .first()
                    .map { it.toDomain() }

            assertEquals(online.data, offline)
            assertEquals(Instant.parse("2026-10-02T07:00:00Z"), offline.first { it.position == 4 }.highPrioSince)
            assertEquals(Instant.parse("2026-10-15T07:00:00Z"), offline.first { it.position == 3 }.highPrioSince)
            assertNull(offline.first { it.position == 1 }.highPrioSince)
            assertEquals(
                listOf("File the tax return", "Renew the passport", "Book the train", "Sort the photos"),
                newTodayFirst(offline, today).map { it.title },
            )
        }
}
