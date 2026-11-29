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
import java.net.ServerSocket
import java.util.Properties
import kotlin.concurrent.thread

/**
 * A scripted IMAP server that advertises QRESYNC, MOVE and UIDPLUS (GreenMail lacks QRESYNC) and answers a `UID MOVE`
 * of three messages with `VANISHED 1:3` and `COPYUID`, as a QRESYNC server does (RFC 7162, RFC 6851).
 */
class VanishedSafeImapStoreTests {
	private val server = ServerSocket(0)
	private val commands = mutableListOf<String>()

	@AfterEach
	fun stop() {
		server.close()
	}

	@Test
	fun `plain Angus store fails with an NPE on a multi-UID VANISHED (the upstream bug)`() {
		serve()
		val store = Session.getInstance(props()).getStore("imap") as IMAPStore
		store.connect("127.0.0.1", server.localPort, "user", "pw")
		val folder = openWithQresync(store)

		assertThatThrownBy { folder.moveUIDMessages(folder.getMessagesByUID(1, 3), store.getFolder("Trash")) }
			.isInstanceOf(NullPointerException::class.java)
			.hasMessageContaining("getMessageNumber")
	}

	@Test
	fun `safe store moves three messages, keeps COPYUID and expunges all three`() {
		serve()
		val store = VanishedSafeImapStore.of(Session.getInstance(props()), "imap")
		store.connect("127.0.0.1", server.localPort, "user", "pw")
		val folder = openWithQresync(store)
		val messages = folder.getMessagesByUID(1, 3)

		val copied = folder.moveUIDMessages(messages, store.getFolder("Trash"))

		assertThat(copied.map { it.uid }).containsExactly(11L, 12L, 13L)
		assertThat(messages).allMatch { it.isExpunged }
		assertThat(commands).anyMatch { it.contains("MOVE 1:3 Trash") }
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

	private fun serve() {
		thread(isDaemon = true) {
			runCatching {
				server.accept().use { socket ->
					val out = socket.getOutputStream().bufferedWriter()
					val input = socket.getInputStream().bufferedReader()

					fun send(line: String) {
						out.write("$line\r\n")
						out.flush()
					}
					send("* OK [CAPABILITY IMAP4rev1 QRESYNC CONDSTORE ENABLE MOVE UIDPLUS] ready")
					while (true) {
						val line = input.readLine() ?: break
						synchronized(commands) { commands += line }
						val tag = line.substringBefore(' ')
						val cmd = line.substringAfter(' ').uppercase()
						when {
							cmd.startsWith("CAPABILITY") -> {
								send("* CAPABILITY IMAP4rev1 QRESYNC CONDSTORE ENABLE MOVE UIDPLUS")
								send("$tag OK done")
							}
							cmd.startsWith("LOGIN") -> send("$tag OK [CAPABILITY IMAP4rev1 QRESYNC CONDSTORE ENABLE MOVE UIDPLUS] in")
							cmd.startsWith("ENABLE") -> {
								send("* ENABLED QRESYNC")
								send("$tag OK enabled")
							}
							cmd.startsWith("SELECT") || cmd.startsWith("EXAMINE") -> {
								send("* 3 EXISTS")
								send("* 0 RECENT")
								send("* FLAGS (\\Seen \\Deleted)")
								send("* OK [UIDVALIDITY 1] ok")
								send("* OK [UIDNEXT 4] ok")
								send("* OK [HIGHESTMODSEQ 5] ok")
								send("$tag OK [READ-WRITE] selected")
							}
							cmd.startsWith("FETCH") || cmd.startsWith("UID FETCH") -> {
								(1..3).forEach { send("* $it FETCH (UID $it)") }
								send("$tag OK fetched")
							}
							cmd.startsWith("UID MOVE") || cmd.startsWith("MOVE") -> {
								send("* VANISHED 1:3")
								send("$tag OK [COPYUID 7 1:3 11:13] done")
							}
							cmd.startsWith("LOGOUT") -> {
								send("* BYE bye")
								send("$tag OK bye")
								break
							}
							else -> send("$tag OK")
						}
					}
				}
			}
		}
	}
}
