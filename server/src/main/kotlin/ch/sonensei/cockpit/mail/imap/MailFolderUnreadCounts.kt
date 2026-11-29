package ch.sonensei.cockpit.mail.imap

import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailMessageRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Unread counts of folders for the folder list: the cached messages of a folder with `seen = false`. They come from
 * the local cache only (no IMAP round trip), so messages outside the synced window are not counted. Folders without
 * messages and folders that cannot hold messages report 0.
 */
@Service
@Transactional(readOnly = true)
class MailFolderUnreadCounts(
	private val messages: MailMessageRepository,
) {
	/** The unread count of every folder of [accountId] that has unread messages, by folder id, in one query. */
	fun byFolder(accountId: UUID): Map<UUID, Int> = messages.countUnreadByFolder(accountId).associate { it.folderId to it.unread.toInt() }

	/** The unread count of each of [folders] (all of one account), with one query. */
	fun of(
		accountId: UUID,
		folders: List<MailFolder>,
	): Map<UUID, Int> {
		if (folders.isEmpty()) return emptyMap()
		val counts = byFolder(accountId)
		return folders.associate { it.id to if (it.selectable) counts[it.id] ?: 0 else 0 }
	}

	/** The unread count of a single folder. */
	fun of(folder: MailFolder): Int = if (folder.selectable) messages.countByFolderIdAndUidIsNotNullAndSeenFalse(folder.id).toInt() else 0
}
