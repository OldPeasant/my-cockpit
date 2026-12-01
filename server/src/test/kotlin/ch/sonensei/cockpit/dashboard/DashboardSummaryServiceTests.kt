package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.calendar.api.CalendarEventService
import ch.sonensei.cockpit.core.settings.domain.SettingsService
import ch.sonensei.cockpit.core.web.CursorPage
import ch.sonensei.cockpit.dashboard.domain.DashboardSection
import ch.sonensei.cockpit.dashboard.domain.DashboardSummaryService
import ch.sonensei.cockpit.gtd.domain.DueFilter
import ch.sonensei.cockpit.gtd.domain.Task
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskService
import ch.sonensei.cockpit.journal.habits.domain.HabitService
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The overdue flag of a Today task follows the task query that returned it (review finding CR-2 of dash-summary-api),
 * not a second comparison with the summary's own "today". [TaskService] reads the clock on its own, so across the
 * owner's midnight its OVERDUE query can return a task due on the summary's date; that task is still overdue.
 */
class DashboardSummaryServiceTests {
	private val zone = ZoneId.of("Europe/Zurich")

	// 23:59:59 local on Wednesday 2026-03-04: the summary's date is the 4th.
	private val clock = Clock.fixed(Instant.parse("2026-03-04T22:59:59Z"), ZoneOffset.UTC)

	private val tasks = mockk<TaskService>()
	private val events = mockk<CalendarEventService>()
	private val habits = mockk<HabitService>()
	private val settings = mockk<SettingsService>()

	private val service =
		DashboardSummaryService(tasks, events, habits, mockk(), mockk(), mockk(), settings, clock)

	private fun task(
		title: String,
		due: LocalDate,
	) = Task(title, TaskList.NEXT).apply { dueDate = due }

	@Test
	fun `a task the overdue query returns is overdue even when it is due on the summary's date`() {
		val wednesday = LocalDate.of(2026, 3, 4)
		// One second later, after the owner's midnight, the task service sees Thursday the 5th as today.
		val crossedMidnight = task("Renew the fictitious parking permit", wednesday)
		val dueThursday = task("Water the office plant", wednesday.plusDays(1))
		every { settings.timeZone() } returns zone
		every { tasks.list(match { it.due == DueFilter.OVERDUE }, any()) } returns CursorPage(listOf(crossedMidnight), null)
		every { tasks.list(match { it.due == DueFilter.TODAY }, any()) } returns CursorPage(listOf(dueThursday), null)
		every { events.occurrences(any(), any(), any()) } returns emptyList()
		every { habits.list(archived = false) } returns emptyList()

		val summary = service.summary(setOf(DashboardSection.TODAY), DashboardSummaryService.DEFAULT_LIMIT)

		summary.date shouldBe wednesday
		val today = checkNotNull(summary.today).tasks
		today.available shouldBe true
		today.total shouldBe 2
		today.items.map { it.task.title to it.overdue } shouldBe
			listOf("Renew the fictitious parking permit" to true, "Water the office plant" to false)
	}

	@Test
	fun `a task both queries return is listed once, as overdue`() {
		val wednesday = LocalDate.of(2026, 3, 4)
		val both = task("Send the fictitious invoice", wednesday)
		every { settings.timeZone() } returns zone
		every { tasks.list(match { it.due == DueFilter.OVERDUE }, any()) } returns CursorPage(listOf(both), null)
		every { tasks.list(match { it.due == DueFilter.TODAY }, any()) } returns CursorPage(listOf(both), null)
		every { events.occurrences(any(), any(), any()) } returns emptyList()
		every { habits.list(archived = false) } returns emptyList()

		val today = checkNotNull(service.summary(setOf(DashboardSection.TODAY), 5).today).tasks

		today.total shouldBe 1
		today.items.map { it.overdue } shouldBe listOf(true)
	}
}
