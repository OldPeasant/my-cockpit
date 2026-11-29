package ch.sonensei.cockpit.mail.api

import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.mail.imap.MailAccountService
import ch.sonensei.cockpit.mail.imap.MailFolderService
import ch.sonensei.cockpit.mail.imap.MailServer
import ch.sonensei.cockpit.mail.imap.NewMailAccount
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailFolderRole
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.mail.sync.MailHeaderSyncService
import ch.sonensei.cockpit.mail.sync.MailSyncRepository
import ch.sonensei.cockpit.support.ExternalTest
import ch.sonensei.cockpit.support.PostgresTestBase
import com.icegreen.greenmail.junit5.GreenMailExtension
import com.icegreen.greenmail.util.ServerSetupTest
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Session
import jakarta.mail.Store
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.ServerSocket
import java.time.Instant
import java.util.Properties
import java.util.UUID

/** Checking folders against GreenMail now (`POST /folders/{id}/sync`, `POST /inboxes/sync`): the cache follows the server. */
@ExternalTest
@SpringBootTest
@AutoConfigureMockMvc
@WithCockpitUser
@DirtiesContext
class MailFolderSyncNowGreenMailTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val json: JsonMapper,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val accounts: MailAccountService,
	@Autowired private val folderService: MailFolderService,
	@Autowired private val folders: MailFolderRepository,
	@Autowired private val messages: MailSyncRepository,
	@Autowired private val sync: MailHeaderSyncService,
) : PostgresTestBase() {
	private lateinit var account: MailAccount

	@BeforeEach
	fun setUp() {
		jdbc.update("delete from mail_account")
		greenMail.setUser(EMAIL, USER, PASSWORD)
		account = account(EMAIL, greenMail.imap.port)
	}

	private fun account(
		email: String,
		imapPort: Int,
	) = accounts.create(
		NewMailAccount(
			type = MailAccountType.IMAP_SMTP,
			displayName = email,
			emailAddress = email,
			imap = MailServer(HOST, imapPort, MailSecurity.NONE),
			smtp = MailServer(HOST, greenMail.smtp.port, MailSecurity.NONE),
			username = USER,
			password = PASSWORD,
			oauthConnectionId = null,
			signatureMd = null,
			notifyNewMail = null,
			syncWindowMonths = null,
		),
	)

	private fun <T> remote(block: (Store) -> T): T =
		Session.getInstance(Properties()).getStore("imap").use { store ->
			store.connect(HOST, greenMail.imap.port, USER, PASSWORD)
			block(store)
		}

	private fun mail(subject: String): MimeMessage =
		MimeMessage(Session.getInstance(Properties())).apply {
			setFrom(InternetAddress("sender@example.test"))
			setRecipients(Message.RecipientType.TO, arrayOf(InternetAddress(EMAIL)))
			this.subject = subject
			setText("Fictitious body of $subject")
			saveChanges()
		}

	private fun append(
		path: String,
		vararg subjects: String,
	) = remote { store -> store.getFolder(path).appendMessages(subjects.map(::mail).toTypedArray()) }

	/** Deletes the message with [subject] from the server folder (expunged, as by another mail client). */
	private fun deleteOnServer(
		path: String,
		subject: String,
	) = remote { store ->
		val folder = store.getFolder(path)
		folder.open(Folder.READ_WRITE)
		folder.messages.filter { it.subject == subject }.forEach { it.setFlag(Flags.Flag.DELETED, true) }
		folder.close(true)
	}

	private fun folder(path: String): MailFolder = checkNotNull(folders.findByAccountIdAndPath(account.id, path))

	private fun cachedSubjects(path: String): List<String> =
		messages
			.findByFolderIdAndUidIsNotNull(folder(path).id)
			.map {
				it.subject.orEmpty()
			}.sorted()

	/** Moves the folder's last sync out of the debounce, as if it was synced a minute ago. */
	private fun syncedAMinuteAgo(folder: MailFolder) {
		jdbc.update("update mail_folder set last_synced_at = last_synced_at - interval '1 minute' where id = ?", folder.id)
	}

	private fun lastSyncedAt(folder: MailFolder): Instant = checkNotNull(folders.findById(folder.id).orElseThrow().lastSyncedAt)

	private fun syncNow(folderId: UUID): JsonNode =
		mockMvc
			.post("/api/v1/mail/folders/$folderId/sync") { with(csrf()) }
			.andExpect { status { isOk() } }
			.andReturn()
			.response.contentAsString
			.let(json::readTree)

	@Test
	fun `a check removes a message deleted on the server, adds a new one and advances lastSyncedAt`() {
		remote { store -> store.getFolder("Archive").create(Folder.HOLDS_MESSAGES) }
		append("Archive", "Kept", "Deleted elsewhere")
		folderService.sync(account.id)
		val archive = folder("Archive")
		sync.syncFolder(archive.id)
		cachedSubjects("Archive") shouldContainExactly listOf("Deleted elsewhere", "Kept")
		syncedAMinuteAgo(archive)
		val before = lastSyncedAt(archive)

		deleteOnServer("Archive", "Deleted elsewhere")
		append("Archive", "Arrived")
		val response = syncNow(archive.id)

		cachedSubjects("Archive") shouldContainExactly listOf("Arrived", "Kept")
		response["id"].asString() shouldBe archive.id.toString()
		val after = Instant.parse(response["lastSyncedAt"].asString())
		after shouldBeGreaterThan before
		lastSyncedAt(archive) shouldBe after
	}

	@Test
	fun `a check right after a sync answers it without contacting the server again`() {
		append("INBOX", "First")
		folderService.sync(account.id)
		val inbox = folder("INBOX")
		sync.syncFolder(inbox.id)
		val synced = lastSyncedAt(inbox)

		append("INBOX", "Second")
		val response = syncNow(inbox.id)

		// Within the debounce (5 s) the finished sync is the answer: the new message is not fetched yet.
		cachedSubjects("INBOX") shouldContainExactly listOf("First")
		Instant.parse(response["lastSyncedAt"].asString()) shouldBe synced
	}

	@Test
	fun `checking all inboxes syncs the reachable account and reports the unreachable one`() {
		append("INBOX", "Old")
		folderService.sync(account.id)
		val inbox = folder("INBOX")
		sync.syncFolder(inbox.id)
		syncedAMinuteAgo(inbox)
		val unreachable = account("unreachable@example.test", closedPort())
		val unreachableInbox = folders.save(MailFolder(unreachable.id, "INBOX", "INBOX").apply { role = MailFolderRole.INBOX })

		append("INBOX", "New")
		val response =
			mockMvc
				.post("/api/v1/mail/inboxes/sync") { with(csrf()) }
				.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
				.let(json::readTree)

		cachedSubjects("INBOX") shouldContainExactly listOf("New", "Old")
		response["items"].toList().map { it["id"].asString() }.toSet() shouldBe setOf(inbox.id.toString(), unreachableInbox.id.toString())
		response["pending"].size() shouldBe 0
		response["failures"].size() shouldBe 1
		val failure = response["failures"][0]
		failure["accountId"].asString() shouldBe unreachable.id.toString()
		failure["folderId"].asString() shouldBe unreachableInbox.id.toString()
		failure["errorCode"].asString() shouldBe "CONNECTION_FAILED"
	}

	@Test
	fun `an unknown folder is 404, a non-selectable one 400, a request without CSRF token 403`() {
		mockMvc.post("/api/v1/mail/folders/${UUID.randomUUID()}/sync") { with(csrf()) }.andExpect {
			status { isNotFound() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}

		val group = folders.save(MailFolder(account.id, "Group", "Group").apply { selectable = false })
		mockMvc.post("/api/v1/mail/folders/${group.id}/sync") { with(csrf()) }.andExpect {
			status { isBadRequest() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}

		mockMvc.post("/api/v1/mail/folders/${group.id}/sync").andExpect { status { isForbidden() } }
	}

	@Test
	fun `a folder deleted on the server is 404`() {
		remote { store -> store.getFolder("Archive").create(Folder.HOLDS_MESSAGES) }
		folderService.sync(account.id)
		val archive = folder("Archive")
		remote { store -> store.getFolder("Archive").delete(true) }

		mockMvc.post("/api/v1/mail/folders/${archive.id}/sync") { with(csrf()) }.andExpect {
			status { isNotFound() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}
	}

	@Test
	fun `an unreachable server is 502 with the connection error code`() {
		append("INBOX", "First")
		folderService.sync(account.id)
		val inbox = folder("INBOX")
		sync.syncFolder(inbox.id)
		syncedAMinuteAgo(inbox)
		greenMail.stop()
		try {
			mockMvc.post("/api/v1/mail/folders/${inbox.id}/sync") { with(csrf()) }.andExpect {
				status { isBadGateway() }
				content { contentTypeCompatibleWith("application/problem+json") }
				jsonPath("$.errorCode") { value("CONNECTION_FAILED") }
			}
		} finally {
			greenMail.start()
		}
	}

	/** A local port nothing listens on. */
	private fun closedPort(): Int = ServerSocket(0).use { it.localPort }

	companion object {
		private const val HOST = "localhost"
		private const val EMAIL = "jane.doe@example.test"
		private const val USER = "jane"
		private const val PASSWORD = "fictitious-password"

		@JvmField
		@RegisterExtension
		val greenMail: GreenMailExtension =
			GreenMailExtension(arrayOf(ServerSetupTest.SMTP, ServerSetupTest.IMAP).map { it.dynamicPort() }.toTypedArray())
	}
}
