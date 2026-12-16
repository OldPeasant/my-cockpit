package ch.sonensei.cockpit.gtd.task

import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.UUID

/** The high prio switch of the task form and the "more than 3" hint after saving or creating (SPEC.md §5.2). */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailHighPrioViewModelTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val since = Instant.parse("2026-11-02T08:30:00Z")
    private val plain = GtdTask(id(1), "Renew the passport", TaskList.NEXT, 0, version = 3)
    private val flagged = plain.copy(highPrioSince = since)

    /** How often the open high-prio tasks were counted. */
    private var counted = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        source: FakeTaskDetailSource,
        count: Int?,
    ): TaskDetailViewModel {
        val vm =
            TaskDetailViewModel(source, flowOf(emptyList()), flowOf(emptyList()), flowOf(null), highPrioCount = {
                counted++
                count
            })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun TestScope.editing(
        task: GtdTask,
        count: Int?,
        answer: GtdTask? = null,
    ): Pair<FakeTaskDetailSource, TaskDetailViewModel> {
        val source = FakeTaskDetailSource(TaskDetail(task))
        answer?.let { source.updateResult = TaskResult.Ok(it) }
        val vm = viewModel(source, count)
        vm.open(task.id)
        vm.startEditing()
        return source to vm
    }

    // --- editing ---

    @Test
    fun `setting the flag sends highPrio with the loaded version and shows the hint above 3`() =
        runTest {
            val (source, vm) = editing(plain, count = 4, answer = flagged.copy(version = 4))

            vm.edit { it.copy(highPrio = true) }
            vm.save()

            val (sent, patch) = source.updates.single()
            assertEquals(3L, sent.version)
            assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(true))), patch)
            assertEquals(DetailMessage.HighPrioHint(4), vm.uiState.value.message)
            assertEquals(1, counted)
            assertTrue(
                vm.uiState.value.detail!!
                    .task.highPrio,
            )
            assertNull(vm.uiState.value.draft)
        }

    @Test
    fun `exactly 3 open high-prio tasks, or no count, shows the usual Saved`() =
        runTest {
            for (count in listOf(3, 1, null)) {
                counted = 0
                val (_, vm) = editing(plain, count = count, answer = flagged.copy(version = 4))
                vm.edit { it.copy(highPrio = true) }
                vm.save()
                assertEquals("count $count", DetailMessage.Saved, vm.uiState.value.message)
                assertEquals(1, counted)
            }
        }

    @Test
    fun `a task that already had the flag shows no hint and is not counted`() =
        runTest {
            val (_, vm) = editing(flagged, count = 9, answer = flagged.copy(title = "Renew the passport soon", version = 4))

            vm.edit { it.copy(title = "Renew the passport soon") }
            vm.save()

            assertEquals(DetailMessage.Saved, vm.uiState.value.message)
            assertEquals(0, counted)
        }

    @Test
    fun `clearing the flag sends false and shows no hint`() =
        runTest {
            val (source, vm) = editing(flagged, count = 9, answer = plain.copy(version = 4))

            vm.edit { it.copy(highPrio = false) }
            vm.save()

            assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(false))), source.updates.single().second)
            assertEquals(DetailMessage.Saved, vm.uiState.value.message)
            assertEquals(0, counted)
        }

    @Test
    fun `a refused save shows no hint and does not count`() =
        runTest {
            for (refusal in listOf(TaskResult.Offline, TaskResult.Conflict)) {
                counted = 0
                val source = FakeTaskDetailSource(TaskDetail(plain))
                source.updateResult = refusal
                val vm = viewModel(source, count = 9)
                vm.open(plain.id)
                vm.startEditing()
                vm.edit { it.copy(highPrio = true) }
                vm.save()
                assertFalse("$refusal", vm.uiState.value.message is DetailMessage.HighPrioHint)
                assertEquals(0, counted)
            }
        }

    @Test
    fun `a server problem at highPrio stays until the flag itself is changed`() =
        runTest {
            val (source, vm) = editing(plain, count = 9)
            source.updateResult = TaskResult.Invalid(mapOf("highPrio" to REFUSED_TEXT), "Validation failed")

            vm.edit { it.copy(highPrio = true) }
            vm.save()

            assertEquals(mapOf(TaskField.HIGH_PRIO to FieldProblem.Server(REFUSED_TEXT)), vm.uiState.value.problems)
            assertEquals(0, counted)
            // Another field does not clear it; switching the flag does.
            vm.edit { it.copy(title = "Renew the passport soon") }
            assertTrue(TaskField.HIGH_PRIO in vm.uiState.value.problems)
            vm.edit { it.copy(highPrio = false) }
            assertTrue(
                vm.uiState.value.problems
                    .isEmpty(),
            )
        }

    @Test
    fun `moving a flagged task to Someday sends no highPrio and shows no hint`() =
        runTest {
            val (source, vm) = editing(flagged, count = 9)
            source.relistResult = TaskResult.Ok(plain.copy(list = TaskList.SOMEDAY, version = 4))

            vm.edit { it.onList(TaskList.SOMEDAY) }
            vm.save()

            assertEquals(
                TaskList.SOMEDAY,
                source.relists
                    .single()
                    .second.list,
            )
            assertTrue(source.updates.none { "highPrio" in it.second })
            assertEquals(DetailMessage.Saved, vm.uiState.value.message)
            assertEquals(0, counted)
        }

    @Test
    fun `the hint message is cleared once shown`() =
        runTest {
            val (_, vm) = editing(plain, count = 5, answer = flagged.copy(version = 4))
            vm.edit { it.copy(highPrio = true) }
            vm.save()

            vm.dismiss(DetailMessage.HighPrioHint(5))

            assertNull(vm.uiState.value.message)
        }

    // --- creating ---

    private fun TestScope.creating(
        count: Int?,
        answer: GtdTask?,
    ): Pair<FakeTaskDetailSource, TaskDetailViewModel> {
        val source = FakeTaskDetailSource(TaskDetail(plain))
        answer?.let { source.createResult = TaskResult.Ok(it) }
        val vm = viewModel(source, count)
        vm.create(TaskList.NEXT)
        vm.edit { it.copy(title = "Book the dentist", highPrio = true) }
        return source to vm
    }

    @Test
    fun `creating with the flag posts highPrio and keeps the hint above 3 for the closing form`() =
        runTest {
            val created = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1, highPrioSince = since)
            val (source, vm) = creating(count = 4, answer = created)

            vm.save()

            val (newId, draft) = source.creates.single()
            assertEquals(true, draft.createRequest(newId).highPrio)
            val state = vm.uiState.value
            assertEquals(created, state.created)
            assertEquals(DetailMessage.HighPrioHint(4), state.message)
            assertEquals(1, counted)
        }

    @Test
    fun `creating with the flag and 3 or fewer open, or no count, closes without a message`() =
        runTest {
            val created = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1, highPrioSince = since)
            for (count in listOf(3, null)) {
                val (_, vm) = creating(count = count, answer = created)
                vm.save()
                assertEquals(created, vm.uiState.value.created)
                assertNull("count $count", vm.uiState.value.message)
            }
        }

    @Test
    fun `a created task without the flag is not counted`() =
        runTest {
            val (_, vm) = creating(count = 9, answer = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1))

            vm.save()

            assertNull(vm.uiState.value.message)
            assertEquals(0, counted)
        }

    @Test
    fun `an offline create keeps the form and shows no hint`() =
        runTest {
            val (source, vm) = creating(count = 9, answer = null)
            source.createResult = TaskResult.Offline

            vm.save()

            assertEquals(DetailMessage.CreateOffline, vm.uiState.value.message)
            assertNull(vm.uiState.value.created)
            assertEquals(0, counted)
        }

    private companion object {
        /** The server's field error for highPrio (wording of the server's TaskService). */
        const val REFUSED_TEXT = "is not allowed on the SOMEDAY list or in a tickler"
    }
}
