package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** The inbox queue starts with its open high-prio items, oldest flag first, so the current item is one of them. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelHighPrioTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val plumber = GtdTask(id(1), "Call the plumber", TaskList.INBOX, 0, 1)
    private val tiles = GtdTask(id(2), "Buy tiles", TaskList.INBOX, 1, 1, highPrioSince = Instant.parse("2026-10-19T08:00:00Z"))
    private val visa = GtdTask(id(3), "Apply for the visa", TaskList.INBOX, 2, 1, highPrioSince = Instant.parse("2026-10-02T08:00:00Z"))

    private val tasks =
        mockk<TaskRepository> {
            every { observe(TaskView.INBOX) } returns MutableStateFlow(Cached(listOf(plumber, tiles, visa), false, loadedAt))
        }
    private val projects = mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `high prio items come first and the oldest flag is the current item`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = InboxViewModel(mockk(), tasks, projects, contexts, mockk(), clock) { 1_000L }
            backgroundScope.launch { vm.uiState.collect {} }

            assertEquals(listOf(visa, tiles, plumber), vm.uiState.value.tasks)
            assertEquals(visa, vm.uiState.value.current)
        }
}
