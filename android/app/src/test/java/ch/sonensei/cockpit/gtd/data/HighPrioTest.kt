package ch.sonensei.cockpit.gtd.data

import ch.sonensei.cockpit.core.network.generated.models.TaskResponse
import ch.sonensei.cockpit.gtd.lists.byScheduledDate
import ch.sonensei.cockpit.gtd.lists.byTicklerDate
import ch.sonensei.cockpit.gtd.lists.byWaitingSince
import ch.sonensei.cockpit.gtd.lists.toTask
import ch.sonensei.cockpit.gtd.next.newTodayFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/** Open high-prio tasks come first in every list order, oldest flag first (SPEC.md §5.3), and the flag survives mapping. */
class HighPrioTest {
    private val today = LocalDate.of(2026, 11, 23)
    private val older = Instant.parse("2026-11-01T08:00:00Z")
    private val newer = Instant.parse("2026-11-20T08:00:00Z")

    private fun task(
        n: Int,
        list: TaskList = TaskList.NEXT,
        highPrioSince: Instant? = null,
        releasedOn: LocalDate? = null,
    ) = GtdTask(
        UUID.fromString(uuid(n)),
        "Task $n",
        list,
        n,
        version = 1,
        releasedOn = releasedOn,
        highPrioSince = highPrioSince,
    )

    @Test
    fun `the flag is set exactly when highPrioSince is`() {
        assertTrue(task(1, highPrioSince = older).highPrio)
        assertFalse(task(1).highPrio)
    }

    @Test
    fun `high prio first, oldest flag first, the rest keep their order`() {
        val tasks = listOf(task(1), task(2, highPrioSince = newer), task(3), task(4, highPrioSince = older), task(5))
        assertEquals(listOf(4, 2, 1, 3, 5), highPrioFirst(tasks).map { it.position })
    }

    @Test
    fun `equal flag times keep their order, and lists without high prio stay as they are`() {
        val tied = listOf(task(1), task(2, highPrioSince = older), task(3, highPrioSince = older))
        assertEquals(listOf(2, 3, 1), highPrioFirst(tied).map { it.position })
        val plain = listOf(task(3), task(1), task(2))
        assertEquals(listOf(3, 1, 2), highPrioFirst(plain).map { it.position })
        assertEquals(emptyList<GtdTask>(), highPrioFirst(emptyList()))
    }

    @Test
    fun `next actions - high prio, then new today, then the rest`() {
        val tasks =
            listOf(
                task(1),
                task(2, releasedOn = today),
                task(3, highPrioSince = newer),
                task(4, releasedOn = today, highPrioSince = older),
                task(5, releasedOn = today),
                task(6),
            )
        assertEquals(listOf(4, 3, 2, 5, 1, 6), newTodayFirst(tasks, today).map { it.position })
    }

    @Test
    fun `waiting, scheduled and tickler put high prio first, then their own order`() {
        val waiting =
            listOf(
                task(1, TaskList.WAITING).copy(waitingSince = today.minusDays(9)),
                task(2, TaskList.WAITING, highPrioSince = newer).copy(waitingSince = today.minusDays(20)),
                task(3, TaskList.WAITING).copy(waitingSince = today.minusDays(30)),
                task(4, TaskList.WAITING, highPrioSince = older),
            )
        assertEquals(listOf(4, 2, 3, 1), byWaitingSince(waiting).map { it.position })

        val scheduled =
            listOf(
                task(1, TaskList.SCHEDULED).copy(scheduledDate = today.plusDays(1)),
                task(2, TaskList.SCHEDULED, highPrioSince = older).copy(scheduledDate = today.plusDays(9)),
                task(3, TaskList.SCHEDULED).copy(scheduledDate = today),
            )
        assertEquals(listOf(2, 3, 1), byScheduledDate(scheduled).map { it.position })

        val tickler =
            listOf(
                task(1, TaskList.INBOX).copy(ticklerDate = today.plusDays(1)),
                task(2, TaskList.NEXT, highPrioSince = older).copy(ticklerDate = today.plusDays(30)),
                task(3, TaskList.SOMEDAY).copy(ticklerDate = today.plusDays(2)),
            )
        assertEquals(listOf(2, 1, 3), byTicklerDate(tickler).map { it.position })
    }

    @Test
    fun `the hint threshold is three open high-prio tasks`() {
        assertEquals(3, HIGH_PRIO_HINT_THRESHOLD)
    }

    private val at = OffsetDateTime.parse("2026-10-01T08:00:00Z")

    private fun response(highPrioSince: OffsetDateTime?) =
        TaskResponse(
            contextIds = emptyList(),
            createdAt = at,
            id = UUID.fromString(uuid(1)),
            list = TaskResponse.List.NEXT,
            position = 0,
            title = "Water the plants",
            updatedAt = at,
            version = 2,
            highPrio = highPrioSince != null,
            highPrioSince = highPrioSince,
        )

    @Test
    fun `highPrioSince survives the cache row as the same instant, also from another offset`() {
        val since = OffsetDateTime.of(2026, 11, 2, 9, 30, 0, 0, ZoneOffset.ofHours(1))

        val entity = response(since).toEntity(TaskView.NEXT, 0)

        assertEquals("2026-11-02T08:30:00Z", entity.highPrioSince)
        assertEquals(Instant.parse("2026-11-02T08:30:00Z"), entity.toDomain().highPrioSince)
        assertTrue(entity.toDomain().highPrio)
    }

    @Test
    fun `a task without the flag keeps null in the cache row and the domain`() {
        val entity = response(null).toEntity(TaskView.NEXT, 0)

        assertNull(entity.highPrioSince)
        assertNull(entity.toDomain().highPrioSince)
        assertFalse(entity.toDomain().highPrio)
    }

    @Test
    fun `the live list mapping carries highPrioSince like the cache does`() {
        val since = OffsetDateTime.parse("2026-11-02T08:30:00Z")

        assertEquals(since.toInstant(), response(since).toTask().highPrioSince)
        assertNull(response(null).toTask().highPrioSince)
        assertEquals(response(since).toEntity(TaskView.NEXT, 0).toDomain(), response(since).toTask())
    }
}
