package ch.sonensei.cockpit.gtd.lists

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.next.TaskCompletionRepository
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

/** Waiting For, Scheduled and Tickler show open high-prio tasks first, oldest flag first (SPEC.md §5.3). */
@OptIn(ExperimentalCoroutinesApi::class)
class HighPrioListViewModelsTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 11, 23)
    private val older = Instant.parse("2026-11-01T08:00:00Z")
    private val newer = Instant.parse("2026-11-20T08:00:00Z")

    private val quote = GtdTask(id(1), "Quote", TaskList.WAITING, 0, 1, waitingSince = today.minusDays(20))
    private val parcel = GtdTask(id(2), "Parcel", TaskList.WAITING, 1, 1, waitingSince = today.minusDays(2), highPrioSince = newer)
    private val contract = GtdTask(id(3), "Contract", TaskList.WAITING, 2, 1, highPrioSince = older)

    private val train = GtdTask(id(4), "Book the train", TaskList.SCHEDULED, 0, 1, scheduledDate = today.plusDays(1))
    private val permit =
        GtdTask(id(5), "Renew the parking permit", TaskList.SCHEDULED, 1, 1, scheduledDate = today.plusDays(9), highPrioSince = older)

    private val passport = GtdTask(id(6), "Renew passport", TaskList.INBOX, 0, 1, ticklerDate = today.plusDays(1))
    private val tyres = GtdTask(id(7), "Change winter tyres", TaskList.NEXT, 1, 1, ticklerDate = today.plusDays(21), highPrioSince = older)

    private val repository =
        mockk<TaskListsRepository> {
            every { observe(TaskList.WAITING, any()) } returns MutableStateFlow(Live(listOf(quote, parcel, contract)))
            every { observe(TaskList.SCHEDULED, any()) } returns MutableStateFlow(Live(listOf(train, permit)))
            every { observeTickler(any(), any()) } returns MutableStateFlow(Live(listOf(passport, tyres)))
        }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, null)) }
    private val completion = mockk<TaskCompletionRepository>()
    private val clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun shown(viewModel: LiveTaskListViewModel): List<GtdTask> {
        var tasks = emptyList<GtdTask>()
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.launch { viewModel.uiState.collect {} }
            tasks = viewModel.uiState.value.tasks
        }
        return tasks
    }

    @Test
    fun `waiting for lists high prio first, then longest waiting`() {
        assertEquals(listOf(contract, parcel, quote), shown(WaitingViewModel(repository, contexts, completion, clock)))
    }

    @Test
    fun `scheduled lists high prio first, then earliest date`() {
        assertEquals(listOf(permit, train), shown(ScheduledViewModel(repository, contexts, completion, clock)))
    }

    @Test
    fun `tickler lists high prio first, then earliest tickler date`() {
        assertEquals(listOf(tyres, passport), shown(TicklerViewModel(repository, contexts, completion, clock)))
    }
}
