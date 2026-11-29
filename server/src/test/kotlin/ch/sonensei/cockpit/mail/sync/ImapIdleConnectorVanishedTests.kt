package ch.sonensei.cockpit.mail.sync

import ch.sonensei.cockpit.core.crypto.EncryptedSecret
import ch.sonensei.cockpit.mail.imap.MailImapProperties
import ch.sonensei.cockpit.mail.imap.MailSessions
import ch.sonensei.cockpit.mail.imap.ScriptedQresyncImapServer
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailSecurity
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContain
import io.mockk.mockk
import jakarta.mail.Folder
import jakarta.mail.Session
import org.eclipse.angus.mail.imap.IMAPFolder
import org.eclipse.angus.mail.imap.IMAPStore
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.Properties

/**
 * The Inbox IDLE path ([ImapIdleConnector]) when the server reports an unsolicited `* VANISHED 1:3` during IDLE: Angus
 * Mail's broken `VANISHED` handling must not end the IDLE with an exception (the watcher would reconnect in a loop).
 */
class ImapIdleConnectorVanishedTests {
	private val server = ScriptedQresyncImapServer("${ScriptedQresyncImapServer.CAPABILITIES} IDLE", vanishedUnsolicited = true)

	@AfterEach
	fun stop() {
		server.close()
	}

	private val imap =
		MailImapProperties(
			connectTimeout = Duration.ofSeconds(5),
			readTimeout = Duration.ofSeconds(5),
			sslTrust = "",
			pool = MailImapProperties.Pool(1, Duration.ofSeconds(30), Duration.ofMinutes(5)),
		)
	private val push = MailPushProperties(true, Duration.ofSeconds(5), Duration.ofMinutes(5), Duration.ofSeconds(5), Duration.ofMinutes(5))
	private val connector = ImapIdleConnector(MailSessions(imap, mockk()), imap, push)
	private val account =
		MailAccount(
			type = MailAccountType.IMAP_SMTP,
			displayName = "Work",
			emailAddress = "ann@work.example",
			imapHost = "127.0.0.1",
			imapPort = server.port,
			imapSecurity = MailSecurity.NONE,
			smtpHost = "127.0.0.1",
			smtpPort = 587,
			smtpSecurity = MailSecurity.NONE,
			username = "ann@work.example",
		).apply { password = EncryptedSecret("fictitious-password") }

	@Test
	fun `a plain Angus store fails the IDLE with an NPE on a multi-UID VANISHED (the bug on this path)`() {
		val store = Session.getInstance(Properties().apply { put("mail.imap.timeout", "5000") }).getStore("imap") as IMAPStore
		store.connect("127.0.0.1", server.port, "ann@work.example", "fictitious-password")
		val folder = store.getFolder("INBOX") as IMAPFolder
		folder.open(Folder.READ_ONLY)

		shouldThrow<NullPointerException> { folder.idle(true) }
	}

	@Test
	fun `the IDLE session survives a multi-UID VANISHED, then await returns and refresh and close work`() {
		val session = connector.open(account, "INBOX")

		session.await()
		session.refresh()
		session.close()

		server.commands shouldContain "DONE"
	}
}
