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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** The high prio toggle of the processing mode and the "more than 3" hint after it (SPEC.md §5.2). */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxHighPrioToggleTest {
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")
    private val plumber = GtdTask(UUID.fromString("00000000-0000-7000-8000-000000000001"), "Call the plumber", TaskList.INBOX, 0, 1)
    private val tasks =
        mockk<TaskRepository> {
            every { observe(TaskView.INBOX) } returns MutableStateFlow(Cached(listOf(plumber), false, loadedAt))
        }
    private val projects = mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val contexts = mockk<ContextRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)
    private val inbox = mockk<InboxRepository> { coEvery { process(any(), any(), any()) } returns ProcessResult.Processed }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(count: Int?) = InboxViewModel(inbox, tasks, projects, contexts, mockk(), clock, highPrioCount = { count }) { 1_000L }

    @Test
    fun `setting the flag sends it with the action and shows the hint above 3`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = vm(4)
            backgroundScope.launch { vm.uiState.collect {} }

            vm.setHighPrio(true)
            assertEquals(true, vm.uiState.value.clarification.highPrio)
            vm.choose(plumber.id, InboxActionKind.NEXT)

            coVerify { inbox.process(plumber, match { it.highPrio }, InboxAction.Next) }
            assertEquals(4, vm.uiState.value.highPrioHint)
            vm.dismissHighPrioHint(4)
            assertNull(vm.uiState.value.highPrioHint)
        }

    @Test
    fun `no hint at 3 or fewer, when the count fails, or for Someday`() =
        runTest(UnconfinedTestDispatcher()) {
            for ((count, kind) in listOf(3 to InboxActionKind.NEXT, null to InboxActionKind.NEXT, 9 to InboxActionKind.SOMEDAY)) {
                val vm = vm(count)
                backgroundScope.launch { vm.uiState.collect {} }
                vm.setHighPrio(true)
                vm.choose(plumber.id, kind)
                assertNull("$count $kind", vm.uiState.value.highPrioHint)
            }
        }

    @Test
    fun `patch carries highPrio only when it changed`() {
        val before = Clarification()
        assertNull(before.patchFrom(before))
        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(true))), before.copy(highPrio = true).patchFrom(before))
        assertEquals(
            JsonObject(mapOf("highPrio" to JsonPrimitive(false))),
            Clarification(highPrio = true).copy(highPrio = false).patchFrom(Clarification(highPrio = true)),
        )
        assertEquals(true, Clarification.of(plumber.copy(highPrioSince = loadedAt)).highPrio)
    }

    @Test
    fun `only Next, Waiting and Schedule keep the flag`() {
        val day = LocalDate.parse("2026-10-21")
        assertEquals(true, InboxAction.Next.keepsHighPrio())
        assertEquals(true, InboxAction.Waiting(null).keepsHighPrio())
        assertEquals(true, InboxAction.Schedule(day).keepsHighPrio())
        assertEquals(false, InboxAction.Someday.keepsHighPrio())
        assertEquals(false, InboxAction.Tickler(day).keepsHighPrio())
        assertEquals(false, InboxAction.Done.keepsHighPrio())
    }
}
