package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.calendar.api.CalendarEventService
import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.gtd.domain.Change
import ch.sonensei.cockpit.gtd.domain.TaskChanges
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskService
import ch.sonensei.cockpit.journal.habits.domain.HabitService
import ch.sonensei.cockpit.mail.imap.MailAccountService
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.support.PostgresTestBase
import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate

/**
 * The dashboard summary when one of its sources fails (task dash-summary-api): the failed part is marked
 * `available: false` with count/total 0 and no items, the rest of the response is returned as usual with status 200,
 * and the failure's message does not reach the client.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithCockpitUser
class DashboardSummaryPartialFailureWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val tasks: TaskService,
) : PostgresTestBase() {
	@MockkBean(relaxed = true)
	private lateinit var mailAccounts: MailAccountService

	@MockkBean(relaxed = true)
	private lateinit var habits: HabitService

	@MockkBean(relaxed = true)
	private lateinit var events: CalendarEventService

	@BeforeEach
	@AfterEach
	fun reset() {
		jdbc.execute("delete from task_context")
		jdbc.execute("delete from task")
		jdbc.execute("delete from project")
	}

	private fun summary(): Pair<String, JsonNode> {
		val body =
			mockMvc
				.get(SUMMARY)
				.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
		return body to jsonMapper.readTree(body)
	}

	private fun task(
		title: String,
		list: TaskList,
		due: LocalDate? = null,
	) = tasks.create(null, list, TaskChanges(title = Change(title), dueDate = due?.let { Change(it) }))

	@Test
	fun `a failing mail source marks only the unread mail count unavailable`() {
		every { mailAccounts.list() } throws IllegalStateException("fictitious-imap-secret for jane@example.test")
		every { habits.list(any()) } returns emptyList()
		every { events.occurrences(any(), any(), any()) } returns emptyList()
		task("Inbox item", TaskList.INBOX)
		task("Overdue item", TaskList.NEXT, LocalDate.parse("2020-01-01"))

		val (body, summary) = summary()

		summary
			.get("inbox")
			.get("unreadMail")
			.get("available")
			.asBoolean() shouldBe false
		summary
			.get("inbox")
			.get("unreadMail")
			.get("count")
			.asInt() shouldBe 0
		summary
			.get("inbox")
			.get("tasks")
			.get("available")
			.asBoolean() shouldBe true
		summary
			.get("inbox")
			.get("tasks")
			.get("count")
			.asInt() shouldBe 1
		summary
			.get("today")
			.get("tasks")
			.get("available")
			.asBoolean() shouldBe true
		summary
			.get("today")
			.get("tasks")
			.get("total")
			.asInt() shouldBe 1
		summary
			.get("today")
			.get("events")
			.get("available")
			.asBoolean() shouldBe true
		summary
			.get("today")
			.get("habits")
			.get("available")
			.asBoolean() shouldBe true
		summary.get("upcoming").get("available").asBoolean() shouldBe true
		summary.get("waitingOverdue").get("available").asBoolean() shouldBe true
		body shouldNotContain "fictitious-imap-secret"
	}

	@Test
	fun `an account whose folders cannot be read marks the unread mail count unavailable`() {
		// An account the mail service lists but that is not stored: reading its folders fails.
		every { mailAccounts.list() } returns
			listOf(
				MailAccount(
					MailAccountType.IMAP_SMTP,
					"Ghost",
					"ghost@example.test",
					"imap.example.test",
					993,
					MailSecurity.SSL_TLS,
					"smtp.example.test",
					465,
					MailSecurity.SSL_TLS,
					"ghost",
				),
			)

		val (_, summary) = summary()

		summary
			.get("inbox")
			.get("unreadMail")
			.get("available")
			.asBoolean() shouldBe false
		summary
			.get("inbox")
			.get("tasks")
			.get("available")
			.asBoolean() shouldBe true
	}

	@Test
	fun `failing calendar and habit sources mark their parts unavailable, tasks still load`() {
		every { mailAccounts.list() } returns emptyList()
		every { habits.list(any()) } throws IllegalStateException("fictitious habit failure")
		every { events.occurrences(any(), any(), any()) } throws IllegalStateException("fictitious calendar failure")
		task("Waiting item", TaskList.WAITING, LocalDate.parse("2020-01-01"))

		val (body, summary) = summary()

		val today = summary.get("today")
		today.get("events").get("available").asBoolean() shouldBe false
		today.get("events").get("total").asInt() shouldBe 0
		today.get("events").get("items").size() shouldBe 0
		today.get("habits").get("available").asBoolean() shouldBe false
		today.get("habits").get("due").asInt() shouldBe 0
		today.get("habits").get("done").asInt() shouldBe 0
		today.get("habits").get("items").size() shouldBe 0
		summary.get("upcoming").get("available").asBoolean() shouldBe false
		summary.get("upcoming").get("total").asInt() shouldBe 0
		today.get("tasks").get("available").asBoolean() shouldBe true
		today.get("tasks").get("total").asInt() shouldBe 1
		summary.get("waitingOverdue").get("available").asBoolean() shouldBe true
		summary.get("waitingOverdue").get("total").asInt() shouldBe 1
		summary
			.get("inbox")
			.get("unreadMail")
			.get("available")
			.asBoolean() shouldBe true
		body shouldNotContain "fictitious"
	}

	companion object {
		const val SUMMARY = "/api/v1/dashboard/summary"
	}
}
