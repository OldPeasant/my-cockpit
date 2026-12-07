package ch.sonensei.cockpit.gtd.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.next.TaskCompletionRepository
import ch.sonensei.cockpit.gtd.next.TaskListTags
import ch.sonensei.cockpit.ui.theme.CockpitTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** Today rows show their task's project like Next does (task and-next-row-project). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TodayProjectTitlesTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 10, 20)
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val computer = GtdContext(id(81), "@computer", 0, 1)
    private val relaunch = GtdProject(id(50), "Website relaunch", ProjectStatus.ACTIVE, false, 1)
    private val finished = GtdProject(id(52), "Tax return 2025", ProjectStatus.COMPLETED, false, 1)
    private val overdue =
        GtdTask(
            id(1),
            "Fix the broken links",
            TaskList.NEXT,
            0,
            1,
            projectId = relaunch.id,
            contextIds = listOf(computer.id),
            timeEstimateMin = 15,
            dueDate = today.minusDays(1),
        )
    private val scheduled = GtdTask(id(3), "Book the train", TaskList.NEXT, 2, 1, scheduledDate = today)
    private val orphan = GtdTask(id(4), "File the receipts", TaskList.NEXT, 3, 1, projectId = id(99), scheduledDate = today)

    private val todayFlow = MutableStateFlow(Cached(listOf(overdue), offline = false, refreshedAt = loadedAt))
    private val nextFlow = MutableStateFlow(Cached(listOf(overdue, scheduled, orphan), offline = false, refreshedAt = loadedAt))
    private val tasks =
        mockk<TaskRepository> {
            every { observe(TaskView.TODAY) } returns todayFlow
            every { observe(TaskView.NEXT) } returns nextFlow
        }
    private val contextFlow = MutableStateFlow(Cached(listOf(computer), false, loadedAt))
    private val contexts = mockk<ContextRepository> { every { observe() } returns contextFlow }
    private val completion = mockk<TaskCompletionRepository>()
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)
    private val projects = MutableSharedFlow<Cached<List<GtdProject>>>(replay = 1)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun cached(vararg list: GtdProject) = Cached(list.toList(), offline = false, refreshedAt = loadedAt)

    private fun test(block: suspend (TodayViewModel) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = TodayViewModel(tasks, contexts, completion, clock, projects)
            backgroundScope.launch { viewModel.uiState.collect {} }
            block(viewModel)
        }

    @Test
    fun `the sections show before the projects are loaded, without titles`() =
        test { vm ->
            assertEquals(
                listOf(overdue),
                vm.uiState.value.sections
                    .first { it.kind == TodaySectionKind.OVERDUE }
                    .tasks,
            )
            assertEquals(emptyMap<UUID, String>(), vm.uiState.value.projectTitles)
        }

    @Test
    fun `every cached project has its title, also a completed one, and a rename updates it`() =
        test { vm ->
            projects.emit(cached(relaunch, finished))
            assertEquals(mapOf(relaunch.id to "Website relaunch", finished.id to "Tax return 2025"), vm.uiState.value.projectTitles)
            projects.emit(cached(relaunch.copy(title = "Shop relaunch", version = 2), finished))
            assertEquals("Shop relaunch", vm.uiState.value.projectTitles[relaunch.id])
        }

    @Test
    fun `without a projects source there are no titles`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = TodayViewModel(tasks, contexts, completion, clock)
            backgroundScope.launch { vm.uiState.collect {} }
            assertEquals(emptyMap<UUID, String>(), vm.uiState.value.projectTitles)
            assertEquals(
                TodaySectionKind.entries.filter { it != TodaySectionKind.DUE },
                vm.uiState.value.sections
                    .map { it.kind },
            )
        }

    private var state by mutableStateOf(TodayUiState())

    private fun show() =
        composeRule.setContent {
            CockpitTheme { TodayContent(state, TodayCallbacks(complete = {}, undo = {}, dismiss = {}, retry = {})) }
        }

    private fun project(task: GtdTask) = composeRule.onNodeWithTag(TaskListTags.project(task.id), useUnmergedTree = true)

    @Test
    fun `a Today row shows its project, a row without or with an uncached project shows none`() {
        state =
            TodayUiState(
                sections =
                    listOf(
                        TodaySection(TodaySectionKind.OVERDUE, listOf(overdue)),
                        TodaySection(TodaySectionKind.SCHEDULED, listOf(scheduled, orphan)),
                    ),
                contexts = listOf(computer),
                projectTitles = mapOf(relaunch.id to "Website relaunch"),
                refreshedAt = loadedAt,
                today = today,
            )
        show()
        project(overdue).assertIsDisplayed().assertTextEquals("Website relaunch")
        composeRule.onNodeWithText("@computer   15 min", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("1 day overdue", useUnmergedTree = true).assertIsDisplayed()
        project(scheduled).assertDoesNotExist()
        project(orphan).assertDoesNotExist()
        composeRule.onNodeWithText(id(99).toString(), substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `renaming a project in the cache updates the Today row through the view model`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = TodayViewModel(tasks, contexts, completion, clock, projects)
            backgroundScope.launch { vm.uiState.collect { state = it } }
            show()
            project(overdue).assertDoesNotExist()

            projects.emit(cached(relaunch))
            project(overdue).assertTextEquals("Website relaunch")

            projects.emit(cached(relaunch.copy(title = "Shop relaunch", version = 2)))
            project(overdue).assertTextEquals("Shop relaunch")
            composeRule.onNodeWithText("Website relaunch", useUnmergedTree = true).assertDoesNotExist()

            projects.emit(cached(finished))
            project(overdue).assertDoesNotExist()
        }
}
