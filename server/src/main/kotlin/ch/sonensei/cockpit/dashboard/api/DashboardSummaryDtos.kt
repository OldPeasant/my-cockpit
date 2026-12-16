package ch.sonensei.cockpit.dashboard.api

import ch.sonensei.cockpit.calendar.recurrence.Occurrence
import ch.sonensei.cockpit.dashboard.domain.DashboardSummary
import ch.sonensei.cockpit.dashboard.domain.HabitsPart
import ch.sonensei.cockpit.dashboard.domain.Part
import ch.sonensei.cockpit.dashboard.domain.TodayTask
import ch.sonensei.cockpit.gtd.domain.Task
import ch.sonensei.cockpit.gtd.domain.TaskList
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Schema(description = "The dashboard sections; a section not asked for is null")
data class DashboardSummaryResponse(
	@get:Schema(description = "When the summary was made", requiredMode = Schema.RequiredMode.REQUIRED)
	val generatedAt: Instant,
	@get:Schema(
		description = "The owner's time zone setting (IANA id), in which \"today\" is reckoned",
		example = "Europe/Zurich",
		requiredMode = Schema.RequiredMode.REQUIRED,
	)
	val timeZone: String,
	@get:Schema(description = "Today's date in the owner's time zone", requiredMode = Schema.RequiredMode.REQUIRED)
	val date: LocalDate,
	val today: TodaySectionResponse?,
	val inbox: InboxSectionResponse?,
	val upcoming: EventPartResponse?,
	val waitingOverdue: TaskPartResponse?,
	@get:Schema(description = "All open high-prio tasks of any list, oldest flag first")
	val highPrio: TaskPartResponse?,
) {
	companion object {
		fun of(summary: DashboardSummary) =
			DashboardSummaryResponse(
				generatedAt = summary.generatedAt,
				timeZone = summary.timeZone.id,
				date = summary.date,
				today =
					summary.today?.let {
						TodaySectionResponse(
							tasks = TaskPartResponse.of(it.tasks),
							events = EventPartResponse.of(it.events),
							habits = HabitPartResponse.of(it.habits),
						)
					},
				inbox =
					summary.inbox?.let {
						InboxSectionResponse(CountResponse(it.tasks.total, it.tasks.available), CountResponse(it.unreadMail.total, it.unreadMail.available))
					},
				upcoming = summary.upcoming?.let(EventPartResponse::of),
				waitingOverdue = summary.waitingOverdue?.let { part -> TaskPartResponse.of(part.map { TodayTask(it, true) }) },
				highPrio = summary.highPrio?.let { part -> TaskPartResponse.of(part.map { TodayTask(it, it.isOverdue(summary.date)) }) },
			)
	}
}

@Schema(description = "Overdue and due-today tasks (overdue first), today's events and the habits due today")
data class TodaySectionResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val tasks: TaskPartResponse,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val events: EventPartResponse,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val habits: HabitPartResponse,
)

@Schema(description = "Open GTD Inbox tasks and unread mail in the Inbox folders")
data class InboxSectionResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val tasks: CountResponse,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val unreadMail: CountResponse,
)

@Schema(description = "A count; `available` is false when its source failed (the count is then 0)")
data class CountResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val count: Int,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val available: Boolean,
)

@Schema(description = "Tasks: their total and the first items; `available` is false when the source failed")
data class TaskPartResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val total: Int,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val items: List<DashboardTaskResponse>,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val available: Boolean,
) {
	companion object {
		fun of(part: Part<TodayTask>) = TaskPartResponse(part.total, part.items.map(DashboardTaskResponse::of), part.available)
	}
}

@Schema(description = "A task as the dashboard shows it (no notes)")
data class DashboardTaskResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val id: UUID,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val title: String,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val list: TaskList,
	val dueDate: LocalDate?,
	@get:Schema(description = "Due before today", requiredMode = Schema.RequiredMode.REQUIRED)
	val overdue: Boolean,
	val projectId: UUID?,
	@get:Schema(description = "When the task was flagged high prio; null when it is not high prio")
	val highPrioSince: Instant? = null,
) {
	companion object {
		fun of(item: TodayTask) =
			DashboardTaskResponse(
				item.task.id,
				item.task.title,
				item.task.list,
				item.task.dueDate,
				item.overdue,
				item.task.projectId,
				item.task.highPrioSince,
			)
	}
}

@Schema(description = "Event occurrences: their total and the first items; `available` is false when the source failed")
data class EventPartResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val total: Int,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val items: List<DashboardEventResponse>,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val available: Boolean,
) {
	companion object {
		fun of(part: Part<Occurrence>) = EventPartResponse(part.total, part.items.map(DashboardEventResponse::of), part.available)
	}
}

@Schema(
	description =
		"An event occurrence (no description). Timed: `start`/`end` instants; all-day: `startDate`/`endDate` " +
			"(end exclusive) and `allDay` true",
)
data class DashboardEventResponse(
	@get:Schema(
		description = "The event that provides the data, as `eventId` of the calendar occurrences API",
		requiredMode = Schema.RequiredMode.REQUIRED,
	)
	val eventId: UUID,
	@get:Schema(description = "The series master, for an occurrence of a recurring event")
	val seriesId: UUID?,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val calendarId: UUID,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val title: String,
	val location: String?,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val allDay: Boolean,
	val start: Instant?,
	val end: Instant?,
	val startDate: LocalDate?,
	val endDate: LocalDate?,
) {
	companion object {
		fun of(occurrence: Occurrence) =
			DashboardEventResponse(
				eventId = occurrence.event.id,
				seriesId = occurrence.seriesId,
				calendarId = occurrence.event.calendarId,
				title = occurrence.event.title,
				location = occurrence.event.location,
				allDay = occurrence.allDay,
				start = occurrence.start,
				end = occurrence.end,
				startDate = occurrence.startDate,
				endDate = occurrence.endDate,
			)
	}
}

@Schema(description = "Habits due today: how many, how many are done, and the first of them")
data class HabitPartResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val due: Int,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val done: Int,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val items: List<DashboardHabitResponse>,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val available: Boolean,
) {
	companion object {
		fun of(part: HabitsPart) =
			HabitPartResponse(
				part.due,
				part.done,
				part.items.map { DashboardHabitResponse(it.habit.id, it.habit.name, it.stats.doneToday) },
				part.available,
			)
	}
}

@Schema(description = "A habit due today")
data class DashboardHabitResponse(
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val id: UUID,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val name: String,
	@get:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	val doneToday: Boolean,
)

/** Due before [today] (the summary's date in the owner's time zone). */
private fun Task.isOverdue(today: LocalDate): Boolean = dueDate?.isBefore(today) ?: false

private fun <T, R> Part<T>.map(transform: (T) -> R): Part<R> = Part(total, items.map(transform), available)
