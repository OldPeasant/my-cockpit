package ch.sonensei.cockpit.gtd.next

import ch.sonensei.cockpit.core.settings.SettingsUpdateResult
import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.lists.Live
import ch.sonensei.cockpit.gtd.projects.Area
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
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** Next Actions: open high-prio tasks first (oldest flag first), then "New today", then the rest; filters still apply. */
@OptIn(ExperimentalCoroutinesApi::class)
class NextViewModelHighPrioTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 11, 23)
    private val loadedAt = Instant.parse("2026-11-23T06:00:00Z")
    private val home = GtdContext(id(80), "@home", 0, 1)
    private val errands = GtdContext(id(81), "@errands", 1, 1)

    private val call = GtdTask(id(1), "Call the dentist", TaskList.NEXT, 0, 1, contextIds = listOf(home.id))
    private val water = GtdTask(id(2), "Water the plants", TaskList.NEXT, 1, 1, contextIds = listOf(home.id), releasedOn = today)
    private val stamps =
        GtdTask(
            id(3),
            "Buy stamps",
            TaskList.NEXT,
            2,
            1,
            contextIds = listOf(errands.id),
            highPrioSince = Instant.parse("2026-11-01T08:00:00Z"),
        )
    private val tax =
        GtdTask(
            id(4),
            "File the tax return",
            TaskList.NEXT,
            3,
            1,
            contextIds = listOf(home.id),
            highPrioSince = Instant.parse("2026-11-20T08:00:00Z"),
        )

    private val tasks =
        mockk<TaskRepository> {
            every { observe(TaskView.NEXT) } returns MutableStateFlow(Cached(listOf(call, water, stamps, tax), false, loadedAt))
        }
    private val contexts =
        mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(listOf(home, errands), false, loadedAt)) }
    private val projects = MutableStateFlow(Cached(emptyList<GtdProject>(), offline = false, refreshedAt = loadedAt))
    private val areas = MutableStateFlow(Live(emptyList<Area>()))
    private val stored = MutableStateFlow<List<String>?>(emptyList())
    private val settings =
        PresetSettings(
            texts = stored,
            ensureLoaded = {},
            current = { stored.value },
            store = { texts ->
                stored.value = texts
                SettingsUpdateResult.Updated
            },
        )
    private val clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend (NextViewModel) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = NextViewModel(tasks, contexts, mockk(), clock, projects, areas, settings)
            backgroundScope.launch { viewModel.uiState.collect {} }
            block(viewModel)
        }

    @Test
    fun `high prio comes first oldest flag first, then new today, then the rest`() =
        test { vm ->
            assertEquals(listOf(stamps, tax, water, call), vm.uiState.value.tasks)
        }

    @Test
    fun `a context filter still hides a high-prio task of another context`() =
        test { vm ->
            vm.toggleContext(home.id)
            assertEquals(listOf(tax, water, call), vm.uiState.value.tasks)
        }
}
