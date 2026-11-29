package ch.sonensei.cockpit.mail.api

import ch.sonensei.cockpit.core.events.domain.ChangeEventPublisher
import ch.sonensei.cockpit.core.items.domain.LinkService
import ch.sonensei.cockpit.mail.imap.ImapConnectionPool
import ch.sonensei.cockpit.mail.imap.ScriptedQresyncImapServer
import ch.sonensei.cockpit.mail.imap.VanishedSafeImapStore
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailFolderRole
import ch.sonensei.cockpit.mail.model.MailMessage
import ch.sonensei.cockpit.mail.model.MailMessageLocator
import ch.sonensei.cockpit.mail.model.MailMessageRepository
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.mail.search.MailSearchIndex
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import jakarta.mail.Folder
import jakarta.mail.Session
import org.eclipse.angus.mail.imap.IMAPFolder
import org.eclipse.angus.mail.imap.IMAPStore
import org.eclipse.angus.mail.imap.ResyncData
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.Optional
import java.util.Properties
import java.util.UUID

/**
 * Regression for the Angus `VANISHED` NPE: [MailActionService] on a pooled connection where the header sync already
 * enabled QRESYNC, against [ScriptedQresyncImapServer], which answers a move or `UID EXPUNGE` of three messages with
 * `* VANISHED 1:3` (and a move with `COPYUID 7 1:3 11:13`).
 */
class MailActionQresyncTests {
	private val server = ScriptedQresyncImapServer()
	private val locator = mockk<MailMessageLocator>()
	private val messages = mockk<MailMessageRepository>(relaxUnitFun = true)
	private val accounts = mockk<MailAccountRepository>()
	private val folders = mockk<MailFolderRepository>()
	private val pool = mockk<ImapConnectionPool>()
	private val links = mockk<LinkService>()
	private val service =
		MailActionService(
			locator,
			messages,
			accounts,
			folders,
			pool,
			links,
			TransactionTemplate(mockk<PlatformTransactionManager>(relaxed = true)),
			mockk<ChangeEventPublisher>(relaxed = true),
			mockk<MailSearchIndex>(relaxed = true),
			mockk<MailFolderResync>(relaxUnitFun = true),
		)
	private val account =
		MailAccount(
			MailAccountType.IMAP_SMTP,
			"Work",
			"ann@work.example",
			"127.0.0.1",
			server.port,
			MailSecurity.NONE,
			"127.0.0.1",
			587,
			MailSecurity.NONE,
			"ann@work.example",
		)
	private val inbox = folder("INBOX", MailFolderRole.INBOX, 1)
	private val trash = folder("Trash", MailFolderRole.TRASH, 7)
	private val archive = folder("Archive", MailFolderRole.ARCHIVE, 7)
	private val spam = folder("Junk", MailFolderRole.SPAM, 7)
	private val projects = folder("Projects", null, 7)
	private val all = listOf(inbox, trash, archive, spam, projects)
	private val cache = mutableMapOf<UUID, MailMessage>()
	private lateinit var store: IMAPStore

	init {
		every { accounts.findById(account.id) } returns Optional.of(account)
		all.forEach { every { folders.findById(it.id) } returns Optional.of(it) }
		every { folders.findByAccountIdAndRole(account.id, any()) } answers
			{ all.firstOrNull { it.role == secondArg() } }
		every { pool.withStore<Any?>(account, any()) } answers { secondArg<(IMAPStore) -> Any?>()(store) }
		every { links.linksOf(any()) } returns emptyList()
		every { messages.findAllById(any()) } answers { firstArg<Iterable<UUID>>().mapNotNull { cache[it] } }
		every { messages.findByFolderIdAndUid(any(), any()) } returns null
		every { messages.delete(any()) } answers { cache.remove(firstArg<MailMessage>().id) }
		every { locator.current(any()) } answers { cache[firstArg()] }
	}

	/** The server the store talks to: [server], or one with other capabilities ([connectTo]). */
	private var active = server

	@AfterEach
	fun stop() {
		runCatching { store.close() }
		server.close()
		active.close()
	}

	private fun folder(
		path: String,
		role: MailFolderRole?,
		uidValidity: Long,
	) = MailFolder(account.id, path, path).apply {
		this.role = role
		this.uidValidity = uidValidity
	}

	/** Connects [store] and opens and closes INBOX with QRESYNC, as the header sync does on a pooled connection. */
	private fun connectAfterQresyncSync(store: IMAPStore) {
		this.store = store
		store.connect("127.0.0.1", active.port, "ann@work.example", "pw")
		(store.getFolder("INBOX") as IMAPFolder).apply {
			open(Folder.READ_WRITE, ResyncData(1, 1))
			close(false)
		}
	}

	private fun props() =
		Properties().apply {
			put("mail.imap.timeout", "5000")
			put("mail.imap.connectiontimeout", "5000")
		}

