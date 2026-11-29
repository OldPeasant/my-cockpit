package ch.sonensei.cockpit.gtd.task

import ch.sonensei.cockpit.core.network.generated.models.CreateTaskRequest
import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** The create form of a list's "Add" button: preset list, validation, one create per form, offline keeps the input. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskCreateViewModelTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val unrelated = GtdTask(id(1), "Unrelated", TaskList.NEXT, 0, version = 1)
    private val source = FakeTaskDetailSource(TaskDetail(unrelated))

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.creating(list: TaskList): TaskDetailViewModel {
        val vm = TaskDetailViewModel(source, flowOf(emptyList()), flowOf(emptyList()), flowOf(null))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.create(list)
        return vm
    }

    @Test
    fun `create opens an empty form with the list preset and loads nothing`() =
        runTest {
            listOf(TaskList.NEXT, TaskList.WAITING, TaskList.SCHEDULED, TaskList.SOMEDAY).forEach { list ->
                val vm = creating(list)
                val state = vm.uiState.value
                assertTrue(state.creating)
                assertFalse(state.loading)
                assertFalse(state.readOnly)
                assertTrue(state.editing)
                assertEquals(TaskDraft.blank(list), state.draft)
                assertEquals(list, state.draft!!.targetList)
                assertNull(state.created)
            }
            assertTrue(source.creates.isEmpty())
        }

    @Test
    fun `create again keeps the typed form`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Call the plumber") }
            vm.create(TaskList.NEXT)
            assertEquals(
                "Call the plumber",
                vm.uiState.value.draft!!
                    .title,
            )
        }

    @Test
    fun `save posts exactly one create with a UUIDv7 id and closes`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "  Call the plumber ") }
            vm.save()

            val (newId, draft) = source.creates.single()
            assertEquals(7, newId.version())
            assertEquals("  Call the plumber ", draft.title)
            val state = vm.uiState.value
            val created = requireNotNull(state.created)
            assertEquals(newId, created.id)
            assertEquals("Call the plumber", created.title)
            assertNull(state.message)
            assertFalse(state.busy)
            assertTrue(state.readOnly)
            assertEquals(1, source.changes)
            assertTrue(source.updates.isEmpty())

            vm.save()
            assertEquals(1, source.creates.size)
        }

    @Test
    fun `offline keeps the input, shows CreateOffline, and the retry reuses the same id`() =
        runTest {
            val vm = creating(TaskList.SOMEDAY)
            vm.edit { it.copy(title = "Learn the cello", notes = "Ask about lessons") }
            source.createResult = TaskResult.Offline
            vm.save()

            val state = vm.uiState.value
            assertEquals(DetailMessage.CreateOffline, state.message)
            assertFalse(state.busy)
            assertNull(state.created)
            assertTrue(state.creating)
            val draft = requireNotNull(state.draft)
            assertEquals("Learn the cello", draft.title)
            assertEquals("Ask about lessons", draft.notes)
            assertEquals(0, source.changes)

            source.createResult = null
            vm.save()
            assertEquals(2, source.creates.size)
            assertEquals(source.creates[0].first, source.creates[1].first)
            assertNotNull(vm.uiState.value.created)
        }

    @Test
    fun `each new form gets its own id`() =
        runTest {
            creating(TaskList.NEXT).apply {
                edit { it.copy(title = "First") }
                save()
            }
            creating(TaskList.NEXT).apply {
                edit { it.copy(title = "Second") }
                save()
            }
            assertEquals(
                2,
                source.creates
                    .map { it.first }
                    .toSet()
                    .size,
            )
        }

    @Test
    fun `a blank title is required and nothing is sent`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "   ") }
            vm.save()
            assertEquals(FieldProblem.Required, vm.uiState.value.problems[TaskField.TITLE])
            assertTrue(source.creates.isEmpty())
        }

    @Test
    fun `a scheduled task needs a date`() =
        runTest {
            val vm = creating(TaskList.SCHEDULED)
            vm.edit { it.copy(title = "Renew passport") }
            vm.save()
            assertEquals(FieldProblem.Required, vm.uiState.value.problems[TaskField.SCHEDULED])
            assertTrue(source.creates.isEmpty())

            vm.edit { it.scheduledOn(LocalDate.of(2031, 3, 14)) }
            vm.save()
            assertEquals(
                LocalDate.of(2031, 3, 14),
                source.creates
                    .single()
                    .second.scheduledDate,
            )
        }

    @Test
    fun `a waiting task needs who it waits for`() =
        runTest {
            val vm = creating(TaskList.WAITING)
            vm.edit { it.copy(title = "Quote for the roof", waitingFor = "  ") }
            vm.save()
            assertEquals(FieldProblem.Required, vm.uiState.value.problems[TaskField.WAITING_FOR])
            assertTrue(source.creates.isEmpty())

            vm.edit { it.copy(waitingFor = "Roofer Example Ltd") }
            vm.save()
            assertEquals(
                "Roofer Example Ltd",
                source.creates
                    .single()
                    .second.waitingFor,
            )
        }

    @Test
    fun `problems outside create mode do not require waiting text on a new draft`() {
        val draft = TaskDraft.blank(TaskList.WAITING).copy(title = "Quote")
        assertNull(draft.problems()[TaskField.WAITING_FOR])
        assertEquals(FieldProblem.Required, draft.problems(creating = true)[TaskField.WAITING_FOR])
        assertTrue(
            TaskDraft
                .blank(TaskList.NEXT)
                .copy(title = "Quote")
                .problems(creating = true)
                .isEmpty(),
        )
    }

    @Test
    fun `the list can be changed before saving`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Paint the fence").onList(TaskList.SOMEDAY) }
            vm.save()
            assertEquals(
                TaskList.SOMEDAY,
                source.creates
                    .single()
                    .second.targetList,
            )
            assertEquals(
                TaskList.SOMEDAY,
                vm.uiState.value.created!!
                    .list,
            )
        }

    @Test
    fun `cancel in create mode keeps the form and creates nothing`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Draft") }
            vm.cancelEditing()
            assertTrue(vm.uiState.value.creating)
            assertEquals(
                "Draft",
                vm.uiState.value.draft!!
                    .title,
            )
            assertTrue(source.creates.isEmpty())
            assertTrue(source.calls.none { it == "create" })
        }

    @Test
    fun `a refused create shows the field problems and keeps the form`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Too long?") }
            source.createResult = TaskResult.Invalid(fields = mapOf("title" to "is too long"), message = null)
            vm.save()
            val state = vm.uiState.value
            assertNull(state.created)
            assertFalse(state.busy)
            assertTrue(state.creating)
            assertEquals("Too long?", state.draft!!.title)
        }

    @Test
    fun `a failed create keeps the form and says it failed`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Call the plumber") }
            source.createResult = TaskResult.Failed(500)
            vm.save()
            val state = vm.uiState.value
            assertTrue(state.message is DetailMessage.Failed)
            assertFalse(state.busy)
            assertNull(state.created)
            assertEquals("Call the plumber", requireNotNull(state.draft).title)
            assertEquals(0, source.changes)
        }

    @Test
    fun `a new task in a project made here becomes its next step`() =
        runTest {
            val vm = creating(TaskList.NEXT)
            vm.edit { it.copy(title = "Buy tiles") }
            vm.newProject("Kitchen")
            vm.save()
            val kitchen = UUID.nameUUIDFromBytes("Kitchen".toByteArray())
            val (newId, draft) = source.creates.single()
            assertEquals(kitchen, draft.projectId)
            assertEquals(listOf(kitchen to newId), source.nextSteps)
        }

    @Test
    fun `createRequest maps energy and creativity`() {
        val request =
            TaskDraft
                .blank(
                    TaskList.NEXT,
                ).copy(title = "Sketch", energy = Energy.LOW, creativity = Creativity.CREATIVE)
                .createRequest(id(9))
        assertEquals(CreateTaskRequest.Energy.LOW, request.energy)
        assertEquals(CreateTaskRequest.Creativity.CREATIVE, request.creativity)
    }

    @Test
    fun `createRequest maps the fields of the draft's list`() {
        val newId = id(99)
        val project = id(20)
        val context = id(30)
        val next =
            TaskDraft
                .blank(TaskList.NEXT)
                .copy(
                    title = "  Call the plumber ",
                    notes = "Leaking tap",
                    projectId = project,
                    contextIds = setOf(context),
                    dueDate = LocalDate.of(2031, 5, 2),
                    dueTime = LocalTime.of(9, 5),
                    estimate = " 15 ",
                    waitingFor = "ignored",
                    scheduledDate = LocalDate.of(2031, 1, 1),
                ).createRequest(newId)
        assertEquals(newId, next.id)
        assertEquals("Call the plumber", next.title)
        assertEquals("Leaking tap", next.notesMd)
        assertEquals(project, next.projectId)
        assertEquals(listOf(context), next.contextIds)
        assertEquals(LocalDate.of(2031, 5, 2), next.dueDate)
        assertEquals("09:05:00", next.dueTime)
        assertEquals(15, next.timeEstimateMin)
        assertEquals(CreateTaskRequest.List.NEXT, next.list)
        assertNull(next.scheduledDate)
        assertNull(next.waitingForText)
        assertNull(next.recurrenceRule)
        assertNull(next.recurrenceMode)

        val blank = TaskDraft.blank(TaskList.SOMEDAY).copy(title = "Idea", dueTime = LocalTime.NOON, notes = "  ").createRequest(newId)
        assertNull(blank.notesMd)
        assertNull(blank.contextIds)
        assertNull(blank.dueTime)
        assertNull(blank.timeEstimateMin)
        assertNull(blank.energy)
        assertEquals(CreateTaskRequest.List.SOMEDAY, blank.list)

        val waiting = TaskDraft.blank(TaskList.WAITING).copy(title = "Quote", waitingFor = " Roofer ").createRequest(newId)
        assertEquals(CreateTaskRequest.List.WAITING, waiting.list)
        assertEquals("Roofer", waiting.waitingForText)

        val scheduled =
            TaskDraft
                .blank(TaskList.NEXT)
                .copy(title = "Passport")
                .scheduledOn(LocalDate.of(2031, 3, 14))
                .createRequest(newId)
        assertEquals(CreateTaskRequest.List.SCHEDULED, scheduled.list)
        assertEquals(LocalDate.of(2031, 3, 14), scheduled.scheduledDate)
    }
}
