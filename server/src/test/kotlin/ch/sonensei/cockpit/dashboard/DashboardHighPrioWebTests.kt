package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.core.persistence.MutableClock
import ch.sonensei.cockpit.core.persistence.MutableClockTestConfiguration
import ch.sonensei.cockpit.gtd.domain.Change
import ch.sonensei.cockpit.gtd.domain.TaskChanges
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskService
import ch.sonensei.cockpit.support.PostgresTestBase
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * The `highPrio` section of `GET /api/v1/dashboard/summary` and `highPrioSince` on every dashboard task item (task
 * dash-review-high-prio-server, SPEC.md §8.7, docs/LAUNCHER.md "High prio"), over HTTP against Postgres.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
@WithCockpitUser
class DashboardHighPrioWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val clock: MutableClock,
	@Autowired private val tasks: TaskService,
) : PostgresTestBase() {
	@BeforeEach
	@AfterEach
	fun reset() {
		jdbc.execute("update project set next_task_id = null")
		jdbc.execute("delete from checklist_item")
		jdbc.execute("delete from task_context")
		jdbc.execute("update task set next_occurrence_id = null")
		jdbc.execute("delete from task")
		jdbc.execute("delete from project")
		clock.set(NOW)
	}

	private fun summary(query: String = ""): JsonNode =
		mockMvc
			.get("$SUMMARY$query")
			.andExpect {
				status { isOk() }
				content { contentType(MediaType.APPLICATION_JSON) }
			}.andReturn()
			.response.contentAsString
			.let(jsonMapper::readTree)

	/** Creates a task, flagged high prio at [flaggedAt] when given; the clock is back at [NOW] afterwards. */
	private fun task(
		title: String,
		list: TaskList = TaskList.NEXT,
		flaggedAt: String? = null,
		due: String? = null,
	): UUID {
		flaggedAt?.let { clock.set(Instant.parse(it)) }
		try {
			return tasks
				.create(
					null,
					list,
					TaskChanges(
						title = Change(title),
						dueDate = due?.let { Change(LocalDate.parse(it)) },
						highPrio = flaggedAt?.let { Change(true) },
					),
				).task.id
		} finally {
			clock.set(NOW)
		}
	}

	private fun highPrio(query: String = ""): JsonNode {
		val section = summary(query).get("highPrio")
		check(section != null && !section.isNull) { "highPrio section is missing in the dashboard summary" }
		return section
	}

	private fun titles(part: JsonNode): List<String> = part.get("items").toList().map { it.get("title").asString() }

	private fun JsonNode.since(): String? = get("highPrioSince")?.takeUnless { it.isNull }?.asString()

	@Test
	fun `highPrio lists the open flagged tasks of any list, oldest flag first`() {
		task("Flagged Tuesday in Inbox", TaskList.INBOX, flaggedAt = "2026-03-03T10:00:00Z")
		task("Flagged Sunday in Waiting", TaskList.WAITING, flaggedAt = "2026-03-01T10:00:00Z")
		task("Flagged Monday in Next", TaskList.NEXT, flaggedAt = "2026-03-02T10:00:00Z")
		task("Not flagged", TaskList.NEXT)

		val part = highPrio()

		part.get("available").asBoolean() shouldBe true
		part.get("total").asInt() shouldBe 3
		titles(part) shouldContainExactly listOf("Flagged Sunday in Waiting", "Flagged Monday in Next", "Flagged Tuesday in Inbox")
		val first = part.get("items").first()
		first.get("list").asString() shouldBe "WAITING"
		first.since() shouldBe "2026-03-01T10:00:00Z"
		first.get("overdue").asBoolean() shouldBe false
	}

	@Test
	fun `tasks flagged at the same instant are ordered by id`() {
		val a = task("Twin A", flaggedAt = "2026-03-02T10:00:00Z")
		val b = task("Twin B", flaggedAt = "2026-03-02T10:00:00Z")

		val ids = highPrio().get("items").toList().map { UUID.fromString(it.get("id").asString()) }

		ids shouldContainExactly listOf(a, b).sorted()
	}

	@Test
	fun `completed and deleted flagged tasks are left out`() {
		task("Still open", flaggedAt = "2026-03-02T10:00:00Z")
		val done = task("Done", flaggedAt = "2026-03-01T10:00:00Z")
		tasks.complete(done) {}
		val deleted = task("In the Trash", flaggedAt = "2026-03-01T11:00:00Z")
		tasks.delete(deleted) {}

		val part = highPrio()

		part.get("total").asInt() shouldBe 1
		titles(part) shouldContainExactly listOf("Still open")
	}

	@Test
	fun `no flagged task is an empty available part`() {
		task("Plain task")

		val part = highPrio()

		part.get("available").asBoolean() shouldBe true
		part.get("total").asInt() shouldBe 0
		part.get("items").size() shouldBe 0
	}

	@Test
	fun `limit caps the items while total counts all`() {
		repeat(7) { task("Flag $it", flaggedAt = "2026-03-01T0${it + 1}:00:00Z") }

		highPrio().let {
			it.get("total").asInt() shouldBe 7
			it.get("items").size() shouldBe 5
		}
		highPrio("?limit=2").let {
			it.get("total").asInt() shouldBe 7
			titles(it) shouldContainExactly listOf("Flag 0", "Flag 1")
		}
		highPrio("?limit=0").get("items").size() shouldBe 0
	}

	@Test
	fun `sections=highPrio is accepted and returns only that section`() {
		task("Flagged", flaggedAt = "2026-03-02T10:00:00Z")

		val only = summary("?sections=highPrio")

		titles(only.get("highPrio")) shouldContainExactly listOf("Flagged")
		for (other in listOf("today", "inbox", "upcoming", "waitingOverdue")) {
			(only.get(other) == null || only.get(other).isNull) shouldBe true
		}
		val two = summary("?sections=today,highPrio")
		(two.get("today") == null || two.get("today").isNull) shouldBe false
		titles(two.get("highPrio")) shouldContainExactly listOf("Flagged")
		val without = summary("?sections=today")
		(without.get("highPrio") == null || without.get("highPrio").isNull) shouldBe true
	}

	@Test
	fun `without sections all five are returned`() {
		val all = summary()
		for (section in listOf("today", "inbox", "upcoming", "waitingOverdue", "highPrio")) {
			(all.get(section) == null || all.get(section).isNull) shouldBe false
		}
	}

	@Test
	fun `today and waitingOverdue items carry highPrioSince, null when not flagged`() {
		task("Flagged overdue", TaskList.NEXT, flaggedAt = "2026-03-02T10:00:00Z", due = "2026-03-01")
		task("Plain due today", TaskList.NEXT, due = "2026-03-04")
		task("Flagged waiting overdue", TaskList.WAITING, flaggedAt = "2026-03-01T10:00:00Z", due = "2026-03-02")
		task("Plain waiting overdue", TaskList.WAITING, due = "2026-03-02")

		val all = summary()

		val today =
			all
				.get("today")
				.get("tasks")
				.get("items")
				.toList()
				.associate { it.get("title").asString() to it }
		today.getValue("Flagged overdue").since() shouldBe "2026-03-02T10:00:00Z"
		today.getValue("Plain due today").has("highPrioSince") shouldBe true
		today.getValue("Plain due today").since() shouldBe null
		val waiting =
			all
				.get("waitingOverdue")
				.get("items")
				.toList()
				.associate { it.get("title").asString() to it }
		waiting.getValue("Flagged waiting overdue").since() shouldBe "2026-03-01T10:00:00Z"
		waiting.getValue("Plain waiting overdue").has("highPrioSince") shouldBe true
		waiting.getValue("Plain waiting overdue").since() shouldBe null
		val high = highPrio().get("items").toList().associate { it.get("title").asString() to it }
		high.keys shouldBe setOf("Flagged overdue", "Flagged waiting overdue")
		high.getValue("Flagged overdue").get("overdue").asBoolean() shouldBe true
		high.getValue("Flagged overdue").get("dueDate").asString() shouldBe "2026-03-01"
	}

	@Test
	fun `unflagging through PATCH highPrio false removes the task from the section`() {
		val id = task("Call the fictitious notary", flaggedAt = "2026-03-02T10:00:00Z")
		task("Other flag", flaggedAt = "2026-03-03T10:00:00Z")
		titles(highPrio()) shouldContainExactly listOf("Call the fictitious notary", "Other flag")

		val version =
			mockMvc
				.get("$TASKS/$id")
				.andReturn()
				.response.contentAsString
				.let(jsonMapper::readTree)
				.get("version")
				.asLong()
		mockMvc
			.patch("$TASKS/$id") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				header("If-Match", "\"$version\"")
				content = """{"highPrio":false}"""
			}.andExpect { status { isOk() } }

		titles(highPrio()) shouldContainExactly listOf("Other flag")
	}

	companion object {
		const val SUMMARY = "/api/v1/dashboard/summary"
		const val TASKS = "/api/v1/tasks"

		// Wednesday 2026-03-04, 09:00 in Zurich (UTC+1).
		val NOW: Instant = Instant.parse("2026-03-04T08:00:00Z")
	}
}