	/** A safe store on a scripted server with [capabilities] instead of the default ones, after a QRESYNC sync. */
	private fun connectTo(capabilities: String) {
		active = ScriptedQresyncImapServer(capabilities)
		connectAfterQresyncSync(VanishedSafeImapStore.of(Session.getInstance(props()), "imap"))
	}

	private fun commandsUpper() = active.commands.map { it.uppercase() }

	private fun cachedIn(folder: MailFolder) = (1L..3L).map { uid -> MailMessage(account.id, folder.id, uid).also { cache[it.id] = it } }

	@Test
	fun `a plain Angus store fails a delete of three messages with the VANISHED NPE (the bug)`() {
		connectAfterQresyncSync(Session.getInstance(props()).getStore("imap") as IMAPStore)
		val rows = cachedIn(inbox)

		shouldThrow<NullPointerException> { service.apply(rows.map { it.id }, MailAction.DELETE, null) }
	}

	@Test
	fun `delete of three messages to Trash returns ok for every id and the rows follow COPYUID`() {
		connectAfterQresyncSync(VanishedSafeImapStore.of(Session.getInstance(props()), "imap"))
		val rows = cachedIn(inbox)

		val outcomes = service.apply(rows.map { it.id }, MailAction.DELETE, null)

		outcomes.map { it.ok } shouldBe listOf(true, true, true)
		rows.map { it.folderId to it.uid } shouldContainExactlyInAnyOrder listOf(trash.id to 11L, trash.id to 12L, trash.id to 13L)
		server.commands.any { it.uppercase().contains("MOVE 1:3 TRASH") } shouldBe true
	}

	@Test
	fun `permanent delete of three messages in Trash returns ok for every id and removes the rows`() {
		connectAfterQresyncSync(VanishedSafeImapStore.of(Session.getInstance(props()), "imap"))
		trash.uidValidity = 1
		val rows = cachedIn(trash)

		val outcomes = service.apply(rows.map { it.id }, MailAction.DELETE, null)

		outcomes.map { it.ok } shouldBe listOf(true, true, true)
		cache.keys.intersect(rows.map { it.id }.toSet()) shouldBe emptySet()
		server.commands.any { it.uppercase().startsWith("UID EXPUNGE") } shouldBe true
	}

	@Test
	fun `archive, spam and move of three messages each return ok for every id and the rows follow COPYUID`() {
		for ((action, target, destination) in listOf(
			Triple(MailAction.ARCHIVE, null, archive),
			Triple(MailAction.SPAM, null, spam),
			Triple(MailAction.MOVE, projects.id, projects),
		)) {
			active = ScriptedQresyncImapServer()
			cache.clear()
			connectAfterQresyncSync(VanishedSafeImapStore.of(Session.getInstance(props()), "imap"))
			val rows = cachedIn(inbox)

			val outcomes = service.apply(rows.map { it.id }, action, target)

			outcomes.map { it.ok } shouldBe listOf(true, true, true)
			rows.map { it.folderId to it.uid } shouldContainExactlyInAnyOrder (11L..13L).map { destination.id to it }
			commandsUpper().any { it.contains("MOVE 1:3 ${destination.path.uppercase()}") } shouldBe true
			store.close()
			active.close()
		}
	}

	@Test
	fun `without MOVE, a delete of three messages copies, expunges by UID and the rows follow COPYUID`() {
		connectTo("IMAP4rev1 QRESYNC CONDSTORE ENABLE UIDPLUS")
		val rows = cachedIn(inbox)

		val outcomes = service.apply(rows.map { it.id }, MailAction.DELETE, null)

		outcomes.map { it.ok } shouldBe listOf(true, true, true)
		rows.map { it.folderId to it.uid } shouldContainExactlyInAnyOrder (11L..13L).map { trash.id to it }
		val sent = commandsUpper()
		sent.any { it.contains("MOVE") } shouldBe false
		sent.any { it.contains("COPY 1:3 TRASH") } shouldBe true
		sent.any { it.startsWith("UID EXPUNGE") } shouldBe true
	}

	@Test
	fun `without UIDPLUS, a permanent delete of three messages in Trash expunges the folder and removes the rows`() {
		connectTo("IMAP4rev1 QRESYNC CONDSTORE ENABLE MOVE")
		trash.uidValidity = 1
		val rows = cachedIn(trash)

		val outcomes = service.apply(rows.map { it.id }, MailAction.DELETE, null)

		outcomes.map { it.ok } shouldBe listOf(true, true, true)
		cache.keys.intersect(rows.map { it.id }.toSet()) shouldBe emptySet()
		val sent = commandsUpper()
		sent.any { it.startsWith("UID EXPUNGE") } shouldBe false
		sent.any { it == "EXPUNGE" } shouldBe true
	}
}
