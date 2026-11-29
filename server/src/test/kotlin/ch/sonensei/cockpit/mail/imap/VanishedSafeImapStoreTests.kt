package ch.sonensei.cockpit.mail.imap

import ch.sonensei.cockpit.core.crypto.EncryptedSecret
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailSecurity
import io.mockk.mockk
import jakarta.mail.Folder
import jakarta.mail.Session
import jakarta.mail.UIDFolder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.eclipse.angus.mail.imap.IMAPFolder
import org.eclipse.angus.mail.imap.IMAPStore
import org.eclipse.angus.mail.imap.ResyncData
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.Properties

/** [VanishedSafeImapStore] against [ScriptedQresyncImapServer], which answers a move of three messages with `VANISHED 1:3`. */
class VanishedSafeImapStoreTests {
	private val server = ScriptedQresyncImapServer()

	@AfterEach
	fun stop() {
		server.close()
	}

	@Test
	fun `plain Angus store fails with an NPE on a multi-UID VANISHED (the upstream bug)`() {
		val store = Session.getInstance(props()).getStore("imap") as IMAPStore
		store.connect("127.0.0.1", server.port, "user", "pw")
		val folder = openWithQresync(store)

		assertThatThrownBy { folder.moveUIDMessages(folder.getMessagesByUID(1, 3), store.getFolder("Trash")) }
			.isInstanceOf(NullPointerException::class.java)
			.hasMessageContaining("getMessageNumber")
	}

	@Test
	fun `safe store moves three messages, keeps COPYUID and expunges all three`() {
		val store = VanishedSafeImapStore.of(Session.getInstance(props()), "imap")
		store.connect("127.0.0.1", server.port, "user", "pw")
		val folder = openWithQresync(store)
		val messages = folder.getMessagesByUID(1, 3)

		val copied = folder.moveUIDMessages(messages, store.getFolder("Trash"))

		assertThat(copied.map { it.uid }).containsExactly(11L, 12L, 13L)
		assertThat(messages).allMatch { it.isExpunged }
		assertThat(server.commands).anyMatch { it.contains("MOVE 1:3 Trash") }
		store.close()
	}

	@Test
	fun `split leaves single UIDs, EARLIER and other responses alone`() {
		val split =
			VanishedSafeImapFolder.splitVanished(
				org.eclipse.angus.mail.imap.protocol
					.IMAPResponse("* VANISHED 4,7:8"),
			)
		assertThat(split!!.map { it.toString() }).containsExactly("* VANISHED 8", "* VANISHED 7", "* VANISHED 4")
		assertThat(
			VanishedSafeImapFolder.splitVanished(
				org.eclipse.angus.mail.imap.protocol
					.IMAPResponse("* VANISHED 4"),
			),
		).isNull()
		assertThat(
			VanishedSafeImapFolder.splitVanished(
				org.eclipse.angus.mail.imap.protocol
					.IMAPResponse("* VANISHED (EARLIER) 1:3"),
			),
		).isNull()
		assertThat(
			VanishedSafeImapFolder.splitVanished(
				org.eclipse.angus.mail.imap.protocol
					.IMAPResponse("* 3 EXPUNGE"),
			),
		).isNull()
	}

	@Test
	fun `split matches case-insensitively, keeps every UID of mixed lists and ranges, and leaves tagged or malformed lines alone`() {
		fun split(line: String) =
			VanishedSafeImapFolder.splitVanished(
				org.eclipse.angus.mail.imap.protocol
					.IMAPResponse(line),
			)

		assertThat(split("* vanished 2:3")!!.map { it.toString() }).containsExactly("* VANISHED 3", "* VANISHED 2")
		assertThat(split("* VANISHED 1,3:5,9")!!.map { it.toString() })
			.containsExactly("* VANISHED 9", "* VANISHED 5", "* VANISHED 4", "* VANISHED 3", "* VANISHED 1")
		assertThat(split("* VANISHED 7:7")).isNull()
		assertThat(split("* VANISHED (EARLIER) 4,7:8")).isNull()
		assertThat(split("* VANISHED abc")).isNull()
		assertThat(split("* VANISHED ,")).isNull()
		assertThat(split("A7 OK [COPYUID 7 1:3 11:13] done")).isNull()
		assertThat(split("* OK [HIGHESTMODSEQ 5] ok")).isNull()
	}

	@Test
	fun `an unsolicited multi-UID VANISHED on NOOP while the folder is open with QRESYNC crashes a plain store`() {
		ScriptedQresyncImapServer(vanishedUnsolicited = true).use { noisy ->
			val store = Session.getInstance(props()).getStore("imap") as IMAPStore
			store.connect("127.0.0.1", noisy.port, "user", "pw")
			val folder = openWithQresync(store)

			assertThatThrownBy { noop(folder) }.isInstanceOf(NullPointerException::class.java)
		}
	}

	@Test
	fun `an unsolicited multi-UID VANISHED on NOOP while the folder is open with QRESYNC expunges all three on the safe store`() {
		ScriptedQresyncImapServer(vanishedUnsolicited = true).use { noisy ->
			val store = VanishedSafeImapStore.of(Session.getInstance(props()), "imap")
			store.connect("127.0.0.1", noisy.port, "user", "pw")
			val folder = openWithQresync(store)
			val messages = folder.getMessagesByUID(1, 3)

			noop(folder)

			assertThat(messages).allMatch { it.isExpunged }
			assertThat(folder.isOpen).isTrue()
			store.close()
		}
	}

	@Test
	fun `MailSessions connects a safe store whose named and listed folders split VANISHED`() {
		val sessions =
			MailSessions(
				MailImapProperties(
					connectTimeout = Duration.ofSeconds(5),
					readTimeout = Duration.ofSeconds(5),
					sslTrust = "",
					pool = MailImapProperties.Pool(1, Duration.ofSeconds(30), Duration.ofMinutes(5)),
				),
				mockk(),
			)
		val account =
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

		val store = sessions.connectImap(account)

		assertThat(store).isInstanceOf(VanishedSafeImapStore::class.java)
		assertThat(store.getFolder("INBOX")).isInstanceOf(VanishedSafeImapFolder::class.java)
		val listed = store.defaultFolder.list("*")
		assertThat(listed.map { it.fullName }).containsExactly("INBOX", "Trash")
		assertThat(listed).allMatch { it is VanishedSafeImapFolder }
		store.close()
	}

	private fun noop(folder: IMAPFolder) {
		folder.doCommand { protocol ->
			protocol.simpleCommand("NOOP", null)
			null
		}
	}

	private fun openWithQresync(store: IMAPStore): IMAPFolder {
		val folder = store.getFolder("INBOX") as IMAPFolder
		folder.open(Folder.READ_WRITE, ResyncData(1, 1))
		folder.fetch(folder.messages, jakarta.mail.FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID) })
		return folder
	}

	private fun props() =
		Properties().apply {
			put("mail.imap.timeout", "5000")
			put("mail.imap.connectiontimeout", "5000")
		}
}
