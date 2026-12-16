package ch.sonensei.cockpit.gtd

import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.core.persistence.MutableClock
import ch.sonensei.cockpit.core.persistence.MutableClockTestConfiguration
import ch.sonensei.cockpit.core.settings.domain.SettingsService
import ch.sonensei.cockpit.support.PostgresTestBase
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

/**
 * Edge cases of the high prio flag (gtd-high-prio, SPEC.md §5.2, §4.5 `!!`): Inbox processing and other moves, the
 * read-only `highPrioSince`, validation as Problem Details, done tasks and the capture endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
@WithCockpitUser
class HighPrioEdgeCaseWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val clock: MutableClock,
	@Autowired private val settings: SettingsService,
	@Autowired private val jdbc: JdbcTemplate,
) : PostgresTestBase() {
	@BeforeEach
	fun reset() {
		jdbc.execute("update project set next_task_id = null")
		jdbc.execute("delete from checklist_item")
		jdbc.execute("delete from task_context")
		jdbc.execute("update task set next_occurrence_id = null")
		jdbc.execute("delete from task")
		jdbc.execute("delete from search_document")
		settings.update(mapOf("timeZone" to "Europe/Zurich"))
		clock.set(MutableClockTestConfiguration.START) // Sunday 2026-03-01, 09:00 in Europe/Zurich
	}

	@AfterEach
	fun resetTimeZone() {
		settings.update(mapOf("timeZone" to null))
	}

	private fun ResultActionsDsl.json(): JsonNode = andReturn().response.contentAsString.let(jsonMapper::readTree)

	private fun ResultActionsDsl.isProblem(
		status: Int,
		vararg fields: String,
	) = andExpect {
		status { isEqualTo(status) }
		content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
		fields.forEach { field -> jsonPath("$.errors[?(@.field == '$field')]") { isNotEmpty() } }
	}

	private fun createJson(body: String): JsonNode =
		mockMvc
			.post(BASE) {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = body
			}.andExpect { status { isCreated() } }
			.json()

	private fun create(body: String): String = createJson(body)["id"].asString()

	private fun task(id: String): JsonNode = mockMvc.get("$BASE/$id").andExpect { status { isOk() } }.json()

	private fun version(id: String): Long = task(id)["version"].asLong()

	private fun patch(
		id: String,
		body: String,
	) = mockMvc.patch("$BASE/$id") {
		with(csrf())
		contentType = MediaType.APPLICATION_JSON
		header("If-Match", "\"${version(id)}\"")
		content = body
	}

	private fun move(
		id: String,
		body: String,
	) = mockMvc.post("$BASE/$id/move") {
		with(csrf())
		contentType = MediaType.APPLICATION_JSON
		content = body
	}

	private fun action(
		id: String,
		name: String,
	): JsonNode =
		mockMvc
			.post("$BASE/$id/$name") {
				with(csrf())
				header("If-Match", "\"${version(id)}\"")
			}.andExpect { status { isOk() } }
			.json()

	private fun capture(body: String) =
		mockMvc.post("/api/v1/capture") {
			with(csrf())
			contentType = MediaType.APPLICATION_JSON
			content = body
		}

	private fun preview(text: String): JsonNode =
		mockMvc
			.post("/api/v1/capture/preview") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = jsonMapper.writeValueAsString(mapOf("text" to text))
			}.andExpect { status { isOk() } }
			.json()

	private fun JsonNode.since(): String? = get("highPrioSince")?.takeUnless { it.isNull }?.asString()

	private fun JsonNode.highPrio(): Boolean = get("highPrio").asBoolean()

	// --- Inbox processing and other moves

	@Test
	fun `processing an Inbox task to Someday clears the flag, moving it back does not restore it`() {
		val id = create("""{"title":"Learn the guitar","highPrio":true}""")
		task(id)["list"].asString() shouldBe "INBOX"
		val versionBefore = version(id)

		val moved = move(id, """{"list":"SOMEDAY"}""").andExpect { status { isOk() } }.json()
		moved.highPrio() shouldBe false
		moved.since() shouldBe null
		(moved["version"].asLong() > versionBefore) shouldBe true

		move(id, """{"list":"NEXT"}""").andExpect { status { isOk() } }
		task(id).highPrio() shouldBe false
		task(id).since() shouldBe null
	}

	@Test
	fun `processing an Inbox task to Next with a tickler date clears the flag`() {
		val id = create("""{"title":"Ask about the renewal","highPrio":true}""")
		val moved = move(id, """{"list":"NEXT","ticklerDate":"2026-03-02"}""").andExpect { status { isOk() } }.json()
		moved["list"].asString() shouldBe "NEXT"
		moved["ticklerDate"].asString() shouldBe "2026-03-02"
		moved.highPrio() shouldBe false
	}

	@Test
	fun `a refused move with a tickler date in the past keeps the flag`() {
		val id = create("""{"title":"Ask about the renewal","highPrio":true}""")
		move(id, """{"list":"NEXT","ticklerDate":"2026-03-01"}""").isProblem(400, "ticklerDate")
		task(id).since() shouldBe "2026-03-01T08:00:00Z"
	}

	@Test
	fun `moves to Next, Waiting and Scheduled without a tickler keep the flag and its time`() {
		val id = create("""{"title":"Renew the passport","highPrio":true}""")
		clock.advance(Duration.ofHours(5))
		listOf(
			"""{"list":"NEXT"}""",
			"""{"list":"WAITING","waitingForText":"Registry office"}""",
			"""{"list":"SCHEDULED","scheduledDate":"2026-03-09"}""",
		).forEach { body ->
			val moved = move(id, body).andExpect { status { isOk() } }.json()
			moved.highPrio() shouldBe true
			moved.since() shouldBe "2026-03-01T08:00:00Z"
		}
	}

	// --- validation and the read-only time

	@Test
	fun `setting the flag on a Someday task is refused with a highPrio Problem and changes nothing`() {
		val id = create("""{"title":"Learn Esperanto","list":"SOMEDAY"}""")
		val versionBefore = version(id)
		patch(id, """{"highPrio":true}""").isProblem(400, "highPrio")
		task(id).highPrio() shouldBe false
		version(id) shouldBe versionBefore
	}

	@Test
	fun `setting the flag on a task in a tickler is refused with a highPrio Problem`() {
		val id = create("""{"title":"Check the offer again"}""")
		move(id, """{"list":"INBOX","ticklerDate":"2026-03-10"}""").andExpect { status { isOk() } }
		patch(id, """{"highPrio":true}""").isProblem(400, "highPrio")
		task(id).highPrio() shouldBe false
		// Clearing a flag that is not set is fine there.
		patch(id, """{"highPrio":false}""").andExpect { status { isOk() } }
	}

	@Test
	fun `creating a Someday task with the flag is a highPrio Problem, without it is fine`() {
		mockMvc
			.post(BASE) {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = """{"title":"Learn Esperanto","list":"SOMEDAY","highPrio":true}"""
			}.isProblem(400, "highPrio")
		jdbc.queryForObject("select count(*) from task", Long::class.java) shouldBe 0
		task(create("""{"title":"Learn Esperanto","list":"SOMEDAY","highPrio":false}""")).highPrio() shouldBe false
	}

	@Test
	fun `highPrioSince is read-only and a non-boolean highPrio is refused`() {
		val id = create("""{"title":"Call the bank"}""")
		patch(id, """{"highPrioSince":"2026-01-01T00:00:00Z"}""").isProblem(400, "highPrioSince")
		patch(id, """{"highPrio":"soon"}""").isProblem(400, "highPrio")
		task(id).since() shouldBe null
	}

	@Test
	fun `false on a task that is not high prio keeps it unset, every response carries highPrio`() {
		val id = create("""{"title":"Call the bank","highPrio":false}""")
		patch(id, """{"highPrio":false}""").andExpect {
			status { isOk() }
			jsonPath("$.highPrio") { value(false) }
		}
		task(id).since() shouldBe null
	}

	@Test
	fun `setting the flag returns the new ETag and a stale one is refused afterwards`() {
		val id = create("""{"title":"Call the bank"}""")
		val stale = version(id)
		patch(id, """{"highPrio":true}""").andExpect {
			status { isOk() }
			header { string(HttpHeaders.ETAG, "\"${stale + 1}\"") }
			jsonPath("$.highPrio") { value(true) }
			jsonPath("$.highPrioSince") { value("2026-03-01T08:00:00Z") }
		}
		mockMvc
			.patch("$BASE/$id") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				header("If-Match", "\"$stale\"")
				content = """{"highPrio":false}"""
			}.isProblem(412)
		task(id).highPrio() shouldBe true
	}

	// --- done tasks

	@Test
	fun `a done task keeps the flag when uncompleted and may be flagged or unflagged while done`() {
		val id = create("""{"title":"Pay the invoice","list":"NEXT","highPrio":true}""")
		action(id, "complete").since() shouldBe "2026-03-01T08:00:00Z"
		action(id, "uncomplete").since() shouldBe "2026-03-01T08:00:00Z"

		val other = create("""{"title":"Send the report","list":"NEXT"}""")
		action(other, "complete")
		clock.advance(Duration.ofMinutes(30))
		patch(other, """{"highPrio":true}""").andExpect { status { isOk() } }
		task(other).since() shouldBe "2026-03-01T08:30:00Z"
		patch(other, """{"highPrio":false}""").andExpect { status { isOk() } }
		task(other).highPrio() shouldBe false
	}

	@Test
	fun `the next occurrence of a FIXED recurring high-prio task starts without the flag`() {
		val id =
			create(
				"""{"title":"Bins","list":"NEXT","highPrio":true,"dueDate":"2026-03-01","recurrenceRule":"FREQ=WEEKLY","recurrenceMode":"FIXED"}""",
			)
		action(id, "complete").highPrio() shouldBe true
		val next = jdbc.queryForObject("select next_occurrence_id::text from task where id = ?::uuid", String::class.java, id)!!
		task(next).let {
			it.highPrio() shouldBe false
			it["dueDate"].asString() shouldBe "2026-03-08"
		}
	}

	// --- capture

	@Test
	fun `the preview always carries highPrio, false without a standalone !!`() {
		preview("Call the bank")["highPrio"].isBoolean shouldBe true
		preview("Call the bank").highPrio() shouldBe false
		preview("Wow !!! nice").let {
			it.highPrio() shouldBe false
			it["title"].asString() shouldBe "Wow !!! nice"
		}
	}

	@Test
	fun `!! alone on the first line flags the task titled by the next line`() {
		val preview = preview("!! !today\nCall the bank\nabout the card")
		preview.highPrio() shouldBe true
		preview["title"].asString() shouldBe "Call the bank"
		preview["dueDate"].asString() shouldBe "2026-03-01"

		val captured = capture("""{"text":"!!\nCall the bank\nabout the card"}""").andExpect { status { isCreated() } }.json()
		captured.highPrio() shouldBe true
		captured.since() shouldBe "2026-03-01T08:00:00Z"
		captured["title"].asString() shouldBe "Call the bank"
		captured["notesMd"].asString() shouldBe "about the card"
	}

	@Test
	fun `a capture of only !! has no title and creates nothing`() {
		capture("""{"text":"!!"}""").isProblem(400, "text")
		jdbc.queryForObject("select count(*) from task", Long::class.java) shouldBe 0
	}

	@Test
	fun `a capture without parsing keeps !! as text and is not high prio`() {
		val captured = capture("""{"text":"Call the bank !!","parse":false}""").andExpect { status { isCreated() } }.json()
		captured.highPrio() shouldBe false
		captured["title"].asString() shouldBe "Call the bank !!"
	}

	@Test
	fun `!! with a waiting token captures a high-prio Waiting For task`() {
		val captured = capture("""{"text":"Offer from the landlord ^Anna !!"}""").andExpect { status { isCreated() } }.json()
		captured["list"].asString() shouldBe "WAITING"
		captured["waitingForText"].asString() shouldBe "Anna"
		captured.highPrio() shouldBe true
	}

	private companion object {
		const val BASE = "/api/v1/tasks"
	}
}
