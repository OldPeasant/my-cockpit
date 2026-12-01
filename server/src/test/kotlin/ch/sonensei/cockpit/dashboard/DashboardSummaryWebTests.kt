package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.calendar.api.CalendarApi
import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.core.persistence.MutableClock
import ch.sonensei.cockpit.core.persistence.MutableClockTestConfiguration
import ch.sonensei.cockpit.core.settings.domain.SettingsService
import ch.sonensei.cockpit.gtd.domain.Change
import ch.sonensei.cockpit.gtd.domain.TaskChanges
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskMove
import ch.sonensei.cockpit.gtd.domain.TaskService
import ch.sonensei.cockpit.journal.habits.domain.HabitChanges
import ch.sonensei.cockpit.journal.habits.domain.HabitSchedule
import ch.sonensei.cockpit.journal.habits.domain.HabitService
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailFolderRole
import ch.sonensei.cockpit.mail.model.MailMessage
import ch.sonensei.cockpit.mail.model.MailMessageRepository
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.support.PostgresTestBase
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.context.support.WithAnonymousUser
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import ch.sonensei.cockpit.journal.habits.domain.Change as HabitChange

/**
 * `GET /api/v1/dashboard/summary` over HTTP (SPEC.md §8.7, task dash-summary-api), against Postgres, with the test clock
 * and the owner's time zone setting (default Europe/Zurich, UTC+1 in early March 2026): the contents and counts of the
 * Today, Inbox, Upcoming events and Waiting For overdue sections, the time-zone boundary of "today", the `limit` and
 * `sections` parameters and authentication.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
@WithCockpitUser
class DashboardSummaryWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val clock: MutableClock,
	@Autowired private val tasks: TaskService,
	@Autowired private val habits: HabitService,
	@Autowired private val settings: SettingsService,
	@Autowired private val mailAccounts: MailAccountRepository,
	@Autowired private val mailFolders: MailFolderRepository,
	@Autowired private val mailMessages: MailMessageRepository,
) : PostgresTestBase() {
	private val calendar = CalendarApi(mockMvc, jsonMapper)

	@BeforeEach
	@AfterEach
	fun reset() {
		jdbc.execute("delete from task_context")
		jdbc.execute("delete from task")
		jdbc.execute("delete from project")
		jdbc.execute("delete from habit_check")
		jdbc.execute("delete from habit")
		jdbc.execute("delete from mail_account")
		// Also resets the owner's time zone to its default, Europe/Zurich.
		CalendarApi.resetCalendarTables(jdbc)
	}

	@BeforeEach
	fun setUp() {
		// Wednesday 2026-03-04, 09:00 in Zurich (UTC+1).
		clock.set(NOW)
	}

	// --- helpers

	private fun read(actions: ResultActionsDsl): JsonNode = jsonMapper.readTree(actions.andReturn().response.contentAsString)

	private fun summary(query: String = ""): JsonNode =
		read(
			mockMvc.get("$SUMMARY$query").andExpect {
				status { isOk() }
				content { contentType(MediaType.APPLICATION_JSON) }
			},
		)

	private fun task(
		title: String,
		list: TaskList = TaskList.NEXT,
		due: String? = null,
		notes: String? = null,
	): UUID =
		tasks
			.create(
				null,
				list,
				TaskChanges(
					title = Change(title),
					dueDate = due?.let { Change(LocalDate.parse(it)) },
					notesMd = notes?.let { Change(it) },
				),
			).task.id

	private fun done(id: UUID) {
		tasks.complete(id) {}
	}

	private fun titles(items: JsonNode): List<String> = items.toList().map { it.get("title").asString() }

	private fun JsonNode.absent(field: String): Boolean = get(field) == null || get(field).isNull

	// --- today: tasks

	@Test
	fun `today lists open overdue tasks first, then tasks due today, without undated, future, done or tickler ones`() {
		task("Due today", TaskList.NEXT, due = "2026-03-04")
		task("Overdue in Next", TaskList.NEXT, due = "2026-03-02")
		task("Overdue in Waiting", TaskList.WAITING, due = "2026-03-01")
		task("Due today in Inbox", TaskList.INBOX, due = "2026-03-04")
		task("Due tomorrow", TaskList.NEXT, due = "2026-03-05")
		task("No date", TaskList.NEXT)
		done(task("Done overdue", TaskList.NEXT, due = "2026-03-01"))
		done(task("Done today", TaskList.NEXT, due = "2026-03-04"))
		val hidden = task("Overdue in a tickler", TaskList.NEXT, due = "2026-03-03")
		tasks.move(hidden, TaskMove(TaskList.NEXT, ticklerDate = LocalDate.parse("2026-03-10"))) {}

		val today = summary().get("today").get("tasks")

		today.get("available").asBoolean() shouldBe true
		today.get("total").asInt() shouldBe 4
		val items = today.get("items").toList()
		titles(today.get("items")).take(2) shouldContainExactlyInAnyOrder listOf("Overdue in Next", "Overdue in Waiting")
		titles(today.get("items")).drop(2) shouldContainExactlyInAnyOrder listOf("Due today", "Due today in Inbox")
		items.map { it.get("overdue").asBoolean() } shouldContainExactly listOf(true, true, false, false)
		val overdueWaiting = items.first { it.get("title").asString() == "Overdue in Waiting" }
		overdueWaiting.get("list").asString() shouldBe "WAITING"
		overdueWaiting.get("dueDate").asString() shouldBe "2026-03-01"
		overdueWaiting.get("id").asString().let(UUID::fromString)
	}

	@Test
	fun `task items carry no note contents`() {
		task("Call the plumber", TaskList.NEXT, due = "2026-03-04", notes = "Fictitious secret note: door code 0000")
		task("Return the library book", TaskList.WAITING, due = "2026-03-01", notes = "Fictitious waiting note body")

		val body =
			mockMvc
				.get(SUMMARY)
				.andReturn()
				.response.contentAsString

		body shouldContain "Call the plumber"
		body shouldNotContain "door code"
		body shouldNotContain "Fictitious waiting note body"
		val node = jsonMapper.readTree(body)
		val taskItems =
			node
				.get("today")
				.get("tasks")
				.get("items")
				.toList() + node.get("waitingOverdue").get("items").toList()
		taskItems.size shouldBe 3
		taskItems.forEach { item ->
			item
				.propertyNames()
				.toList()
				.filter { it.contains("note", ignoreCase = true) }
				.shouldBeEmpty()
		}
	}

	// --- today: events

	@Test
	fun `today's events are the occurrences of the local day, all-day and recurring included, cancelled left out, by start`() {
		calendar.createCalendar()
		calendar.createEvent("""{"title":"Late yesterday","start":"2026-03-03T22:30:00Z","end":"2026-03-03T22:45:00Z"}""")
		calendar.createEvent("""{"title":"Just after midnight","start":"2026-03-03T23:15:00Z","end":"2026-03-03T23:30:00Z"}""")
		calendar.createEvent(
			"""{"title":"Lunch","start":"2026-03-04T11:00:00Z","end":"2026-03-04T12:00:00Z","location":"Cafe Fictional",""" +
				""""description":"Fictitious agenda: private details"}""",
		)
		calendar.createEvent(
			"""{"title":"Cancelled meeting","start":"2026-03-04T13:00:00Z","end":"2026-03-04T14:00:00Z","status":"CANCELLED"}""",
		)
		calendar.createEvent("""{"title":"Holiday","allDay":true,"startDate":"2026-03-04","endDate":"2026-03-05"}""")
		calendar.createEvent(
			"""{"title":"Standup","start":"2026-03-02T08:30:00Z","end":"2026-03-02T08:45:00Z","rrule":"FREQ=DAILY;COUNT=5"}""",
		)
		calendar.createEvent("""{"title":"Late today","start":"2026-03-04T22:30:00Z","end":"2026-03-04T22:45:00Z"}""")
		calendar.createEvent("""{"title":"Tomorrow","start":"2026-03-04T23:00:00Z","end":"2026-03-04T23:30:00Z"}""")

		val body =
			mockMvc
				.get(SUMMARY)
				.andReturn()
				.response.contentAsString
		val events = jsonMapper.readTree(body).get("today").get("events")

		events.get("available").asBoolean() shouldBe true
		events.get("total").asInt() shouldBe 5
		titles(events.get("items")) shouldContainExactly listOf("Holiday", "Just after midnight", "Standup", "Lunch", "Late today")
		body shouldNotContain "private details"
		val items = events.get("items").toList()
		val holiday = items[0]
		holiday.get("allDay").asBoolean() shouldBe true
		holiday.get("startDate").asString() shouldBe "2026-03-04"
		holiday.get("endDate").asString() shouldBe "2026-03-05"
		val standup = items[2]
		standup.get("allDay").asBoolean() shouldBe false
		standup.get("start").asString() shouldBe "2026-03-04T08:30:00Z"
		standup.get("end").asString() shouldBe "2026-03-04T08:45:00Z"
		standup.get("seriesId").isNull shouldBe false
		val lunch = items[3]
		lunch.get("location").asString() shouldBe "Cafe Fictional"
		lunch.get("eventId").asString().let(UUID::fromString)
		lunch.get("calendarId").asString().let(UUID::fromString)
	}

	// --- today: habits

	@Test
	fun `today counts the habits due today and how many are done, archived and not-due ones left out`() {
		val water = habits.create(HabitChanges(name = HabitChange("Drink water"))).habit.id
		habits.create(HabitChanges(name = HabitChange("Stretch")))
		habits.create(
			HabitChanges(
				name = HabitChange("Mondays only"),
				schedule = HabitChange(HabitSchedule.WEEKDAYS),
				weekdays = HabitChange(listOf(DayOfWeek.MONDAY)),
			),
		)
		habits.create(HabitChanges(name = HabitChange("Archived habit"), archived = HabitChange(true)))
		habits.setCheck(water, LocalDate.parse("2026-03-04"), 1)

		val part = summary().get("today").get("habits")

		part.get("available").asBoolean() shouldBe true
		part.get("due").asInt() shouldBe 2
		part.get("done").asInt() shouldBe 1
		val items = part.get("items").toList()
		items.map { it.get("name").asString() } shouldContainExactly listOf("Drink water", "Stretch")
		items.map { it.get("doneToday").asBoolean() } shouldContainExactly listOf(true, false)
		items[0].get("id").asString() shouldBe water.toString()
	}

	// --- inbox

	@Test
	fun `inbox counts open Inbox tasks, and 0 unread mail when no account exists`() {
		task("Inbox one", TaskList.INBOX)
		task("Inbox two", TaskList.INBOX)
		task("Inbox three", TaskList.INBOX, due = "2026-03-20")
		done(task("Inbox done", TaskList.INBOX))
		task("Not inbox", TaskList.NEXT)

		val inbox = summary().get("inbox")

		inbox.get("tasks").get("count").asInt() shouldBe 3
		inbox.get("tasks").get("available").asBoolean() shouldBe true
		inbox.get("unreadMail").get("count").asInt() shouldBe 0
		inbox.get("unreadMail").get("available").asBoolean() shouldBe true
	}

	@Test
	fun `unread mail counts unseen cached messages in the Inbox-role folders of all accounts`() {
		val ann = mailAccounts.save(account("ann"))
		val bob = mailAccounts.save(account("bob"))
		messages(folder(ann, "INBOX", MailFolderRole.INBOX), unread = 2, read = 3)
		messages(folder(ann, "Archive", null), unread = 4, read = 0)
		messages(folder(bob, "Posteingang", MailFolderRole.INBOX), unread = 1, read = 1)

		val inbox = summary("?sections=inbox").get("inbox")

		inbox.get("unreadMail").get("count").asInt() shouldBe 3
		inbox.get("unreadMail").get("available").asBoolean() shouldBe true
		inbox.get("tasks").get("count").asInt() shouldBe 0
	}

	private fun account(user: String) =
		MailAccount(
			MailAccountType.IMAP_SMTP,
			user,
			"$user@example.com",
			"imap.example.com",
			993,
			MailSecurity.SSL_TLS,
			"smtp.example.com",
			465,
			MailSecurity.SSL_TLS,
			user,
		)

	private fun folder(
		account: MailAccount,
		path: String,
		role: MailFolderRole?,
	) = mailFolders.save(MailFolder(account.id, path, path).apply { this.role = role })

	private fun messages(
		folder: MailFolder,
		unread: Int,
		read: Int,
	) {
		var uid = 1L
		repeat(unread) { mailMessages.save(MailMessage(folder.accountId, folder.id, uid++)) }
		repeat(read) { mailMessages.save(MailMessage(folder.accountId, folder.id, uid++).apply { seen = true }) }
	}

	// --- upcoming

	@Test
	fun `upcoming lists occurrences from now to midnight seven local days ahead, cancelled left out`() {
		calendar.createCalendar()
		calendar.createEvent("""{"title":"Earlier this morning","start":"2026-03-04T06:00:00Z","end":"2026-03-04T07:00:00Z"}""")
		calendar.createEvent("""{"title":"Later today","start":"2026-03-04T15:00:00Z","end":"2026-03-04T16:00:00Z"}""")
		calendar.createEvent("""{"title":"Weekend trip","allDay":true,"startDate":"2026-03-07","endDate":"2026-03-09"}""")
		calendar.createEvent(
			"""{"title":"Cancelled dinner","start":"2026-03-06T18:00:00Z","end":"2026-03-06T19:00:00Z","status":"CANCELLED"}""",
		)
		calendar.createEvent("""{"title":"Last upcoming day","start":"2026-03-10T22:30:00Z","end":"2026-03-10T22:45:00Z"}""")
		calendar.createEvent("""{"title":"Too far","start":"2026-03-10T23:00:00Z","end":"2026-03-10T23:30:00Z"}""")

		val upcoming = summary().get("upcoming")

		upcoming.get("available").asBoolean() shouldBe true
		upcoming.get("total").asInt() shouldBe 3
		titles(upcoming.get("items")) shouldContainExactly listOf("Later today", "Weekend trip", "Last upcoming day")
	}

	// --- waiting for overdue

	@Test
	fun `waitingOverdue lists only open Waiting For tasks due before today`() {
		val late = task("Invoice from the fictional plumber", TaskList.WAITING, due = "2026-03-03")
		task("Waiting, due today", TaskList.WAITING, due = "2026-03-04")
		task("Waiting, due later", TaskList.WAITING, due = "2026-03-09")
		task("Waiting, no date", TaskList.WAITING)
		task("Next, overdue", TaskList.NEXT, due = "2026-03-01")
		done(task("Waiting, done", TaskList.WAITING, due = "2026-03-01"))

		val waiting = summary().get("waitingOverdue")

		waiting.get("available").asBoolean() shouldBe true
		waiting.get("total").asInt() shouldBe 1
		val item = waiting.get("items").single()
		item.get("id").asString() shouldBe late.toString()
		item.get("title").asString() shouldBe "Invoice from the fictional plumber"
		item.get("list").asString() shouldBe "WAITING"
		item.get("dueDate").asString() shouldBe "2026-03-03"
		item.get("overdue").asBoolean() shouldBe true
	}

	// --- time zone

	@Test
	fun `today and overdue switch at local midnight in the owner's time zone`() {
		task("Due Wednesday", TaskList.WAITING, due = "2026-03-04")
		calendar.createCalendar()
		calendar.createEvent("""{"title":"Wednesday 23:30 in Zurich","start":"2026-03-04T22:30:00Z","end":"2026-03-04T22:40:00Z"}""")
		calendar.createEvent("""{"title":"Thursday 01:30 in Zurich","start":"2026-03-05T00:30:00Z","end":"2026-03-05T00:40:00Z"}""")

		// 23:59:59 on Wednesday in Zurich: still today, not overdue.
		clock.set(Instant.parse("2026-03-04T22:59:59Z"))
		val before = summary()
		before.get("timeZone").asString() shouldBe "Europe/Zurich"
		before.get("date").asString() shouldBe "2026-03-04"
		before.get("generatedAt").asString() shouldBe "2026-03-04T22:59:59Z"
		before
			.get("today")
			.get("tasks")
			.get("items")
			.single()
			.get("overdue")
			.asBoolean() shouldBe false
		before.get("waitingOverdue").get("total").asInt() shouldBe 0
		titles(before.get("today").get("events").get("items")) shouldContainExactly listOf("Wednesday 23:30 in Zurich")

		// 00:00 on Thursday in Zurich (still Wednesday in UTC): overdue.
		clock.set(Instant.parse("2026-03-04T23:00:00Z"))
		val after = summary()
		after.get("date").asString() shouldBe "2026-03-05"
		after
			.get("today")
			.get("tasks")
			.get("items")
			.single()
			.get("overdue")
			.asBoolean() shouldBe true
		titles(after.get("waitingOverdue").get("items")) shouldContainExactly listOf("Due Wednesday")
		titles(after.get("today").get("events").get("items")) shouldContainExactly listOf("Thursday 01:30 in Zurich")

		// Same instant with the owner's time zone set to UTC: it is still Wednesday.
		settings.update(mapOf("timeZone" to "UTC"))
		val utc = summary()
		utc.get("timeZone").asString() shouldBe "UTC"
		utc.get("date").asString() shouldBe "2026-03-04"
		utc
			.get("today")
			.get("tasks")
			.get("items")
			.single()
			.get("overdue")
			.asBoolean() shouldBe false
		utc.get("waitingOverdue").get("total").asInt() shouldBe 0
		titles(utc.get("today").get("events").get("items")) shouldContainExactly listOf("Wednesday 23:30 in Zurich")
	}

	@Test
	fun `the upcoming window ends at midnight seven days ahead in the owner's time zone`() {
		calendar.createCalendar()
		// Midnight of 2026-03-11 is 23:00Z on the 10th in Zurich, 00:00Z on the 11th in UTC.
		calendar.createEvent("""{"title":"Late on the 10th","start":"2026-03-10T23:30:00Z","end":"2026-03-10T23:40:00Z"}""")

		summary().get("upcoming").get("total").asInt() shouldBe 0

		settings.update(mapOf("timeZone" to "UTC"))
		titles(summary().get("upcoming").get("items")) shouldContainExactly listOf("Late on the 10th")
	}

	// --- limit

	@Test
	fun `limit caps the items of every part at 5 by default while the totals count all`() {
		repeat(7) { task("Overdue $it", TaskList.NEXT, due = "2026-03-0${it % 3 + 1}") }
		repeat(6) { task("Waiting $it", TaskList.WAITING, due = "2026-03-02") }
		repeat(6) { habits.create(HabitChanges(name = HabitChange("Habit $it"))) }
		calendar.createCalendar()
		calendar.createEvent(
			"""{"title":"Hourly","start":"2026-03-04T09:00:00Z","end":"2026-03-04T09:10:00Z","rrule":"FREQ=HOURLY;COUNT=7"}""",
		)

		val all = summary()
		val today = all.get("today")
		today.get("tasks").get("total").asInt() shouldBe 13
		today.get("tasks").get("items").size() shouldBe 5
		today.get("events").get("total").asInt() shouldBe 7
		today.get("events").get("items").size() shouldBe 5
		today.get("habits").get("due").asInt() shouldBe 6
		today.get("habits").get("items").size() shouldBe 5
		all.get("upcoming").get("total").asInt() shouldBe 7
		all.get("upcoming").get("items").size() shouldBe 5
		all.get("waitingOverdue").get("total").asInt() shouldBe 6
		all.get("waitingOverdue").get("items").size() shouldBe 5

		val two = summary("?limit=2")
		two
			.get("today")
			.get("tasks")
			.get("items")
			.size() shouldBe 2
		two.get("waitingOverdue").get("items").size() shouldBe 2
		two.get("waitingOverdue").get("total").asInt() shouldBe 6

		val none = summary("?limit=0")
		none
			.get("today")
			.get("tasks")
			.get("items")
			.size() shouldBe 0
		none
			.get("today")
			.get("tasks")
			.get("total")
			.asInt() shouldBe 13
		none
			.get("today")
			.get("events")
			.get("items")
			.size() shouldBe 0
		none
			.get("today")
			.get("habits")
			.get("items")
			.size() shouldBe 0
		none
			.get("today")
			.get("habits")
			.get("due")
			.asInt() shouldBe 6
		none.get("upcoming").get("items").size() shouldBe 0
		none.get("upcoming").get("total").asInt() shouldBe 7

		val max = summary("?limit=50")
		max
			.get("today")
			.get("tasks")
			.get("items")
			.size() shouldBe 13
		max.get("upcoming").get("items").size() shouldBe 7
	}

	@Test
	fun `totals count beyond one page of the task service`() {
		repeat(MANY) { task("Waiting $it", TaskList.WAITING, due = "2026-03-02") }

		val waiting = summary("?sections=waitingOverdue&limit=50").get("waitingOverdue")

		waiting.get("total").asInt() shouldBe MANY
		waiting.get("items").size() shouldBe 50
	}

	@Test
	fun `a limit out of range is a 400 Problem Details`() {
		for (limit in listOf("51", "-1", "1000")) {
			mockMvc.get("$SUMMARY?limit=$limit").andExpect {
				status { isBadRequest() }
				content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
				jsonPath("$.errors[0].field") { value("limit") }
			}
		}
		mockMvc.get("$SUMMARY?limit=many").andExpect { status { isBadRequest() } }
	}

	// --- sections

	@Test
	fun `without sections all four are returned`() {
		val all = summary()
		listOf("today", "inbox", "upcoming", "waitingOverdue").forEach { all.absent(it) shouldBe false }
	}

	@Test
	fun `sections limits the response, the others are null`() {
		task("Inbox item", TaskList.INBOX)

		val some = summary("?sections=today,inbox")
		some.absent("today") shouldBe false
		some
			.get("inbox")
			.get("tasks")
			.get("count")
			.asInt() shouldBe 1
		some.absent("upcoming") shouldBe true
		some.absent("waitingOverdue") shouldBe true
		some.get("date").asString() shouldBe "2026-03-04"

		val one =
			read(
				mockMvc.get(SUMMARY) { param("sections", " waitingOverdue , waitingOverdue") }.andExpect { status { isOk() } },
			)
		one.absent("waitingOverdue") shouldBe false
		one.absent("today") shouldBe true
		one.absent("inbox") shouldBe true
		one.absent("upcoming") shouldBe true
	}

	@Test
	fun `an unknown or empty sections value is a 400 Problem Details`() {
		mockMvc.get("$SUMMARY?sections=today,weather").andExpect {
			status { isBadRequest() }
			content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
			jsonPath("$.errors[0].field") { value("sections") }
			jsonPath("$.errors[0].message") { value(org.hamcrest.Matchers.containsString("weather")) }
		}
		for (value in listOf("", ",", " ")) {
			mockMvc.get(SUMMARY) { param("sections", value) }.andExpect {
				status { isBadRequest() }
				content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
				jsonPath("$.errors[0].field") { value("sections") }
			}
		}
	}

	// --- authentication

	@Test
	@WithAnonymousUser
	fun `requires login`() {
		mockMvc.get(SUMMARY).andExpect { status { isUnauthorized() } }
	}

	companion object {
		const val SUMMARY = "/api/v1/dashboard/summary"
		const val MANY = 205
		val NOW: Instant = Instant.parse("2026-03-04T08:00:00Z")
	}
}
