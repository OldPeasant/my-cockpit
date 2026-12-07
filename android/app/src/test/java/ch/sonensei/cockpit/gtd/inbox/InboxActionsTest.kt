package ch.sonensei.cockpit.gtd.inbox

import ch.sonensei.cockpit.gtd.data.Creativity
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/** The pure rules of processing: which PATCH a clarification makes, and when a prompt may run. */
class InboxActionsTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val home = id(80)
    private val phone = id(81)
    private val today = LocalDate.of(2026, 10, 20)

    @Test
    fun `an unchanged clarification makes no patch`() {
        val before = Clarification(Energy.LOW, Creativity.MIXED, 30, listOf(home, phone))

        assertNull(before.copy().patchFrom(before))
    }

    @Test
    fun `reordering the same contexts makes no patch`() {
        val before = Clarification(contextIds = listOf(home, phone))

        assertNull(Clarification(contextIds = listOf(phone, home)).patchFrom(before))
    }

    @Test
    fun `removing the last context sends an empty list, not null`() {
        val patch = Clarification().patchFrom(Clarification(contextIds = listOf(home)))

        assertEquals(Json.parseToJsonElement("""{"contextIds":[]}"""), patch)
    }

    @Test
    fun `each changed attribute is sent, cleared ones as null`() {
        val before = Clarification(Energy.HIGH, Creativity.CREATIVE, 120, emptyList())
        val after = Clarification(null, Creativity.ROUTINE, null, listOf(home))

        assertEquals(
            Json.parseToJsonElement("""{"energy":null,"creativity":"ROUTINE","timeEstimateMin":null,"contextIds":["$home"]}"""),
            after.patchFrom(before),
        )
    }

    @Test
    fun `clearing the creativity alone sends only creativity null`() {
        val patch = Clarification(energy = Energy.LOW).patchFrom(Clarification(Energy.LOW, Creativity.MIXED))

        assertEquals(Json.parseToJsonElement("""{"creativity":null}"""), patch)
    }

    @Test
    fun `the clarification of a task is its own attributes`() {
        val task =
            GtdTask(
                id(1),
                "Call the plumber",
                TaskList.INBOX,
                0,
                1,
                energy = Energy.MEDIUM,
                creativity = Creativity.ROUTINE,
                timeEstimateMin = 5,
                contextIds = listOf(phone),
            )

        assertEquals(Clarification(Energy.MEDIUM, Creativity.ROUTINE, 5, listOf(phone)), Clarification.of(task))
    }

    @Test
    fun `the tickler needs a day after today`() {
        assertFalse(InboxPrompt(InboxActionKind.TICKLER, today.minusDays(1)).isValid(today))
        assertFalse(InboxPrompt(InboxActionKind.TICKLER, today).isValid(today))
        assertTrue(InboxPrompt(InboxActionKind.TICKLER, today.plusDays(1)).isValid(today))
    }

    @Test
    fun `waiting and schedule always run`() {
        assertTrue(InboxPrompt(InboxActionKind.WAITING, today).isValid(today))
        assertTrue(InboxPrompt(InboxActionKind.SCHEDULE, today).isValid(today))
    }

    @Test
    fun `choosing a project sends its id, clearing it sends null`() {
        assertEquals(
            Json.parseToJsonElement("""{"projectId":"${id(50)}"}"""),
            Clarification(projectId = id(50)).patchFrom(Clarification()),
        )
        assertEquals(
            Json.parseToJsonElement("""{"projectId":null}"""),
            Clarification().patchFrom(Clarification(projectId = id(50))),
        )
        assertEquals(
            Json.parseToJsonElement("""{"projectId":"${id(51)}"}"""),
            Clarification(projectId = id(51)).patchFrom(Clarification(projectId = id(50))),
        )
    }

    @Test
    fun `an unchanged project is not sent`() {
        val before = Clarification(energy = Energy.LOW, projectId = id(50))

        assertNull(before.copy().patchFrom(before))
        assertEquals(
            Json.parseToJsonElement("""{"energy":"HIGH"}"""),
            before.copy(energy = Energy.HIGH).patchFrom(before),
        )
    }

    @Test
    fun `the typed new project name is never part of the patch`() {
        assertNull(Clarification(newProject = "Kitchen").patchFrom(Clarification()))
    }

    @Test
    fun `the clarification of a task carries its project`() {
        val task = GtdTask(id(1), "Buy tiles", TaskList.INBOX, 0, 1, projectId = id(50))

        assertEquals(id(50), Clarification.of(task).projectId)
        assertNull(Clarification.of(task).newProject)
    }

    @Test
    fun `a new project is incomplete only while its name is blank`() {
        assertFalse(Clarification().projectIncomplete)
        assertFalse(Clarification(projectId = id(50)).projectIncomplete)
        assertTrue(Clarification(newProject = "").projectIncomplete)
        assertTrue(Clarification(newProject = " \t ").projectIncomplete)
        assertFalse(Clarification(newProject = "Kitchen").projectIncomplete)
    }

    @Test
    fun `next, waiting, schedule and someday use the project, the others keep it`() {
        val users =
            listOf(InboxAction.Next, InboxAction.Someday, InboxAction.Waiting("Alex"), InboxAction.Schedule(today))
        val others = listOf(InboxAction.Done, InboxAction.Trash, InboxAction.ToReference, InboxAction.Tickler(today))
        users.forEach { assertTrue(it.toString(), it.usesProject()) }
        others.forEach { assertFalse(it.toString(), it.usesProject()) }
        val kinds = InboxActionKind.entries.filter { it.usesProject() }
        assertEquals(
            listOf(InboxActionKind.NEXT, InboxActionKind.WAITING, InboxActionKind.SCHEDULE, InboxActionKind.SOMEDAY),
            kinds,
        )
    }

    @Test
    fun `a nameless new project disables only the actions that use the project`() {
        val item = GtdTask(id(1), "Buy tiles", TaskList.INBOX, 0, 1)
        val state = InboxUiState(tasks = listOf(item), clarification = Clarification(newProject = " "))

        InboxActionKind.entries.forEach { kind -> assertEquals(kind.name, !kind.usesProject(), state.enabled(kind)) }
        val named = state.copy(clarification = Clarification(newProject = "Kitchen"))
        InboxActionKind.entries.forEach { kind -> assertTrue(kind.name, named.enabled(kind)) }
        val offline = named.copy(offline = true)
        InboxActionKind.entries.forEach { kind -> assertFalse(kind.name, offline.enabled(kind)) }
    }

    @Test(expected = IllegalStateException::class)
    fun `a direct action has no prompt`() {
        InboxPrompt(InboxActionKind.DONE, today).action()
    }
}
