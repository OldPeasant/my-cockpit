package ch.sonensei.cockpit.mail.imap

import ch.sonensei.cockpit.core.auth.WithCockpitUser
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailMessage
import ch.sonensei.cockpit.mail.model.MailMessageRepository
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.support.PostgresTestBase
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import jakarta.persistence.EntityManagerFactory
import org.hibernate.SessionFactory
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

/** `unreadCount` of the folder list: cached messages with `seen = false`, per folder and account. */
@SpringBootTest
@AutoConfigureMockMvc
@WithCockpitUser
class MailFolderUnreadCountWebTests(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val json: JsonMapper,
	@Autowired private val accounts: MailAccountRepository,
	@Autowired private val folders: MailFolderRepository,
	@Autowired private val messages: MailMessageRepository,
	@Autowired private val counts: MailFolderUnreadCounts,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val entityManagerFactory: EntityManagerFactory,
) : PostgresTestBase() {
	private lateinit var ann: MailAccount
	private lateinit var bob: MailAccount

	@BeforeEach
	fun setUp() {
		jdbc.execute("delete from mail_account")
		ann = accounts.save(account("ann"))
		bob = accounts.save(account("bob"))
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
		selectable: Boolean = true,
	) = folders.save(MailFolder(account.id, path, path).apply { this.selectable = selectable })

	private fun messages(
		folder: MailFolder,
		unread: Int,
		read: Int,
	) {
		var uid = 1L
		repeat(unread) { messages.save(MailMessage(folder.accountId, folder.id, uid++)) }
		repeat(read) { messages.save(MailMessage(folder.accountId, folder.id, uid++).apply { seen = true }) }
	}

	private fun unreadCounts(account: MailAccount): Map<String, Int> {
		val body =
			mockMvc
				.get("${MailAccountController.BASE}/${account.id}/folders")
				.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
		return json.readTree(body)["items"].associate { it["path"].asString() to it["unreadCount"].asInt() }
	}

	@Test
	fun `each folder reports its unread messages, empty and non-selectable folders report 0`() {
		val inbox = folder(ann, "INBOX")
		val archive = folder(ann, "Archive")
		folder(ann, "Empty")
		folder(ann, "Group", selectable = false)
		messages(inbox, unread = 3, read = 2)
		messages(archive, unread = 0, read = 4)

		unreadCounts(ann) shouldBe mapOf("Archive" to 0, "Empty" to 0, "Group" to 0, "INBOX" to 3)
	}

	@Test
	fun `counts are per account`() {
		val annInbox = folder(ann, "INBOX")
		val bobInbox = folder(bob, "INBOX")
		messages(annInbox, unread = 2, read = 1)
		messages(bobInbox, unread = 5, read = 0)

		unreadCounts(ann) shouldBe mapOf("INBOX" to 2)
		unreadCounts(bob) shouldBe mapOf("INBOX" to 5)
	}

	@Test
	fun `messages without a location are not counted`() {
		val inbox = folder(ann, "INBOX")
		messages(inbox, unread = 1, read = 0)
		messages.save(MailMessage(ann.id, null, null))

		unreadCounts(ann) shouldBe mapOf("INBOX" to 1)
		counts.byFolder(ann.id) shouldBe mapOf(inbox.id to 1)
	}

	@Test
	fun `the count follows a changed seen flag`() {
		val inbox = folder(ann, "INBOX")
		messages(inbox, unread = 2, read = 0)
		val first = messages.findAll().first { it.folderId == inbox.id }

		messages.save(first.apply { seen = true })
		unreadCounts(ann) shouldBe mapOf("INBOX" to 1)
		counts.of(folders.findById(inbox.id).get()) shouldBe 1

		messages.save(messages.findById(first.id).get().apply { seen = false })
		unreadCounts(ann) shouldBe mapOf("INBOX" to 2)
	}

	/** The JDBC statements one GET of the folder list prepares, counted with Hibernate statistics. */
	private fun statementsOfFolderList(account: MailAccount): Long {
		val statistics = entityManagerFactory.unwrap(SessionFactory::class.java).statistics
		val enabled = statistics.isStatisticsEnabled
		statistics.isStatisticsEnabled = true
		try {
			statistics.clear()
			unreadCounts(account)
			return statistics.prepareStatementCount
		} finally {
			statistics.isStatisticsEnabled = enabled
		}
	}

	@Test
	fun `the folder list needs the same number of queries for one folder as for many`() {
		messages(folder(ann, "INBOX"), unread = 2, read = 1)
		val one = statementsOfFolderList(ann)

		(1..6).forEach { messages(folder(bob, "Folder $it"), unread = it, read = 1) }
		folder(bob, "Group", selectable = false)
		val many = statementsOfFolderList(bob)

		one shouldBeGreaterThan 0L
		many shouldBe one
		unreadCounts(bob).values.sum() shouldBe (1..6).sum()
	}

	private fun patchRole(folder: MailFolder): Int {
		val version = folders.findById(folder.id).get().version
		val body =
			mockMvc
				.patch("${MailAccountController.BASE}/${folder.accountId}/folders/${folder.id}") {
					with(csrf())
					contentType = MediaType.APPLICATION_JSON
					content = """{"role": "ARCHIVE"}"""
					header(HttpHeaders.IF_MATCH, "\"$version\"")
				}.andExpect { status { isOk() } }
				.andReturn()
				.response.contentAsString
		return json.readTree(body)["unreadCount"].asInt()
	}

	@Test
	fun `a patched folder reports its own unread count, a non-selectable one 0`() {
		val archive = folder(ann, "Archive")
		val group = folder(ann, "Group", selectable = false)
		messages(archive, unread = 2, read = 3)
		messages(folder(ann, "INBOX"), unread = 4, read = 0)

		patchRole(archive) shouldBe 2
		patchRole(group) shouldBe 0
		counts.of(ann.id, listOf(archive, group)) shouldBe mapOf(archive.id to 2, group.id to 0)
	}

	@Test
	fun `an account without folders has an empty list`() {
		unreadCounts(ann) shouldBe emptyMap()
		counts.of(UUID.randomUUID(), emptyList()) shouldBe emptyMap()
	}
}
