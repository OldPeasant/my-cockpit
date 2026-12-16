package ch.sonensei.cockpit.gtd.task

import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The high prio flag of the task form: sent on create and in the PATCH, never for SOMEDAY or a tickler (SPEC.md §5.2). */
class TaskDraftHighPrioTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val since = Instant.parse("2026-11-02T08:30:00Z")
    private val plain = GtdTask(id(1), "Renew the passport", TaskList.NEXT, 0, version = 3)
    private val flagged = plain.copy(highPrioSince = since)
    private val newId = id(99)
    private val tomorrow = LocalDate.of(2026, 11, 3)

    private fun blank(list: TaskList) = TaskDraft.blank(list).copy(title = "Renew the passport")

    // --- createRequest ---

    @Test
    fun `a new task with the flag sends highPrio true on the lists that allow it`() {
        assertEquals(true, blank(TaskList.NEXT).copy(highPrio = true).createRequest(newId).highPrio)
        assertEquals(true, blank(TaskList.WAITING).copy(highPrio = true, waitingFor = "Mia").createRequest(newId).highPrio)
        assertEquals(true, blank(TaskList.SCHEDULED).copy(highPrio = true, scheduledDate = tomorrow).createRequest(newId).highPrio)
        assertEquals(true, blank(TaskList.INBOX).copy(highPrio = true).createRequest(newId).highPrio)
    }

    @Test
    fun `a new task without the flag leaves highPrio out`() {
        assertNull(blank(TaskList.NEXT).createRequest(newId).highPrio)
    }

    @Test
    fun `a new task on SOMEDAY or with a tickler never sends the flag, even when it was switched on`() {
        assertNull(blank(TaskList.SOMEDAY).copy(highPrio = true).createRequest(newId).highPrio)
        val tickler = blank(TaskList.NEXT).copy(highPrio = true).onTickler().copy(ticklerDate = tomorrow)
        assertNull(tickler.createRequest(newId).highPrio)
    }

    // --- allowed / saved ---

    @Test
    fun `the flag is allowed except on SOMEDAY and with a tickler, and only saved where allowed`() {
        TaskList.entries.filter { it != TaskList.SOMEDAY }.forEach { list ->
            assertTrue(list.name, blank(list).highPrioAllowed)
            assertTrue(list.name, blank(list).copy(highPrio = true).savedHighPrio)
        }
        assertFalse(blank(TaskList.SOMEDAY).highPrioAllowed)
        assertFalse(blank(TaskList.SOMEDAY).copy(highPrio = true).savedHighPrio)
        val tickler = blank(TaskList.NEXT).copy(highPrio = true).onTickler()
        assertFalse(tickler.highPrioAllowed)
        assertFalse(tickler.savedHighPrio)
        // Leaving the tickler for a list that allows it brings the switched-on flag back.
        assertTrue(tickler.onList(TaskList.NEXT).savedHighPrio)
    }

    @Test
    fun `the form of a flagged task starts with the flag on`() {
        assertTrue(TaskDraft.of(flagged).highPrio)
        assertFalse(TaskDraft.of(plain).highPrio)
        assertTrue(TaskDraft.of(TaskDetail(flagged)).savedHighPrio)
    }

    // --- patch ---

    @Test
    fun `setting the flag sends highPrio true, clearing it sends false`() {
        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(true))), TaskDraft.of(plain).copy(highPrio = true).patch(plain))
        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(false))), TaskDraft.of(flagged).copy(highPrio = false).patch(flagged))
    }

    @Test
    fun `an unchanged flag is not sent`() {
        assertEquals(JsonObject(emptyMap()), TaskDraft.of(flagged).patch(flagged))
        assertEquals(JsonObject(emptyMap()), TaskDraft.of(plain).patch(plain))
    }

    @Test
    fun `the flag goes along with other changed fields`() {
        val patch = TaskDraft.of(plain).copy(title = "Renew the passport today", highPrio = true).patch(plain)
        assertEquals(
            JsonObject(mapOf("title" to JsonPrimitive("Renew the passport today"), "highPrio" to JsonPrimitive(true))),
            patch,
        )
    }

    @Test
    fun `a move to SOMEDAY or into the tickler sends no highPrio, the server clears it`() {
        val toSomeday = TaskDraft.of(flagged).onList(TaskList.SOMEDAY)
        assertEquals(JsonObject(emptyMap()), toSomeday.patch(flagged, RepeatDraft()))
        assertEquals(JsonObject(emptyMap()), toSomeday.copy(highPrio = false).patch(flagged, RepeatDraft()))

        val toTickler = TaskDraft.of(flagged).onTickler().copy(ticklerDate = tomorrow)
        assertEquals(JsonObject(emptyMap()), toTickler.patch(flagged, RepeatDraft()))

        // Switching it on while moving to SOMEDAY sends nothing either.
        assertEquals(
            JsonObject(emptyMap()),
            TaskDraft
                .of(plain)
                .copy(highPrio = true)
                .onList(TaskList.SOMEDAY)
                .patch(plain),
        )
    }

    @Test
    fun `a move from SOMEDAY to Next with the flag sends it after the move`() {
        val someday = plain.copy(list = TaskList.SOMEDAY)
        val draft = TaskDraft.of(someday).onList(TaskList.NEXT).copy(highPrio = true)
        val moved = someday.copy(list = TaskList.NEXT, version = 4)
        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(true))), draft.patch(moved, RepeatDraft()))
    }

    @Test
    fun `a server error for highPrio is shown at the flag`() {
        assertEquals(TaskField.HIGH_PRIO, TaskField.ofApi("highPrio"))
    }
}
