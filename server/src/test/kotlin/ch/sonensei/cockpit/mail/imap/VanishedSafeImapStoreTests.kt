package ch.sonensei.cockpit.mail.imap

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
