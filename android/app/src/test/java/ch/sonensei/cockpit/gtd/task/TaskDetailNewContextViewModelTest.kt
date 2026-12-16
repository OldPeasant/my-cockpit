package ch.sonensei.cockpit.gtd.task

import ch.sonensei.cockpit.gtd.data.ContextCreation
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

/** "New context…" of the task detail contexts picker: create (or find) the context and select it in the draft. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailNewContextViewModelTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val home = GtdContext(id(80), "@home", 0, 1)
    private val garage = GtdContext(id(81), "@garage", 1, 1)
    private val task = GtdTask(id(1), "Fix the bike", TaskList.NEXT, 0, version = 3)
    private val source = FakeTaskDetailSource(TaskDetail(task))
    private val contexts = MutableStateFlow(listOf(home))

    /** The calls to "create", with the contexts the view model knew. */
    private val calls = mutableListOf<Pair<String, List<GtdContext>>>()
    private var answer: suspend (String) -> ContextCreation = { ContextCreation.Created(garage) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): TaskDetailViewModel {
        val vm =
            TaskDetailViewModel(source, flowOf(emptyList()), contexts, flowOf(null), createContext = { name, known ->
                calls += name to known
                answer(name)
            }).also { it.open(task.id) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun TestScope.editing() = viewModel().also { it.startEditing() }

    private fun TaskDetailViewModel.typed(name: String) {
        openNewContext()
        editNewContext(name)
    }

    @Test
    fun `the dialog opens only while editing`() =
        runTest {
            val vm = viewModel()
            vm.openNewContext()
            assertNull(vm.uiState.value.newContext)

            vm.startEditing()
            vm.openNewContext()
            assertEquals(NewContextState(), vm.uiState.value.newContext)
        }

    @Test
    fun `confirm is disabled and does nothing while the name is blank or only at`() =
        runTest {
            val vm = editing()
            listOf("", "   ", "@", " @ ").forEach { name ->
                vm.typed(name)
                assertFalse(
                    name,
                    vm.uiState.value.newContext!!
                        .canConfirm,
                )
                vm.confirmNewContext()
            }
            assertTrue(calls.isEmpty())
            assertEquals(
                " @ ",
                vm.uiState.value.newContext
                    ?.name,
            )
        }

    @Test
    fun `a created context is selected in the draft, shown in the picker and saved with the task`() =
        runTest {
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()

            assertEquals(listOf("@garage" to listOf(home)), calls)
            val state = vm.uiState.value
            assertNull(state.newContext)
            assertEquals(listOf(garage.id), state.draft?.contextIds?.toList())
            assertEquals(listOf(home, garage), state.contexts)
            assertTrue("selecting is not saving", source.updates.isEmpty())

            vm.save()
            val (_, patch) = source.updates.single()
            assertEquals(JsonArray(listOf(JsonPrimitive(garage.id.toString()))), patch["contextIds"])
        }

    @Test
    fun `the picker shows the created context once after the cached list has it`() =
        runTest {
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()
            contexts.value = listOf(home, garage)

            assertEquals(listOf(home, garage), vm.uiState.value.contexts)
        }

    @Test
    fun `an existing context is selected without a duplicate in the picker`() =
        runTest {
            answer = { ContextCreation.Existing(home) }
            val vm = editing()
            vm.typed("HOME")
            vm.confirmNewContext()

            val state = vm.uiState.value
            assertNull(state.newContext)
            assertEquals(listOf(home.id), state.draft?.contextIds?.toList())
            assertEquals(listOf(home), state.contexts)
        }

    @Test
    fun `an already selected existing context stays selected once`() =
        runTest {
            answer = { ContextCreation.Existing(home) }
            val vm = editing()
            vm.edit { it.copy(contextIds = setOf(home.id)) }
            vm.typed("@home")
            vm.confirmNewContext()

            assertEquals(
                listOf(home.id),
                vm.uiState.value.draft
                    ?.contextIds
                    ?.toList(),
            )
        }

    @Test
    fun `offline keeps the typed name, shows an error and selects nothing`() =
        runTest {
            answer = { ContextCreation.Offline }
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()

            val state = vm.uiState.value
            assertEquals(NewContextState(name = "@garage", error = NewContextError.Offline), state.newContext)
            assertTrue(state.draft!!.contextIds.isEmpty())
            assertEquals(listOf(home), state.contexts)
        }

    @Test
    fun `a refused name shows its status and typing again clears the error for a retry`() =
        runTest {
            answer = { ContextCreation.Failed(400) }
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()
            assertEquals(
                NewContextError.Failed(400),
                vm.uiState.value.newContext
                    ?.error,
            )

            vm.editNewContext("@garage2")
            assertEquals(NewContextState(name = "@garage2"), vm.uiState.value.newContext)

            answer = { ContextCreation.Created(garage) }
            vm.confirmNewContext()
            assertEquals(
                listOf(garage.id),
                vm.uiState.value.draft
                    ?.contextIds
                    ?.toList(),
            )
        }

    @Test
    fun `the server's validation message and an unreadable answer reach the dialog with the name kept`() =
        runTest {
            answer = { ContextCreation.Failed(400, "must be at most 100 characters") }
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()
            assertEquals(
                NewContextState(name = "@garage", error = NewContextError.Failed(400, "must be at most 100 characters")),
                vm.uiState.value.newContext,
            )

            answer = { ContextCreation.Failed(null) }
            vm.confirmNewContext()
            assertEquals(NewContextState(name = "@garage", error = NewContextError.Failed(null)), vm.uiState.value.newContext)
            assertTrue(
                vm.uiState.value.draft!!
                    .contextIds
                    .isEmpty(),
            )
        }

    @Test
    fun `while the create runs confirm and dismiss are ignored`() =
        runTest {
            val pending = CompletableDeferred<ContextCreation>()
            answer = { pending.await() }
            val vm = editing()
            vm.typed("@garage")
            vm.confirmNewContext()

            assertTrue(
                vm.uiState.value.newContext!!
                    .busy,
            )
            assertFalse(
                vm.uiState.value.newContext!!
                    .canConfirm,
            )
            vm.confirmNewContext()
            vm.dismissNewContext()
            assertEquals(1, calls.size)
            assertTrue(
                vm.uiState.value.newContext!!
                    .busy,
            )

            pending.complete(ContextCreation.Created(garage))
            assertNull(vm.uiState.value.newContext)
            assertEquals(
                listOf(garage.id),
                vm.uiState.value.draft
                    ?.contextIds
                    ?.toList(),
            )
        }

    @Test
    fun `dismiss closes the dialog without creating anything`() =
        runTest {
            val vm = editing()
            vm.typed("@garage")
            vm.dismissNewContext()

            assertNull(vm.uiState.value.newContext)
            assertTrue(calls.isEmpty())
        }
}
