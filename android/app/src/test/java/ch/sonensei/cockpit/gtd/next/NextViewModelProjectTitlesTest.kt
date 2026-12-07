package ch.sonensei.cockpit.gtd.next

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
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

/** The project titles the Next rows show (task and-next-row-project). */
@OptIn(ExperimentalCoroutinesApi::class)
class NextViewModelProjectTitlesTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val relaunch = GtdProject(id(50), "Website relaunch", ProjectStatus.ACTIVE, false, 1)
    private val paused = GtdProject(id(51), "Garden shed", ProjectStatus.ON_HOLD, false, 1)
    private val finished = GtdProject(id(52), "Tax return 2025", ProjectStatus.COMPLETED, false, 1)
    private val draft = GtdTask(id(1), "Draft the landing page", TaskList.NEXT, 0, 1, projectId = relaunch.id)

    private val nextFlow = MutableStateFlow(Cached(listOf(draft), offline = false, refreshedAt = loadedAt))
    private val tasks = mockk<TaskRepository> { every { observe(TaskView.NEXT) } returns nextFlow }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val completion = mockk<TaskCompletionRepository>()
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)
    private val projects = MutableSharedFlow<Cached<List<GtdProject>>>(replay = 1)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend (NextViewModel) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = NextViewModel(tasks, contexts, completion, clock, projects)
            backgroundScope.launch { viewModel.uiState.collect {} }
            block(viewModel)
        }

    private fun cached(vararg list: GtdProject) = Cached(list.toList(), offline = false, refreshedAt = loadedAt)

    @Test
    fun `the tasks show before the projects are loaded, without titles`() =
        test { vm ->
            assertEquals(listOf(draft), vm.uiState.value.tasks)
            assertEquals(emptyMap<UUID, String>(), vm.uiState.value.projectTitles)
        }

    @Test
    fun `every cached project has its title, whatever its status, while only active ones can be chosen`() =
        test { vm ->
            projects.emit(cached(relaunch, paused, finished))
            assertEquals(
                mapOf(relaunch.id to "Website relaunch", paused.id to "Garden shed", finished.id to "Tax return 2025"),
                vm.uiState.value.projectTitles,
            )
            assertEquals(listOf(relaunch), vm.uiState.value.projects)
        }

    @Test
    fun `renaming a project updates its title`() =
        test { vm ->
            projects.emit(cached(relaunch))
            assertEquals("Website relaunch", vm.uiState.value.projectTitles[relaunch.id])
            projects.emit(cached(relaunch.copy(title = "Shop relaunch", version = 2)))
            assertEquals("Shop relaunch", vm.uiState.value.projectTitles[relaunch.id])
        }

    @Test
    fun `a project gone from the cache loses its title`() =
        test { vm ->
            projects.emit(cached(relaunch, paused))
            projects.emit(cached(paused))
            assertEquals(mapOf(paused.id to "Garden shed"), vm.uiState.value.projectTitles)
            assertEquals(listOf(draft), vm.uiState.value.tasks)
        }

    @Test
    fun `without a projects source there are no titles`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = NextViewModel(tasks, contexts, completion, clock)
            backgroundScope.launch { vm.uiState.collect {} }
            assertEquals(emptyMap<UUID, String>(), vm.uiState.value.projectTitles)
            assertEquals(listOf(draft), vm.uiState.value.tasks)
        }
}
