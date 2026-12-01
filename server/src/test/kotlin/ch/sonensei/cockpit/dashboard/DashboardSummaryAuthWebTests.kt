package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.core.auth.domain.Base32
import ch.sonensei.cockpit.core.auth.domain.LoginThrottle
import ch.sonensei.cockpit.core.auth.domain.SetupService
import ch.sonensei.cockpit.core.auth.domain.Totp
import ch.sonensei.cockpit.core.persistence.MutableClock
import ch.sonensei.cockpit.core.persistence.MutableClockTestConfiguration
import ch.sonensei.cockpit.support.PostgresTestBase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.json.JsonMapper

/**
 * The dashboard summary is for external clients such as a launcher: it answers a device bearer token (as described in
 * `docs/LAUNCHER.md`) and rejects requests without valid credentials with 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockTestConfiguration::class)
class DashboardSummaryAuthWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val jsonMapper: JsonMapper,
	@Autowired private val clock: MutableClock,
	@Autowired private val setup: SetupService,
	@Autowired private val throttle: LoginThrottle,
) : PostgresTestBase() {
	private val totp = Totp()
	private lateinit var secret: ByteArray

	@BeforeEach
	fun activeAccount() {
		clock.set(MutableClockTestConfiguration.START)
		throttle.recordSuccess()
		jdbc.update("delete from app_user")
		val enrollment = setup.start(USERNAME, PASSWORD)
		secret = Base32.decode(enrollment.totpSecret)
		setup.confirmTotp(totp.generate(secret, clock.instant()))
	}

	private fun accessToken(): String {
		val body =
			mockMvc
				.post("/api/v1/auth/token") {
					contentType = MediaType.APPLICATION_JSON
					content =
						jsonMapper.writeValueAsString(
							mapOf(
								"username" to USERNAME,
								"password" to PASSWORD,
								"totp" to totp.generate(secret, clock.instant()),
								"deviceName" to "Fictional launcher",
							),
						)
				}.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
		return jsonMapper.readTree(body).get("accessToken").asString()
	}

	@Test
	fun `a device bearer token reads the summary`() {
		val token = accessToken()
		mockMvc
			.get(SUMMARY) { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }
			.andExpect {
				status { isOk() }
				jsonPath("$.today") { exists() }
				jsonPath("$.inbox") { exists() }
			}
	}

	@Test
	fun `no credentials or an invalid bearer token is a 401`() {
		mockMvc.get(SUMMARY).andExpect { status { isUnauthorized() } }
		val invalid = mockMvc.get(SUMMARY) { header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token") }
		invalid.andExpect { status { isUnauthorized() } }
	}

	private companion object {
		const val SUMMARY = "/api/v1/dashboard/summary"
		const val USERNAME = "jane.doe"
		const val PASSWORD = "correct-horse-battery-staple"
	}
}
