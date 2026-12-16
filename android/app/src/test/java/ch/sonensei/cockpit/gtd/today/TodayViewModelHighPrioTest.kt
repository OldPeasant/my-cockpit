package ch.sonensei.cockpit.gtd.today

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdTask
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
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** Each Today section lists its open high-prio tasks first, oldest flag first; tasks keep their section. */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelHighPrioTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 10, 20)
    private val older = Instant.parse("2026-10-01T08:00:00Z")
    private val newer = Instant.parse("2026-10-10T08:00:00Z")
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")

    private val bill = GtdTask(id(1), "Pay the electricity bill", TaskList.NEXT, 0, 1, dueDate = today.minusDays(2))
    private val books = GtdTask(id(2), "Return library books", TaskList.NEXT, 1, 1, dueDate = today.minusDays(1), highPrioSince = newer)
    private val train = GtdTask(id(3), "Book the train", TaskList.NEXT, 2, 1, scheduledDate = today)
    private val permit = GtdTask(id(4), "Renew the parking permit", TaskList.NEXT, 3, 1, scheduledDate = today, highPrioSince = newer)
    private val photos = GtdTask(id(5), "Sort the photos", TaskList.NEXT, 4, 1, scheduledDate = today, highPrioSince = older)

    private val tasks =
        mockk<TaskRepository> {
            every { observe(TaskView.TODAY) } returns MutableStateFlow(Cached(listOf(bill, books), false, loadedAt))
            every { observe(TaskView.NEXT) } returns MutableStateFlow(Cached(listOf(train, permit, photos), false, loadedAt))
        }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `high prio comes first inside each section`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = TodayViewModel(tasks, contexts, mockk(), clock)
            backgroundScope.launch { vm.uiState.collect {} }

            assertEquals(
                mapOf(
                    TodaySectionKind.OVERDUE to listOf(books, bill),
                    TodaySectionKind.SCHEDULED to listOf(photos, permit, train),
                ),
                vm.uiState.value.sections
                    .associate { it.kind to it.tasks },
            )
        }
}
