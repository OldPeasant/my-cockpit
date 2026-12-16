package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.gtd.data.Cached
import ch.sonensei.cockpit.gtd.data.ContextCreation
import ch.sonensei.cockpit.gtd.data.ContextRepository
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectRepository
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.data.TaskRepository
import ch.sonensei.cockpit.gtd.data.TaskView
import ch.sonensei.cockpit.gtd.next.TaskCompletionRepository
import ch.sonensei.cockpit.gtd.task.NewContextError
import ch.sonensei.cockpit.gtd.task.NewContextState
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** "New context…" of the Inbox contexts row: create (or find) the context and select it on the processed item. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxNewContextViewModelTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val first = GtdTask(id(1), "Call the plumber", TaskList.INBOX, 0, 1)
    private val second = GtdTask(id(2), "Buy tiles", TaskList.INBOX, 1, 1)
    private val home = GtdContext(id(80), "@home", 0, 1)
    private val garage = GtdContext(id(81), "@garage", 1, 1)
    private val loadedAt = Instant.parse("2026-10-20T09:00:00Z")

    private val inboxFlow = MutableStateFlow(Cached(listOf(first, second), offline = false, refreshedAt = loadedAt))
    private val contextFlow = MutableStateFlow(Cached(listOf(home), false, loadedAt))
    private val inbox = mockk<InboxRepository>()
    private val tasks = mockk<TaskRepository> { every { observe(TaskView.INBOX) } returns inboxFlow }
    private val projects = mockk<ProjectRepository> { every { observe() } returns MutableStateFlow(Cached(emptyList(), false, loadedAt)) }
    private val contexts = mockk<ContextRepository> { every { observe() } returns contextFlow }
    private val completion = mockk<TaskCompletionRepository>()
    private val clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { inbox.process(any(), any(), any()) } returns ProcessResult.Processed
        coEvery { contexts.create(any(), any()) } returns ContextCreation.Created(garage)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend (InboxViewModel) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = InboxViewModel(inbox, tasks, projects, contexts, completion, clock) { 0L }
            backgroundScope.launch { viewModel.uiState.collect {} }
            viewModel.startProcessing()
            block(viewModel)
        }

    private fun InboxViewModel.typed(name: String) {
        openNewContext()
        editNewContext(name)
    }

    @Test
    fun `confirm is disabled and creates nothing while the name is blank or only at`() =
        test { vm ->
            listOf("", "  ", "@", " @ ").forEach { name ->
                vm.typed(name)
                assertFalse(
                    name,
                    vm.uiState.value.newContext!!
                        .canConfirm,
                )
                vm.confirmNewContext()
            }
            coVerify(exactly = 0) { contexts.create(any(), any()) }
        }

    @Test
    fun `a created context is selected on the processed item and shown in the row`() =
        test { vm ->
            vm.typed("@garage")
            vm.confirmNewContext()

            coVerify { contexts.create("@garage", listOf(home)) }
            val state = vm.uiState.value
            assertNull(state.newContext)
            assertEquals(listOf(garage.id), state.clarification.contextIds)
            assertEquals(listOf(home, garage), state.contexts)

            contextFlow.value = Cached(listOf(home, garage), false, loadedAt)
            assertEquals("no duplicate once the cache has it", listOf(home, garage), vm.uiState.value.contexts)
        }

    @Test
    fun `the selection goes with the item when it is processed`() =
        test { vm ->
            vm.typed("@garage")
            vm.confirmNewContext()
            vm.choose(first.id, InboxActionKind.NEXT)

            coVerify { inbox.process(first, match { it.contextIds == listOf(garage.id) }, InboxAction.Next) }
        }

    @Test
    fun `an existing context is selected once, without a duplicate chip`() =
        test { vm ->
            coEvery { contexts.create(any(), any()) } returns ContextCreation.Existing(home)
            vm.toggleContext(home.id)
            vm.typed("HOME")
            vm.confirmNewContext()

            val state = vm.uiState.value
            assertNull(state.newContext)
            assertEquals(listOf(home.id), state.clarification.contextIds)
            assertEquals(listOf(home), state.contexts)
        }

    @Test
    fun `offline keeps the typed name, shows an error and selects nothing`() =
        test { vm ->
            coEvery { contexts.create(any(), any()) } returns ContextCreation.Offline
            vm.typed("@garage")
            vm.confirmNewContext()

            val state = vm.uiState.value
            assertEquals(NewContextState(name = "@garage", error = NewContextError.Offline), state.newContext)
            assertEquals(emptyList<UUID>(), state.clarification.contextIds)
            assertEquals(listOf(home), state.contexts)
        }

    @Test
    fun `a refused name shows its status until the name is edited`() =
        test { vm ->
            coEvery { contexts.create(any(), any()) } returns ContextCreation.Failed(400)
            vm.typed("@garage")
            vm.confirmNewContext()
            assertEquals(
                NewContextError.Failed(400),
                vm.uiState.value.newContext
                    ?.error,
            )

            vm.editNewContext("@garage!")
            assertEquals(NewContextState(name = "@garage!"), vm.uiState.value.newContext)
        }

    @Test
    fun `the server's message and an unreadable answer reach the dialog with the name kept`() =
        test { vm ->
            coEvery { contexts.create(any(), any()) } returns ContextCreation.Failed(400, "must be at most 100 characters")
            vm.typed("@garage")
            vm.confirmNewContext()
            assertEquals(
                NewContextState(name = "@garage", error = NewContextError.Failed(400, "must be at most 100 characters")),
                vm.uiState.value.newContext,
            )

            coEvery { contexts.create(any(), any()) } returns ContextCreation.Failed(null)
            vm.confirmNewContext()
            assertEquals(NewContextState(name = "@garage", error = NewContextError.Failed(null)), vm.uiState.value.newContext)
            assertEquals(emptyList<UUID>(), vm.uiState.value.clarification.contextIds)
        }

    @Test
    fun `the dialog cannot open offline and closes on dismiss`() =
        test { vm ->
            inboxFlow.value = inboxFlow.value.copy(offline = true)
            vm.openNewContext()
            assertNull(vm.uiState.value.newContext)

            inboxFlow.value = inboxFlow.value.copy(offline = false)
            vm.openNewContext()
            assertEquals(NewContextState(), vm.uiState.value.newContext)
            vm.dismissNewContext()
            assertNull(vm.uiState.value.newContext)
        }

    @Test
    fun `the dialog belongs to the item it was opened on`() =
        test { vm ->
            vm.typed("@garage")
            inboxFlow.value = inboxFlow.value.copy(data = listOf(second))

            assertNull(vm.uiState.value.newContext)
        }
}
