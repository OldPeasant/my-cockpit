package ch.sonensei.cockpit.gtd.data

import ch.sonensei.cockpit.core.network.generated.apis.DashboardApi
import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** The open high-prio count behind the "more than 3" hint (SPEC.md §5.2): the dashboard total, `null` on any failure. */
class HighPrioCounterTest {
    private val server = MockWebServer()
    private lateinit var counter: DashboardHighPrioCounter

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(Serializer.kotlinxSerializationJson.asConverterFactory("application/json".toMediaType()))
                .build()
        counter = DashboardHighPrioCounter(retrofit.create(DashboardApi::class.java))
    }

    @After
    fun tearDown() = server.close()

    private fun summary(highPrio: String?) =
        json(
            """{"date":"2026-11-02","generatedAt":"2026-11-02T08:30:00Z","timeZone":"Europe/Zurich"""" +
                (highPrio?.let { ""","highPrio":$it""" } ?: "") + "}",
        )

    @Test
    fun `asks only for the highPrio section with one item and returns its total`() {
        server.enqueue(summary("""{"available":true,"items":[],"total":4}"""))

        assertEquals(4, runBlocking { counter.openHighPrioCount() })

        val request = server.takeRequest()
        assertEquals("/api/v1/dashboard/summary", request.url.encodedPath)
        assertEquals("highPrio", request.url.queryParameter("sections"))
        assertEquals("1", request.url.queryParameter("limit"))
    }

    @Test
    fun `an error status, a malformed answer or a missing section count as unknown`() {
        server.enqueue(status(500))
        server.enqueue(json("""{"date":"not a date"}"""))
        server.enqueue(summary(null))

        repeat(3) { assertNull("answer $it", runBlocking { counter.openHighPrioCount() }) }
    }

    @Test
    fun `an unreachable server counts as unknown`() {
        server.close()

        assertNull(runBlocking { counter.openHighPrioCount() })
    }

    @Test
    fun `a cancelled count is not swallowed as unknown`() {
        val api = mockk<DashboardApi> { coEvery { getDashboardSummary(any(), any()) } throws CancellationException("screen closed") }

        assertThrows(CancellationException::class.java) { runBlocking { DashboardHighPrioCounter(api).openHighPrioCount() } }
    }

    @Test
    fun `the hint is due only above 3`() =
        runBlocking {
            assertEquals(4, highPrioHint { 4 })
            assertEquals(12, highPrioHint { 12 })
            assertNull(highPrioHint { 3 })
            assertNull(highPrioHint { 0 })
            assertNull(highPrioHint { null })
        }
}
