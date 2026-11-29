package ch.sonensei.cockpit.mail.imap

import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.core.events.domain.ChangeEvent
import ch.sonensei.cockpit.core.events.domain.ChangeOp
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailMessage
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.mail.sync.MailHeaderSyncService
import ch.sonensei.cockpit.mail.sync.MailSyncRepository
import ch.sonensei.cockpit.support.ExternalTest
import ch.sonensei.cockpit.support.PostgresTestBase
import com.icegreen.greenmail.junit5.GreenMailExtension
import com.icegreen.greenmail.util.ServerSetupTest
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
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
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.event.ApplicationEvents
import org.springframework.test.context.event.RecordApplicationEvents
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.json.JsonMapper
import java.util.Properties
import java.util.UUID

/**
 * `unreadCount` of the folder list follows real triage actions and syncs against GreenMail, and every affected folder
 * gets a `MAIL_FOLDER` change event so clients reload the list.
 */
@ExternalTest
@SpringBootTest
@AutoConfigureMockMvc
@WithCockpitUser
@RecordApplicationEvents
@DirtiesContext
class MailFolderUnreadCountGreenMailTests(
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
		account =
			accounts.create(
				NewMailAccount(
					type = MailAccountType.IMAP_SMTP,
					displayName = EMAIL,
					emailAddress = EMAIL,
					imap = MailServer(HOST, greenMail.imap.port, MailSecurity.NONE),
					smtp = MailServer(HOST, greenMail.smtp.port, MailSecurity.NONE),
					username = USER,
					password = PASSWORD,
					oauthConnectionId = null,
					signatureMd = null,
					notifyNewMail = null,
					syncWindowMonths = null,
				),
			)
	}

	private fun <T> remote(block: (Store) -> T): T =
		Session.getInstance(Properties()).getStore("imap").use { store ->
			store.connect(HOST, greenMail.imap.port, USER, PASSWORD)
			block(store)
		}

	private fun mail(n: Int): MimeMessage =
		MimeMessage(Session.getInstance(Properties())).apply {
			setFrom(InternetAddress("sender@example.test"))
			setRecipients(Message.RecipientType.TO, arrayOf(InternetAddress(EMAIL)))
			subject = "Fictitious message $n"
			setText("Body $n")
			saveChanges()
			setHeader("Message-ID", "<unread-$n@example.test>")
		}

	/** Creates Archive, Trash and Junk, appends [count] unread messages to INBOX, syncs; returns the INBOX rows by subject. */
	private fun inboxWith(count: Int): List<MailMessage> {
		remote { store ->
			listOf("Archive", "Trash", "Junk").forEach { store.getFolder(it).create(Folder.HOLDS_MESSAGES) }
			store.getFolder("INBOX").appendMessages((1..count).map(::mail).toTypedArray())
		}
		folderService.sync(account.id)
		folders.findByAccountIdOrderByPathAsc(account.id).forEach { sync.syncFolder(it.id) }
		return messages.findByFolderIdAndUidIsNotNull(folder("INBOX").id).sortedBy { it.subject }
	}

	private fun folder(path: String): MailFolder = checkNotNull(folders.findByAccountIdAndPath(account.id, path))

	private fun act(
		action: String,
		vararg ids: UUID,
	) {
		val results =
			mockMvc
				.post("/api/v1/mail/messages/actions") {
					with(csrf())
					contentType = MediaType.APPLICATION_JSON
					content = json.writeValueAsString(mapOf("ids" to ids.toList(), "action" to action))
				}.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
				.let(json::readTree)["results"]
		results.toList().map { it["ok"].asBoolean() } shouldBe ids.map { true }
	}

	/** Path to unreadCount, as the next GET of the folder list returns it. */
	private fun unreadCounts(): Map<String, Int> =
		mockMvc
			.get("${MailAccountController.BASE}/${account.id}/folders")
			.andExpect { status { isOk() } }
			.andReturn()
			.response.contentAsString
			.let(json::readTree)["items"]
			.associate { it["path"].asString() to it["unreadCount"].asInt() }

	private fun ApplicationEvents.folderEvents(): List<Pair<UUID, ChangeOp>> =
		stream(ChangeEvent::class.java).toList().filter { it.type == MailFolderService.FOLDER_EVENT }.map { it.id to it.op }

	@Test
	fun `READ and UNREAD change the unread count and publish a MAIL_FOLDER event for the folder`(events: ApplicationEvents) {
		val (first, second, third) = inboxWith(3)
		val inbox = folder("INBOX")
		unreadCounts() shouldBe mapOf("Archive" to 0, "INBOX" to 3, "Junk" to 0, "Trash" to 0)

		events.clear()
		act("READ", first.id, second.id)
		unreadCounts().getValue("INBOX") shouldBe 1
		events.folderEvents() shouldContain (inbox.id to ChangeOp.UPDATED)

		events.clear()
		act("UNREAD", first.id)
		unreadCounts().getValue("INBOX") shouldBe 2
		events.folderEvents() shouldContain (inbox.id to ChangeOp.UPDATED)

		events.clear()
		act("READ", first.id, second.id, third.id)
		unreadCounts().getValue("INBOX") shouldBe 0
		events.folderEvents() shouldContain (inbox.id to ChangeOp.UPDATED)
	}

	@Test
	fun `ARCHIVE moves the unread count to the target folder and publishes events for both folders`(events: ApplicationEvents) {
		val (first, second) = inboxWith(2)
		val inbox = folder("INBOX")
		val archive = folder("Archive")
		val junk = folder("Junk")

		events.clear()
		act("ARCHIVE", first.id)
		unreadCounts() shouldBe mapOf("Archive" to 1, "INBOX" to 1, "Junk" to 0, "Trash" to 0)
		events.folderEvents() shouldContainAll listOf(inbox.id to ChangeOp.UPDATED, archive.id to ChangeOp.UPDATED)
		events.folderEvents().map { it.first } shouldNotContain junk.id

		events.clear()
		act("SPAM", second.id)
		unreadCounts() shouldBe mapOf("Archive" to 1, "INBOX" to 0, "Junk" to 1, "Trash" to 0)
		events.folderEvents() shouldContainAll listOf(inbox.id to ChangeOp.UPDATED, junk.id to ChangeOp.UPDATED)
	}

	@Test
	fun `DELETE moves the unread count to Trash, and deleting from Trash drops it`(events: ApplicationEvents) {
		val (first) = inboxWith(1)
		val inbox = folder("INBOX")
		val trash = folder("Trash")

		events.clear()
		act("DELETE", first.id)
		unreadCounts() shouldBe mapOf("Archive" to 0, "INBOX" to 0, "Junk" to 0, "Trash" to 1)
		events.folderEvents() shouldContainAll listOf(inbox.id to ChangeOp.UPDATED, trash.id to ChangeOp.UPDATED)

		events.clear()
		act("DELETE", first.id)
		unreadCounts().getValue("Trash") shouldBe 0
		events.folderEvents() shouldContain (trash.id to ChangeOp.UPDATED)
	}

	@Test
	fun `a sync that brings new messages or a seen flag set by another client changes the count`(events: ApplicationEvents) {
		inboxWith(1)
		val inbox = folder("INBOX")

		remote { it.getFolder("INBOX").appendMessages(arrayOf(mail(2), mail(3))) }
		events.clear()
		sync.syncFolder(inbox.id)
		unreadCounts().getValue("INBOX") shouldBe 3
		events.folderEvents() shouldContain (inbox.id to ChangeOp.UPDATED)

		remote { store ->
			val folder = store.getFolder("INBOX")
			folder.open(Folder.READ_WRITE)
			folder.messages.first { it.subject == "Fictitious message 1" }.setFlag(Flags.Flag.SEEN, true)
			folder.close(false)
		}
		events.clear()
		sync.syncFolder(inbox.id)
		unreadCounts().getValue("INBOX") shouldBe 2
		events.folderEvents() shouldContain (inbox.id to ChangeOp.UPDATED)
	}

	@Test
	fun `the folder list returned by a manual folder sync carries the unread counts`() {
		val (first) = inboxWith(2)
		act("READ", first.id)

		val synced =
			mockMvc
				.post("${MailAccountController.BASE}/${account.id}/folders/sync") { with(csrf()) }
				.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
				.let(json::readTree)["items"]
				.associate { it["path"].asString() to it["unreadCount"].asInt() }

		synced shouldBe mapOf("Archive" to 0, "INBOX" to 1, "Junk" to 0, "Trash" to 0)
	}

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
