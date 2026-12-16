package ch.sonensei.cockpit.dashboard.domain

import ch.sonensei.cockpit.calendar.api.CalendarEventService
import ch.sonensei.cockpit.calendar.model.EventStatus
import ch.sonensei.cockpit.calendar.recurrence.Occurrence
import ch.sonensei.cockpit.core.settings.domain.SettingsService
import ch.sonensei.cockpit.core.web.CursorPage
import ch.sonensei.cockpit.core.web.CursorRequest
import ch.sonensei.cockpit.gtd.domain.DueFilter
import ch.sonensei.cockpit.gtd.domain.Task
import ch.sonensei.cockpit.gtd.domain.TaskFilter
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskService
import ch.sonensei.cockpit.journal.habits.domain.HabitService
import ch.sonensei.cockpit.journal.habits.domain.HabitView
import ch.sonensei.cockpit.mail.imap.MailAccountService
import ch.sonensei.cockpit.mail.imap.MailFolderService
import ch.sonensei.cockpit.mail.imap.MailFolderUnreadCounts
import ch.sonensei.cockpit.mail.model.MailFolderRole
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The sections of the dashboard summary (SPEC.md §8.7). */
enum class DashboardSection(
	val key: String,
) {
	TODAY("today"),
	INBOX("inbox"),
	UPCOMING("upcoming"),
	WAITING_OVERDUE("waitingOverdue"),
	HIGH_PRIO("highPrio"),
	;

	companion object {
		fun byKey(key: String): DashboardSection? = entries.firstOrNull { it.key == key }
	}
}

/**
 * One part of a section: its [total] and its first [items]. A part whose source failed is not [available]; it then
 * has total 0 and no items.
 */
data class Part<T>(
	val total: Int,
	val items: List<T>,
	val available: Boolean = true,
) {
	companion object {
		fun <T> unavailable(): Part<T> = Part(0, emptyList(), false)
	}
}

/** Habits due today: how many are due and done, and the first of them. */
data class HabitsPart(
	val due: Int,
	val done: Int,
	val items: List<HabitView>,
	val available: Boolean = true,
)

/** A task of the Today section; [overdue] when the overdue filter (due date before today) returned it. */
data class TodayTask(
	val task: Task,
	val overdue: Boolean,
)

data class TodaySummary(
	val tasks: Part<TodayTask>,
	val events: Part<Occurrence>,
	val habits: HabitsPart,
)

data class InboxSummary(
	val tasks: Part<Nothing>,
	val unreadMail: Part<Nothing>,
)

data class DashboardSummary(
	val generatedAt: Instant,
	val timeZone: ZoneId,
	val date: LocalDate,
	val today: TodaySummary?,
	val inbox: InboxSummary?,
	val upcoming: Part<Occurrence>?,
	val waitingOverdue: Part<Task>?,
	val highPrio: Part<Task>? = null,
)

/**
 * The dashboard summary for external clients such as a launcher (SPEC.md §8.7): the Today, Inbox, Upcoming events,
 * Waiting For overdue and High prio sections with the same contents as the web dashboard, in one call. It reads only through the
 * GTD, calendar, habit and mail services and keeps no state. Each part (e.g. the unread mail count) is read on its
 * own: when its source fails, that part is marked unavailable and the rest of the summary is still returned. "Today"
 * and "now" are in the owner's time zone setting.
 */
