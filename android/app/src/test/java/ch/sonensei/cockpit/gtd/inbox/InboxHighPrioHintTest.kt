package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** When the Inbox asks for the high-prio count and keeps the hint (SPEC.md §5.2); complements [InboxHighPrioToggleTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxHighPrioHintTest {
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val plumber = GtdTask(UUID.fromString("00000000-0000-7000-8000-000000000001"), "Call the plumber", TaskList.INBOX, 0, 1)
    private val flagged = plumber.copy(highPrioSince = loadedAt)
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)
    private val projects = mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private var counted = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(
        item: GtdTask,
        result: ProcessResult,
        count: Int? = 7,
    ): Pair<InboxRepository, InboxViewModel> {
        val tasks =
            mockk<TaskRepository> {
                every { observe(TaskView.INBOX) } returns
                    MutableStateFlow(Cached(listOf(item), false, loadedAt))
            }
        val inbox = mockk<InboxRepository> { coEvery { process(any(), any(), any()) } returns result }
        val vm =
            InboxViewModel(inbox, tasks, projects, contexts, mockk(), clock, highPrioCount = {
                counted++
                count
            }) { 1_000L }
        backgroundScope.launch { vm.uiState.collect {} }
        return inbox to vm
    }

    @Test
    fun `an item that already had the flag shows no hint and is not counted`() =
        runTest(UnconfinedTestDispatcher()) {
            val (inbox, vm) = vm(flagged, ProcessResult.Processed)
            assertEquals(true, vm.uiState.value.clarification.highPrio)

            vm.choose(flagged.id, InboxActionKind.NEXT)

            coVerify { inbox.process(flagged, match { it.highPrio }, InboxAction.Next) }
            assertNull(vm.uiState.value.highPrioHint)
            assertEquals(0, counted)
        }

    @Test
    fun `a failed action shows no hint and is not counted`() =
        runTest(UnconfinedTestDispatcher()) {
            for (result in listOf(ProcessResult.Offline, ProcessResult.Conflict, ProcessResult.Rejected(400))) {
                val (_, vm) = vm(plumber, result)
                vm.setHighPrio(true)
                vm.choose(plumber.id, InboxActionKind.NEXT)
                assertNull("$result", vm.uiState.value.highPrioHint)
            }
            assertEquals(0, counted)
        }

    @Test
    fun `done with the flag set shows no hint`() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, vm) = vm(plumber, ProcessResult.Processed)
            vm.setHighPrio(true)
            vm.choose(plumber.id, InboxActionKind.DONE)

            assertNull(vm.uiState.value.highPrioHint)
            assertEquals(0, counted)
        }

    @Test
    fun `without setting the flag nothing is counted`() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, vm) = vm(plumber, ProcessResult.Processed)
            vm.choose(plumber.id, InboxActionKind.NEXT)

            assertNull(vm.uiState.value.highPrioHint)
            assertEquals(0, counted)
        }

    @Test
    fun `dismissing another count keeps the hint`() =
        runTest(UnconfinedTestDispatcher()) {
            val (_, vm) = vm(plumber, ProcessResult.Processed, count = 6)
            vm.setHighPrio(true)
            vm.choose(plumber.id, InboxActionKind.NEXT)
            assertEquals(6, vm.uiState.value.highPrioHint)

            vm.dismissHighPrioHint(5)
            assertEquals(6, vm.uiState.value.highPrioHint)
            vm.dismissHighPrioHint(6)
            assertNull(vm.uiState.value.highPrioHint)
        }

    @Test
    fun `the flag can be switched off again before the action`() =
        runTest(UnconfinedTestDispatcher()) {
            val (inbox, vm) = vm(plumber, ProcessResult.Processed)
            vm.setHighPrio(true)
            vm.setHighPrio(false)
            vm.choose(plumber.id, InboxActionKind.NEXT)

            coVerify { inbox.process(plumber, match { !it.highPrio }, InboxAction.Next) }
            assertNull(vm.uiState.value.highPrioHint)
        }
}
