package ch.sonensei.cockpit.mail.imap

import jakarta.mail.Session
import jakarta.mail.URLName
import org.eclipse.angus.mail.iap.Response
import org.eclipse.angus.mail.imap.IMAPFolder
import org.eclipse.angus.mail.imap.IMAPStore
import org.eclipse.angus.mail.imap.protocol.IMAPResponse
import org.eclipse.angus.mail.imap.protocol.ListInfo
import org.eclipse.angus.mail.imap.protocol.UIDSet

/**
 * An [IMAPStore] whose folders survive an untagged `VANISHED` response with two or more UIDs.
 *
 * Once QRESYNC is enabled on a connection (the header sync opens folders with it, and `ENABLE` stays on for the
 * connection), the server reports expunges as `* VANISHED <uid-set>` instead of `EXPUNGE` (RFC 7162 §3.2.10). Angus
 * Mail (2.0.5, still in 2.1.0-M1) builds the expunged messages for that response in `createMessagesForUIDs` with an
 * off-by-one (`msgs[i++] = m` inside a `for` that also increments `i`), so every second slot stays null and
 * `IMAPFolder.handleResponse` throws a NullPointerException, after the server already applied the command (a
 * `UID MOVE` of several messages, see `docs/upstream/angus-mail-vanished-npe.md`).
 *
 * [VanishedSafeImapFolder] hands such a response to Angus as one `VANISHED` per UID, which Angus handles correctly
 * (slot 0 is filled): the message cache and the folder listeners stay exactly as Angus intends. The UIDs go from the
 * highest down, so expunging one message never renumbers the ones still to come: Angus expunges a vanished message
 * from its cache using its stored message number as the current sequence number (ascending order left every second
 * message unexpunged in the scripted-server test).
 * `VANISHED (EARLIER)` is passed on unchanged; Angus handles it on `SELECT` only and it does not reach this path.
 *
 * Drop this workaround only once Angus handles a multi-UID `VANISHED` correctly in both respects: the off-by-one in
 * `createMessagesForUIDs` and the expunge by stale message number in ascending order in `handleResponse`. Verify that
 * with `VanishedSafeImapStoreTests` against a plain Angus store (no NPE, and every vanished message expunged).
 */
class VanishedSafeImapStore(
	session: Session,
	protocol: String,
	ssl: Boolean,
) : IMAPStore(session, URLName(protocol, null, -1, null, null, null), protocol, ssl) {
	override fun newIMAPFolder(
		fullName: String,
		separator: Char,
		isNamespace: Boolean?,
	): IMAPFolder = VanishedSafeImapFolder(fullName, separator, this, isNamespace)

	override fun newIMAPFolder(li: ListInfo): IMAPFolder = VanishedSafeImapFolder(li, this)

	companion object {
		/** A not yet connected store for [protocol] (`imap` or `imaps`) in [session]. */
		fun of(
			session: Session,
			protocol: String,
		): VanishedSafeImapStore = VanishedSafeImapStore(session, protocol, protocol == "imaps")
	}
}

/** An [IMAPFolder] that splits a multi-UID `VANISHED` response, see [VanishedSafeImapStore]. */
class VanishedSafeImapFolder : IMAPFolder {
	constructor(fullName: String, separator: Char, store: IMAPStore, isNamespace: Boolean?) :
		super(fullName, separator, store, isNamespace)

	constructor(li: ListInfo, store: IMAPStore) : super(li, store)

	override fun handleResponse(r: Response) {
		val single = splitVanished(r)
		if (single == null) super.handleResponse(r) else single.forEach { super.handleResponse(it) }
	}

	internal companion object {
		private val VANISHED = Regex("""^\*\s+VANISHED\s+([0-9:,]+)\s*$""", RegexOption.IGNORE_CASE)

		/** One `VANISHED` response per UID (highest first) when [r] is a `VANISHED` (not EARLIER) with 2+ UIDs, else null. */
		fun splitVanished(r: Response): List<IMAPResponse>? {
			if (r !is IMAPResponse || !r.isUnTagged) return null
			val set = VANISHED.find(r.toString())?.groupValues?.get(1) ?: return null
			val uids = UIDSet.toArray(UIDSet.parseUIDSets(set) ?: return null) ?: return null
			if (uids.size < 2) return null
			return uids.sortedDescending().map { IMAPResponse("* VANISHED $it") }
		}
	}
}