@Service
class DashboardSummaryService(
	private val tasks: TaskService,
	private val events: CalendarEventService,
	private val habits: HabitService,
	private val mailAccounts: MailAccountService,
	private val mailFolders: MailFolderService,
	private val unreadCounts: MailFolderUnreadCounts,
	private val settings: SettingsService,
	private val clock: Clock,
) {
	fun summary(
		sections: Set<DashboardSection>,
		limit: Int,
	): DashboardSummary {
		val zone = settings.timeZone()
		val now = clock.instant()
		val today = LocalDate.ofInstant(now, zone)
		return DashboardSummary(
			generatedAt = now,
			timeZone = zone,
			date = today,
			today = if (DashboardSection.TODAY in sections) today(today, zone, limit) else null,
			inbox = if (DashboardSection.INBOX in sections) inbox() else null,
			upcoming =
				if (DashboardSection.UPCOMING in sections) {
					part("upcoming events") { occurrences(now, today.plusDays(UPCOMING_DAYS).atStartOfDay(zone).toInstant(), zone) }
						.limited(limit)
				} else {
					null
				},
			waitingOverdue =
				if (DashboardSection.WAITING_OVERDUE in sections) {
					part("waiting for tasks") { allTasks(TaskFilter(list = TaskList.WAITING, due = DueFilter.OVERDUE)) }.limited(limit)
				} else {
					null
				},
			highPrio = if (DashboardSection.HIGH_PRIO in sections) part("high prio tasks") { highPrioTasks() }.limited(limit) else null,
		)
	}

	/** Every open high-prio task of any list, oldest flag first (SPEC.md §5.2 "High prio"). */
	private fun highPrioTasks(): List<Task> =
		allTasks(TaskFilter()).filter { it.isHighPrio }.sortedWith(compareBy({ it.highPrioSince }, { it.id }))

	private fun today(
		today: LocalDate,
		zone: ZoneId,
		limit: Int,
	): TodaySummary {
		val taskPart =
			part("today's tasks") {
				// The flag comes from the query that returned the task, so it can't contradict the filter at midnight.
				val overdue = allTasks(TaskFilter(due = DueFilter.OVERDUE)).map { TodayTask(it, true) }
				val due = allTasks(TaskFilter(due = DueFilter.TODAY)).map { TodayTask(it, false) }
				(overdue + due).distinctBy { it.task.id }
			}.limited(limit)
		val eventPart =
			part("today's events") {
				occurrences(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant(), zone)
			}.limited(limit)
		val habitPart =
			try {
				val due = habits.list(archived = false).filter { it.stats.dueToday }
				HabitsPart(due.size, due.count { it.stats.doneToday }, due.take(limit))
			} catch (e: RuntimeException) {
				log.warn("Dashboard summary: habits unavailable ({})", e.javaClass.simpleName)
				HabitsPart(0, 0, emptyList(), available = false)
			}
		return TodaySummary(taskPart, eventPart, habitPart)
	}

	private fun inbox(): InboxSummary {
		val inboxTasks = count("inbox tasks") { allTasks(TaskFilter(list = TaskList.INBOX)).size }
		val unread =
			count("unread mail") {
				mailAccounts.list().sumOf { account ->
					val inboxes = mailFolders.list(account.id).filter { it.role == MailFolderRole.INBOX }
					unreadCounts.of(account.id, inboxes).values.sum()
				}
			}
		return InboxSummary(inboxTasks, unread)
	}

	/** The occurrences from [from] to [to], cancelled ones left out, by start (all-day ones at their day's midnight). */
	private fun occurrences(
		from: Instant,
		to: Instant,
		zone: ZoneId,
	): List<Occurrence> =
		events
			.occurrences(from, to, null)
			.filter { it.event.status != EventStatus.CANCELLED }
			.sortedWith(compareBy({ it.start ?: it.startDate?.atStartOfDay(zone)?.toInstant() }, { it.event.id }))

	private fun <T> part(
		source: String,
		read: () -> List<T>,
	): List<T>? =
		try {
			read()
		} catch (e: RuntimeException) {
			// The exception message may carry server responses; only its type is logged.
			log.warn("Dashboard summary: {} unavailable ({})", source, e.javaClass.simpleName)
			null
		}

	private fun count(
		source: String,
		read: () -> Int,
	): Part<Nothing> = part(source) { listOf(read()) }?.let { Part(it.single(), emptyList()) } ?: Part.unavailable()

	private fun <T> List<T>?.limited(limit: Int): Part<T> = this?.let { Part(it.size, it.take(limit)) } ?: Part.unavailable()

	/** Every open task matching [filter] (not in a tickler), in list order. */
	private fun allTasks(filter: TaskFilter): List<Task> = collect { tasks.list(filter, it) }

	private fun <T> collect(fetch: (CursorRequest) -> CursorPage<T>): List<T> {
		val result = mutableListOf<T>()
		var request = CursorRequest(null, CursorRequest.MAX_LIMIT)
		while (true) {
			val page = fetch(request)
			result += page.items
			val next = page.nextCursor ?: return result
			request = CursorRequest.of(next, CursorRequest.MAX_LIMIT)
		}
	}

	companion object {
		private val log = LoggerFactory.getLogger(DashboardSummaryService::class.java)

		/** The Upcoming events section looks this many local days ahead (to midnight), like the web widget. */
		const val UPCOMING_DAYS = 7L
		const val DEFAULT_LIMIT = 5
		const val MAX_LIMIT = 50
	}
}
