package ch.sonensei.cockpit.gtd

import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdHarness
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.RefreshResult
import ch.sonensei.cockpit.gtd.data.RoutingDispatcher
import ch.sonensei.cockpit.gtd.data.TASKS
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.data.json
import ch.sonensei.cockpit.gtd.data.taskJson
import ch.sonensei.cockpit.gtd.data.taskPage
import ch.sonensei.cockpit.gtd.data.uuid
import ch.sonensei.cockpit.gtd.inbox.InboxViewModel
import ch.sonensei.cockpit.gtd.next.NextViewModel
import ch.sonensei.cockpit.gtd.today.TodaySectionKind
import ch.sonensei.cockpit.gtd.today.TodayViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

/**
 * The cached views (Inbox, Next Actions, Today) read from the Room cache when the server cannot be reached; the screens
 * built on that cache still list high prio first, oldest flag first, then "New today", and filters still apply
 * (SPEC.md §5.3 "High prio display", §9.3). Unlike the unit tests of each view model this goes through the real
 * repository and Room, after the server went away.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HighPrioOfflineViewsTest {
    private val dispatcher = RoutingDispatcher()
    private val server = MockWebServer().apply { this.dispatcher = this@HighPrioOfflineViewsTest.dispatcher }
    private lateinit var gtd: GtdHarness
    private var serverClosed = false

    private val home = GtdContext(UUID.fromString(uuid(80)), "@home", 0, 1)
    private val errands = GtdContext(UUID.fromString(uuid(81)), "@errands", 1, 1)
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val contexts =
        mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(listOf(home, errands), false, loadedAt)) }
    private val projects = mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.start()
        gtd = GtdHarness(server, dispatcher)
    }

    @After
    fun tearDown() {
        gtd.close()
        if (!serverClosed) server.close()
        Dispatchers.resetMain()
    }

    private fun flag(since: String) = ""","highPrio":true,"highPrioSince":"$since""""

    /** Loads [view] once while online, so its rows are in the cache. */
    private suspend fun cache(view: TaskView) = assertEquals(RefreshResult.Refreshed, gtd.tasks.refresh(view))

    /** From now on every load fails with a connection error: the repository reports offline and serves the cache. */
    private fun goOffline() {
        server.close()
        serverClosed = true
    }

    @Test
    fun `offline inbox starts with the oldest high-prio item`() =
        runBlocking {
            dispatcher.enqueue(
                "$TASKS|INBOX",
                json(
                    taskPage(
                        taskJson(1, "Call the plumber"),
                        taskJson(2, "Buy tiles", extra = flag("2026-10-19T08:00:00Z")),
                        taskJson(3, "Apply for the visa", extra = flag("2026-10-02T08:00:00+02:00")),
                    ),
                ),
            )
            cache(TaskView.INBOX)
            goOffline()

            val vm = InboxViewModel(mockk(), gtd.tasks, projects, contexts, mockk(), gtd.clock) { 1_000L }
            val state = withTimeout(TIMEOUT_MS) { vm.uiState.first { it.offline && it.tasks.size == 3 } }

            assertEquals(listOf("Apply for the visa", "Buy tiles", "Call the plumber"), state.tasks.map { it.title })
            assertEquals("Apply for the visa", state.current?.title)
        }

    @Test
    fun `offline next actions list high prio, then new today, then the rest, and a context filter still applies`() =
        runBlocking {
            dispatcher.enqueue(
                "$TASKS|NEXT",
                json(
                    taskPage(
                        taskJson(11, "Sort the photos", "NEXT", contextIds = listOf(uuid(80))),
                        taskJson(12, "Book the train", "NEXT", ""","releasedOn":"2026-10-20"""", listOf(uuid(80))),
                        taskJson(13, "Renew the passport", "NEXT", flag("2026-10-15T07:00:00Z"), listOf(uuid(80))),
                        taskJson(14, "Buy stamps", "NEXT", flag("2026-10-02T07:00:00Z"), listOf(uuid(81))),
                    ),
                ),
            )
            cache(TaskView.NEXT)
            goOffline()

            val vm = NextViewModel(gtd.tasks, contexts, mockk(), gtd.clock)
            val all = withTimeout(TIMEOUT_MS) { vm.uiState.first { it.offline && it.tasks.size == 4 } }
            assertEquals(listOf("Buy stamps", "Renew the passport", "Book the train", "Sort the photos"), all.tasks.map { it.title })

            vm.toggleContext(home.id)
            val filtered = withTimeout(TIMEOUT_MS) { vm.uiState.first { it.filter.contextId == home.id } }
            // The older high-prio "Buy stamps" is @errands: the @home filter hides it, high prio or not.
            assertEquals(listOf("Renew the passport", "Book the train", "Sort the photos"), filtered.tasks.map { it.title })
        }

    @Test
    fun `offline today lists high prio first inside each section`() =
        runBlocking {
            dispatcher.enqueue(
                "$TASKS|overdue",
                json(
                    taskPage(
                        taskJson(21, "Pay the electricity bill", "NEXT", ""","dueDate":"2026-10-18""""),
                        taskJson(22, "Return library books", "NEXT", ""","dueDate":"2026-10-19"""" + flag("2026-10-10T08:00:00Z")),
                    ),
                ),
            )
            dispatcher.enqueue(
                "$TASKS|today",
                json(
                    taskPage(
                        taskJson(23, "Water the plants", "NEXT", ""","dueDate":"2026-10-20""""),
                        taskJson(24, "Call the bank", "NEXT", ""","dueDate":"2026-10-20"""" + flag("2026-10-12T08:00:00Z")),
                        taskJson(25, "Renew the parking permit", "NEXT", ""","dueDate":"2026-10-20"""" + flag("2026-10-01T08:00:00Z")),
                    ),
                ),
            )
            cache(TaskView.TODAY)
            goOffline()

            val vm = TodayViewModel(gtd.tasks, contexts, mockk(), gtd.clock)
            val state = withTimeout(TIMEOUT_MS) { vm.uiState.first { it.offline && it.sections.sumOf { s -> s.tasks.size } == 5 } }

            assertEquals(
                mapOf(
                    TodaySectionKind.OVERDUE to listOf("Return library books", "Pay the electricity bill"),
                    TodaySectionKind.DUE to listOf("Renew the parking permit", "Call the bank", "Water the plants"),
                ),
                state.sections.associate { it.kind to it.tasks.map { task -> task.title } },
            )
        }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
