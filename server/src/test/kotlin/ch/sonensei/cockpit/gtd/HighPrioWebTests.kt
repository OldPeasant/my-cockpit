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

/** The high prio flag of a task (gtd-high-prio, SPEC.md §5.2, §4.5 `!!`). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
@WithCockpitUser
class HighPrioWebTests(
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

	private fun create(body: String): JsonNode =
		mockMvc
			.post(BASE) {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = body
			}.andExpect { status { isCreated() } }
			.json()

	private fun task(id: String): JsonNode = mockMvc.get("$BASE/$id").andExpect { status { isOk() } }.json()

	private fun patch(
		id: String,
		body: String,
	) = mockMvc.patch("$BASE/$id") {
		with(csrf())
		contentType = MediaType.APPLICATION_JSON
		header("If-Match", "\"${task(id)["version"].asLong()}\"")
		content = body
	}

	private fun move(
		id: String,
		body: String,
	): JsonNode =
		mockMvc
			.post("$BASE/$id/move") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = body
			}.andExpect { status { isOk() } }
			.json()

	private fun JsonNode.since(): String? = get("highPrioSince")?.takeUnless { it.isNull }?.asString()

	@Test
	fun `a new task is not high prio, true sets the time, true again keeps it, false clears it`() {
		val id = create("""{"title":"Call the bank"}""")["id"].asString()
		task(id)["highPrio"].asBoolean() shouldBe false
		task(id).since() shouldBe null

		patch(id, """{"highPrio":true}""").andExpect { status { isOk() } }
		val first = task(id)
		first["highPrio"].asBoolean() shouldBe true
		first.since() shouldBe "2026-03-01T08:00:00Z"

		clock.advance(Duration.ofDays(3))
		patch(id, """{"highPrio":true}""").andExpect { status { isOk() } }
		task(id).since() shouldBe "2026-03-01T08:00:00Z"

		patch(id, """{"highPrio":false}""").andExpect { status { isOk() } }
		task(id)["highPrio"].asBoolean() shouldBe false
		task(id).since() shouldBe null
	}

	@Test
	fun `create accepts highPrio, null and Someday are rejected as Problem Details`() {
		create("""{"title":"Pay the rent","list":"NEXT","highPrio":true}""").since() shouldBe "2026-03-01T08:00:00Z"
		val id = create("""{"title":"Plan the trip"}""")["id"].asString()
		patch(id, """{"highPrio":null}""").andExpect {
			status { isBadRequest() }
			content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
		}
		mockMvc
			.post(BASE) {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				content = """{"title":"Learn Esperanto","list":"SOMEDAY","highPrio":true}"""
			}.andExpect { status { isBadRequest() } }
	}

	@Test
	fun `a stale ETag is refused with 412 and changes nothing`() {
		val id = create("""{"title":"Call the bank"}""")["id"].asString()
		mockMvc
			.patch("$BASE/$id") {
				with(csrf())
				contentType = MediaType.APPLICATION_JSON
				header("If-Match", "\"999\"")
				content = """{"highPrio":true}"""
			}.andExpect { status { isPreconditionFailed() } }
		task(id).since() shouldBe null
	}

	@Test
	fun `moving to Someday or into a tickler clears the flag, other moves keep it`() {
		val someday = create("""{"title":"Write a book","list":"NEXT","highPrio":true}""")["id"].asString()
		move(someday, """{"list":"WAITING"}""").since() shouldBe "2026-03-01T08:00:00Z"
		move(someday, """{"list":"SOMEDAY"}""")["highPrio"].asBoolean() shouldBe false

		val tickler = create("""{"title":"Check the offer","highPrio":true}""")["id"].asString()
		val moved = move(tickler, """{"list":"INBOX","ticklerDate":"2026-03-10"}""")
		moved["highPrio"].asBoolean() shouldBe false
		moved.since() shouldBe null
	}

	@Test
	fun `completing keeps the flag, the next occurrence starts without it`() {
		val id =
			create(
				"""{"title":"Water the plants","list":"NEXT","highPrio":true,"recurrenceRule":"FREQ=DAILY","recurrenceMode":"AFTER_COMPLETION"}""",
			)["id"].asString()
		val done =
			mockMvc
				.post("$BASE/$id/complete") {
					with(csrf())
					header("If-Match", "\"${task(id)["version"].asLong()}\"")
				}.andExpect { status { isOk() } }
				.json()
		done.since() shouldBe "2026-03-01T08:00:00Z"
		val next = jdbc.queryForObject("select next_occurrence_id::text from task where id = ?::uuid", String::class.java, id)!!
		task(next)["highPrio"].asBoolean() shouldBe false
	}

	@Test
	fun `a standalone !! in a capture sets high prio and is shown in the preview, dates still work`() {
		val preview =
			mockMvc
				.post("/api/v1/capture/preview") {
					with(csrf())
					contentType = MediaType.APPLICATION_JSON
					content = """{"text":"Call the bank !! !tomorrow"}"""
				}.andExpect { status { isOk() } }
				.json()
		preview["highPrio"].asBoolean() shouldBe true
		preview["title"].asString() shouldBe "Call the bank"
		preview["dueDate"].asString() shouldBe "2026-03-02"

		val captured =
			mockMvc
				.post("/api/v1/capture") {
					with(csrf())
					contentType = MediaType.APPLICATION_JSON
					content = """{"text":"Pay the invoice !! !2026-03-05"}"""
				}.andExpect { status { isCreated() } }
				.json()
		captured["highPrio"].asBoolean() shouldBe true
		captured["dueDate"].asString() shouldBe "2026-03-05"
		captured["title"].asString() shouldBe "Pay the invoice"
	}

	private companion object {
		const val BASE = "/api/v1/tasks"
	}
}
