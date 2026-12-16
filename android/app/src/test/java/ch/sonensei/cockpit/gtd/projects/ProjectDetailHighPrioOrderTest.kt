package ch.sonensei.cockpit.gtd.projects

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.lists.ActionOutcome
import ch.sonensei.cockpit.gtd.lists.Live
import ch.sonensei.cockpit.gtd.lists.TaskListsRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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

/** Project detail keeps the project's manual order: high-prio tasks only get the badge, they do not move (SPEC.md §5.3). */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectDetailHighPrioOrderTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val book = GtdTask(id(1), "Book the flights", TaskList.NEXT, 0, 1, projectId = id(10))
    private val hotel =
        GtdTask(id(2), "Compare hotels", TaskList.NEXT, 1, 1, projectId = id(10), highPrioSince = Instant.parse("2026-10-18T08:00:00Z"))
    private val visa =
        GtdTask(id(3), "Apply for the visa", TaskList.NEXT, 2, 1, projectId = id(10), highPrioSince = Instant.parse("2026-10-02T08:00:00Z"))
    private val holiday = GtdProject(id(10), "Plan holiday", ProjectStatus.ACTIVE, stalled = false, version = 2, nextTaskId = book.id)

    private val projects =
        mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(listOf(holiday), false, loadedAt)) }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val lists =
        mockk<TaskListsRepository> { every { observeProject(any(), any()) } returns MutableStateFlow(Live(listOf(book, hotel, visa))) }
    private val work = mockk<ProjectWorkRepository> { every { observeAreas(any()) } returns MutableStateFlow(Live(emptyList<Area>())) }
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.(ProjectsViewModel) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = ProjectsViewModel(projects, contexts, lists, work, clock)
            backgroundScope.launch { viewModel.uiState.collect {} }
            block(viewModel)
        }

    /** The open project's tasks as the detail shows them. */
    private fun shown(vm: ProjectsViewModel): List<GtdTask> = checkNotNull(vm.uiState.value.detail).tasks

    @Test
    fun `high-prio tasks stay where the project's order puts them`() =
        test { vm ->
            vm.open(holiday)

            // Not high prio first, not oldest flag first: exactly the order the server gave.
            assertEquals(listOf(book, hotel, visa), shown(vm))
        }

    @Test
    fun `a manual reorder is shown as dragged, also with high-prio tasks below normal ones`() =
        test { vm ->
            coEvery { work.reorder(holiday.id, any()) } returns ActionOutcome.DONE
            vm.open(holiday)

            // The newer flag above the older one, a normal task in between: the user's order, not the high-prio order.
            vm.reorder(listOf(hotel.id, book.id, visa.id))
            assertEquals(listOf(hotel, book, visa), shown(vm))

            // Both flagged tasks dragged below the normal one.
            vm.reorder(listOf(book.id, visa.id, hotel.id))
            assertEquals(listOf(book, visa, hotel), shown(vm))
        }
}
