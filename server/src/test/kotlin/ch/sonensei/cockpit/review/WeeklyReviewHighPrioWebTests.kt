package ch.sonensei.cockpit.review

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
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * The "High prio" block of weekly review step 6 (`GET /api/v1/weekly-reviews/steps/next-actions`, field `highPrio`;
 * task dash-review-high-prio-server, SPEC.md §8.6): open high-prio tasks of any list, oldest flag first, separate from
 * the stale/next list; unflagging works through the normal task PATCH.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
@WithCockpitUser
class WeeklyReviewHighPrioWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val clock: MutableClock,
	@Autowired private val tasks: TaskService,
) : PostgresTestBase() {
	@BeforeEach
	@AfterEach
	fun reset() {
		jdbc.execute("delete from weekly_review")
		jdbc.execute("update project set next_task_id = null")
		jdbc.execute("delete from checklist_item")
		jdbc.execute("delete from task_context")
		jdbc.execute("update task set next_occurrence_id = null")
		jdbc.execute("delete from task")
		jdbc.execute("delete from project")
		clock.set(NOW)
	}

	private fun read(path: String): JsonNode =
		mockMvc
			.get(path)
			.andExpect { status { isOk() } }
			.andReturn()
			.response.contentAsString
			.let(jsonMapper::readTree)

	private fun step(query: String = ""): JsonNode = read("$REVIEWS/steps/next-actions$query")

	/** Creates a task at [at], flagged high prio when [flagged]; the clock is back at [NOW] afterwards. */
	private fun task(
		title: String,
		list: TaskList,
		at: Instant = NOW,
		flagged: Boolean = false,
	): UUID {
		clock.set(at)
		try {
			return tasks
				.create(null, list, TaskChanges(title = Change(title), highPrio = Change(true).takeIf { flagged }))
				.task.id
		} finally {
			clock.set(NOW)
		}
	}

	private fun highPrioTitles(node: JsonNode): List<String> = node.get("highPrio").toList().map { it.get("title").asString() }

	private fun nextTitles(node: JsonNode): List<String> = node.get("items").toList().map { it.get("task").get("title").asString() }

	@Test
	fun `the step lists open flagged tasks of any list, oldest flag first, as full tasks`() {
		task("Flagged Tuesday in Inbox", TaskList.INBOX, Instant.parse("2026-03-03T10:00:00Z"), flagged = true)
		task("Flagged Sunday in Waiting", TaskList.WAITING, Instant.parse("2026-03-01T10:00:00Z"), flagged = true)
		task("Flagged Monday in Next", TaskList.NEXT, Instant.parse("2026-03-02T10:00:00Z"), flagged = true)
		task("Plain next", TaskList.NEXT)

		val result = step()

		highPrioTitles(result) shouldContainExactly
			listOf("Flagged Sunday in Waiting", "Flagged Monday in Next", "Flagged Tuesday in Inbox")
		val first = result.get("highPrio").first()
		first.get("highPrio").asBoolean() shouldBe true
		first.get("highPrioSince").asString() shouldBe "2026-03-01T10:00:00Z"
		first.get("list").asString() shouldBe "WAITING"
		first.has("version") shouldBe true
	}

	@Test
	fun `the high prio block is separate from the stale and next list`() {
		task("Flagged stale next", TaskList.NEXT, NOW.minus(Duration.ofDays(40)), flagged = true)
		task("Fresh next", TaskList.NEXT)
		task("Flagged inbox", TaskList.INBOX, NOW.minus(Duration.ofDays(1)), flagged = true)

		val result = step()

		nextTitles(result) shouldContainExactly listOf("Flagged stale next", "Fresh next")
		result
			.get("items")
			.first()
			.get("stale")
			.asBoolean() shouldBe true
		highPrioTitles(result) shouldContainExactly listOf("Flagged stale next", "Flagged inbox")
		// olderThanDays changes only the stale list, not the high prio block.
		highPrioTitles(step("?olderThanDays=3650")) shouldContainExactly listOf("Flagged stale next", "Flagged inbox")
	}

	@Test
	fun `tasks flagged at the same instant are ordered by id`() {
		val at = Instant.parse("2026-03-02T10:00:00Z")
		val a = task("Twin A", TaskList.NEXT, at, flagged = true)
		val b = task("Twin B", TaskList.INBOX, at, flagged = true)

		step().get("highPrio").toList().map { UUID.fromString(it.get("id").asString()) } shouldContainExactly listOf(a, b).sorted()
	}

	@Test
	fun `completed and deleted flagged tasks are left out`() {
		task("Still open", TaskList.NEXT, Instant.parse("2026-03-02T10:00:00Z"), flagged = true)
		val done = task("Done", TaskList.NEXT, Instant.parse("2026-03-01T10:00:00Z"), flagged = true)
		tasks.complete(done) {}
		val deleted = task("Trashed", TaskList.WAITING, Instant.parse("2026-03-01T11:00:00Z"), flagged = true)
		tasks.delete(deleted) {}

		highPrioTitles(step()) shouldContainExactly listOf("Still open")
	}

	@Test
	fun `without flagged tasks the block is an empty array`() {
		task("Plain next", TaskList.NEXT)

		val result = step()

		result.get("highPrio").isArray shouldBe true
		result.get("highPrio").size() shouldBe 0
		nextTitles(result) shouldContainExactly listOf("Plain next")
	}

	@Test
	fun `unflagging through the normal task PATCH removes the task from the block`() {
		val id = task("Renew the fictitious passport", TaskList.NEXT, Instant.parse("2026-03-02T10:00:00Z"), flagged = true)
		highPrioTitles(step()) shouldContainExactly listOf("Renew the fictitious passport")

		val version = read("$TASKS/$id").get("version").asLong()
		mockMvc
			.patch("$TASKS/$id") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				header("If-Match", "\"$version\"")
				content = """{"highPrio":false}"""
			}.andExpect { status { isOk() } }

		val after = step()
		highPrioTitles(after) shouldContainExactly emptyList()
		nextTitles(after) shouldContainExactly listOf("Renew the fictitious passport")
	}

	companion object {
		const val REVIEWS = "/api/v1/weekly-reviews"
		const val TASKS = "/api/v1/tasks"

		// Wednesday 2026-03-04, 09:00 in Zurich (UTC+1).
		val NOW: Instant = Instant.parse("2026-03-04T08:00:00Z")
	}
}
