package ch.sonensei.cockpit.mail.imap

import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * A scripted IMAP server for one connection that advertises QRESYNC, MOVE and UIDPLUS (GreenMail lacks QRESYNC). Its
 * INBOX holds the messages with UIDs 1 to 3 (sequence number = UID); `MOVE`/`UID MOVE` and `UID EXPUNGE` answer with
 * `* VANISHED 1:3`, as a server does once QRESYNC is enabled (RFC 7162), and a move adds `COPYUID 7 1:3 11:13`.
 */
class ScriptedQresyncImapServer : AutoCloseable {
	private val server = ServerSocket(0)
	private val received = mutableListOf<String>()

	val port: Int get() = server.localPort

	/** The command lines received so far, without tags. */
	val commands: List<String> get() = synchronized(received) { received.toList() }

	init {
		thread(isDaemon = true) { runCatching { serve() } }
	}

	override fun close() = server.close()

	private fun serve() =
		server.accept().use { socket ->
			val out = socket.getOutputStream().bufferedWriter()
			val input = socket.getInputStream().bufferedReader()

			fun send(line: String) {
				out.write("$line\r\n")
				out.flush()
			}
			send("* OK [CAPABILITY $CAPABILITIES] ready")
			while (true) {
				val line = input.readLine() ?: break
				val tag = line.substringBefore(' ')
				val cmd = line.substringAfter(' ').uppercase()
				synchronized(received) { received += line.substringAfter(' ') }
				when {
					cmd.startsWith("CAPABILITY") -> {
						send("* CAPABILITY $CAPABILITIES")
						send("$tag OK done")
					}
					cmd.startsWith("LOGIN") -> send("$tag OK [CAPABILITY $CAPABILITIES] in")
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
					cmd.startsWith("UID EXPUNGE") -> {
						send("* VANISHED 1:3")
						send("$tag OK expunged")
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

	private companion object {
		const val CAPABILITIES = "IMAP4rev1 QRESYNC CONDSTORE ENABLE MOVE UIDPLUS"
	}
}
