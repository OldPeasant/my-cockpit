package ch.sonensei.cockpit.mail.sync

import ch.sonensei.cockpit.core.events.domain.ChangeEventPublisher
import ch.sonensei.cockpit.core.events.domain.ChangeOp
import ch.sonensei.cockpit.core.web.NotFoundException
import ch.sonensei.cockpit.mail.imap.MailFolderService
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** How a folder sync went. */
data class FolderSyncResult(
	val folderId: UUID,
	/** The folder was synced from scratch: first sync, or the server changed its UIDVALIDITY. */
	val full: Boolean,
	val created: Int,
	val updated: Int,
	val removed: Int,
	/** Rows created for messages that arrived since the previous sync (incremental syncs only). */
	val arrived: List<UUID> = emptyList(),
)

/** What [MailHeaderSyncService.loadOlder] added. */
data class OlderMessagesResult(
	val loaded: Int,
	/** The server has even older messages in the folder. */
	val hasMore: Boolean,
)

/** What [MailHeaderSyncService.searchServer] found. */
data class ServerSearchResult(
	/** The cached messages the server found, at most `limit` (the most recently arrived ones). */
	val messageIds: List<UUID>,
	/** Headers of found messages that were not cached yet and are now. */
	val loaded: Int,
	/** The server found more than `limit` messages. */
	val hasMore: Boolean,
)

/**
 * Keeps the header cache of a folder in sync with the server (SPEC.md §7.2).
 *
 * - **Full sync** (first sync, or UIDVALIDITY changed): the headers of the messages that arrived within the
 *   account's sync window ([MailAccount.syncWindowMonths], default 12) are fetched. After a UIDVALIDITY change every
 *   cached UID is invalid: rows are detached first and found again by Message-ID. Linked rows the window pass did not
 *   find are then looked up by Message-ID on the server; the rest is removed.
 * - **Incremental sync**: messages from the cached UIDNEXT on are new; flags and expunges are reconciled with QRESYNC
 *   (changes and VANISHED reported on open) when the server supports it, else with CONDSTORE (`CHANGEDSINCE` the cached
 *   HIGHESTMODSEQ, plus a UID search for expunges), else by fetching the flags of every cached UID.
 * - **Older mail on demand** ([loadOlder]): the most recently arrived messages missing from the cache. Only the
 *   arrival dates of the missing messages in a window back from now that holds enough but not many more of them
 *   (about up to twice the limit, or one more day of mail) are read, not of all.
 * - **Search on the server** ([searchServer]): IMAP SEARCH in the folder; found messages missing from the cache are
 *   cached, so they can be listed and opened like any other.
 *
 * Syncs of the same folder run one after another. A folder whose content changed publishes a `MAIL_FOLDER` change
 * event; messages that arrived since the previous sync are announced by [NewMailAnnouncer].
 */
@Service
class MailHeaderSyncService(
	private val accounts: MailAccountRepository,
	private val folders: MailFolderRepository,
	private val mailbox: RemoteMailbox,
	private val store: MailHeaderStore,
	private val changes: ChangeEventPublisher,
	private val announcer: NewMailAnnouncer,
	private val clock: Clock,
) {
	private val log = LoggerFactory.getLogger(javaClass)
	private val locks = ConcurrentHashMap<UUID, ReentrantLock>()

	/**
	 * Syncs every selectable folder of an account (the folder list as last synced by [MailFolderService]). A folder
	 * that disappeared from the server is skipped; the next folder list sync removes it.
	 *
	 * @throws ch.sonensei.cockpit.mail.imap.MailConnectionException when the server cannot be reached
	 */
	fun syncAccount(accountId: UUID): List<FolderSyncResult> {
		account(accountId)
		return folders.findByAccountIdOrderByPathAsc(accountId).filter { it.selectable }.mapNotNull { folder ->
			try {
				syncFolder(folder.id)
			} catch (e: RemoteFolderNotFoundException) {
				log.info("Mail folder {} of account {} is gone from the server, skipped", folder.id, accountId)
				log.debug("Missing folder", e)
				null
			}
		}
	}

	/**
	 * Brings the cached headers of a folder up to date.
	 *
	 * @throws NotFoundException when the folder is not cached (or the account is gone)
	 * @throws RemoteFolderNotFoundException when the folder no longer exists on the server
	 * @throws ch.sonensei.cockpit.mail.imap.MailConnectionException when the server cannot be reached
	 */
	fun syncFolder(folderId: UUID): FolderSyncResult = sync(folderId, verifyUids = false)

	/**
	 * Like [syncFolder], but finds expunged messages by comparing the cached UIDs with the UIDs on the server, not by
	 * the changes since the cached HIGHESTMODSEQ. Used right after a mail action moved or deleted messages: a sync that
	 * read the folder before the action and stored its state afterwards cannot hide the expunge from this one.
	 */
	fun verifyFolder(folderId: UUID): FolderSyncResult = sync(folderId, verifyUids = true)

	/**
	 * Like [verifyFolder], unless a sync of the folder finished at or after [since] (checked once the folder's sync lock
	 * is held): then the server is not contacted and `null` is returned. A sync that was already running (a poll, IDLE)
	 * when this was called is waited for and counts, so it is not followed by a second one.
	 */
	fun verifyFolderUnlessSyncedSince(
		folderId: UUID,
		since: Instant,
	): FolderSyncResult? =
		lock(folderId).withLock {
			val synced = folder(folderId).lastSyncedAt
			if (synced != null && !synced.isBefore(since)) null else sync(folderId, verifyUids = true)
		}

	private fun sync(
		folderId: UUID,
		verifyUids: Boolean,
	): FolderSyncResult =
		lock(folderId).withLock {
			val folder = folder(folderId)
			val account = account(folder.accountId)
			// `\Noselect` folders only group others and cannot be opened.
			if (!folder.selectable) return@withLock FolderSyncResult(folder.id, full = false, 0, 0, 0)
			val known = folder.uidValidity?.let { validity -> folder.highestModSeq?.let { KnownFolderState(validity, it) } }
			val result =
				mailbox.withFolder(account, folder.path, known) { remote ->
					val sameValidity = folder.uidValidity == remote.status.uidValidity
					if (sameValidity) incremental(account, folder, remote, verifyUids) else full(account, folder, remote)
				}
			announce(result)
			if (result.arrived.isNotEmpty()) announcer.announce(account, folder, result.arrived)
			result
		}

	/**
	 * Loads up to [limit] of the messages missing from the cache into it, the most recently arrived (INTERNALDATE)
	 * first, e.g. when the list is scrolled past the sync window. Messages are picked by what is missing, not by UID,
	 * because UID order is not arrival order (a message moved into an archive keeps its old date but gets a new UID).
	 * A folder that was never synced (or whose UIDVALIDITY changed) is synced first. A folder that cannot hold
	 * messages (`\Noselect`) has nothing to load.
	 */
	fun loadOlder(
		folderId: UUID,
		limit: Int = DEFAULT_OLDER_LIMIT,
	): OlderMessagesResult {
		require(limit > 0) { "limit must be positive" }
		var changed = false
		val result =
			lock(folderId).withLock {
				val folder = folder(folderId)
				val account = account(folder.accountId)
				if (!folder.selectable) return@withLock OlderMessagesResult(0, false)
				mailbox.withFolder(account, folder.path, null) { remote ->
					if (folder.uidValidity != remote.status.uidValidity) {
						changed = full(account, folder, remote).changedAnything
					}
					val cached = store.locatedUids(folder.id).toHashSet()
					val missing = remote.uidsFrom(1).filter { it !in cached }
					val batch =
						if (missing.size <= limit) {
							missing
						} else {
							val candidates = newestMissing(remote, missing, limit)
							val dates = remote.receivedDates(candidates)
							candidates
								.sortedWith(compareByDescending<Long> { dates[it] ?: Instant.EPOCH }.thenByDescending { it })
								.take(limit)
								.sorted()
						}
					val counts =
						batch.chunked(BATCH_SIZE).fold(StoreCounts()) { acc, uids ->
							acc + store.upsert(account.id, folder.id, remote.headers(uids))
						}
					OlderMessagesResult(counts.created + counts.updated, missing.size > batch.size)
				}
			}
		if (changed || result.loaded > 0) changes.publish(FOLDER_EVENT, folderId, ChangeOp.UPDATED)
		return result
	}

	/**
	 * Searches the folder on the server for messages containing every one of [words] (IMAP `SEARCH TEXT`) and caches
	 * the headers of found messages that are not cached yet, of the [limit] most recently arrived ones. Like
	 * [loadOlder], a folder that was never synced (or whose UIDVALIDITY changed) is synced first, so the found UIDs
	 * match the cache.
	 *
	 * @throws NotFoundException when the folder is not cached (or the account is gone)
	 * @throws RemoteFolderNotFoundException when the folder no longer exists on the server
	 * @throws ch.sonensei.cockpit.mail.imap.MailConnectionException when the server cannot be reached
	 */
	fun searchServer(
		folderId: UUID,
		words: List<String>,
		limit: Int,
	): ServerSearchResult {
		require(limit > 0) { "limit must be positive" }
		var changed = false
		val result =
			lock(folderId).withLock {
				val folder = folder(folderId)
				val account = account(folder.accountId)
				if (!folder.selectable || words.isEmpty()) return@withLock ServerSearchResult(emptyList(), 0, false)
				mailbox.withFolder(account, folder.path, null) { remote ->
					if (folder.uidValidity != remote.status.uidValidity) {
						changed = full(account, folder, remote).changedAnything
					}
					val found = remote.search(words)
					val newest =
						if (found.size <= limit) {
							found
						} else {
							val dates = remote.receivedDates(found)
							found.sortedWith(compareByDescending<Long> { dates[it] ?: Instant.EPOCH }.thenByDescending { it }).take(limit)
						}
					val cached = store.locatedUids(folder.id).toHashSet()
					val counts =
						newest.filter { it !in cached }.sorted().chunked(BATCH_SIZE).fold(StoreCounts()) { acc, uids ->
							acc + store.upsert(account.id, folder.id, remote.headers(uids))
						}
					ServerSearchResult(store.locatedIds(folder.id, newest), counts.created + counts.updated, found.size > newest.size)
				}
			}
		if (changed || result.loaded > 0) changes.publish(FOLDER_EVENT, folderId, ChangeOp.UPDATED)
		return result
	}

	/**
	 * The missing messages that arrived since some time back from now, at least [limit] of them (or all): the window
	 * starts a week back and doubles while it holds too few. Once it holds enough, its start is bisected between the
	 * last two spans until the window holds at most about twice [limit] (or the two spans are a day apart, as `SINCE`
	 * compares by day), so a cache that is complete far back does not make every older message a candidate. The
	 * window does not depend on what is cached, so a single old message in the cache (moved in, found by
	 * [searchServer]) does not widen it.
	 *
	 * IMAP `SINCE` compares INTERNALDATE by day: on a server that maps every INTERNALDATE to its day in one timezone,
	 * every missing message outside the window arrived earlier than every one inside, so the [limit] most recently
	 * arrived are among these, and only their dates need to be read. A server that takes each message's day in its own offset can leave a message up to
	 * about a day newer than a loaded one outside the window; a later page then picks it up.
	 */
	private fun newestMissing(
		remote: RemoteFolder,
		missing: List<Long>,
		limit: Int,
	): List<Long> {
		val now = clock.instant()

		fun missingSince(span: Duration): List<Long> {
			val inWindow = remote.uidsSince(now.minus(span)).toHashSet()
			return missing.filter { it in inWindow }
		}

		var short = Duration.ZERO
		var span = WINDOW_START
		var candidates: List<Long>
		while (true) {
			if (!now.minus(span).isAfter(Instant.EPOCH)) return missing
			candidates = missingSince(span)
			if (candidates.size == missing.size) return candidates
			if (candidates.size >= limit) break
			short = span
			span = span.multipliedBy(2)
		}
		// `short` holds fewer than limit, `span` enough: narrow `span` while it holds too many.
		while (candidates.size > 2 * limit && span.minus(short) > Duration.ofDays(1)) {
			val middle = short.plus(span.minus(short).dividedBy(2))
			val inMiddle = missingSince(middle)
			if (inMiddle.size >= limit) {
				span = middle
				candidates = inMiddle
			} else {
				short = middle
			}
		}
		return candidates
	}

	private fun full(
		account: MailAccount,
		folder: MailFolder,
		remote: RemoteFolder,
	): FolderSyncResult {
		val resync = folder.uidValidity != null
		if (resync) {
			log.info("UIDVALIDITY of mail folder {} changed, resyncing it", folder.id)
			store.detachFolder(folder.id)
		}
		val since =
			clock
				.instant()
				.atZone(ZoneOffset.UTC)
				.minusMonths(account.syncWindowMonths.toLong())
				.toInstant()
		var counts =
			remote.uidsSince(since).chunked(BATCH_SIZE).fold(StoreCounts()) { acc, uids ->
				acc + store.upsert(account.id, folder.id, remote.headers(uids))
			}
		// Also on the first sync: rows restored from a backup are detached refs that links or reminders point to.
		counts += retakeLinked(account, folder, remote)
		if (resync) counts += StoreCounts(removed = store.pruneDetached(folder.id))
		store.finish(folder.id, remote.status, clock.instant())
		return FolderSyncResult(folder.id, full = true, counts.created, counts.updated, counts.removed)
	}

	/**
	 * After the window pass of a full sync: linked or reminded rows still detached (after a UIDVALIDITY change, or
	 * restored from a backup) may belong to messages older than the window that are still in the folder. They are looked
	 * up by Message-ID so the links and reminders keep pointing at a located message.
	 */
	private fun retakeLinked(
		account: MailAccount,
		folder: MailFolder,
		remote: RemoteFolder,
	): StoreCounts {
		val wanted = store.linkedDetachedMessageIds(folder.id).toSet()
		if (wanted.isEmpty()) return StoreCounts()
		val located = store.locatedUids(folder.id).toHashSet()
		return remote.uidsWithMessageIds(wanted).filter { it !in located }.chunked(BATCH_SIZE).fold(StoreCounts()) { acc, uids ->
			// The server matches substrings: only the exact Message-IDs are taken.
			acc + store.upsert(account.id, folder.id, remote.headers(uids).filter { it.messageId in wanted })
		}
	}

	private fun incremental(
		account: MailAccount,
		folder: MailFolder,
		remote: RemoteFolder,
		verifyUids: Boolean = false,
	): FolderSyncResult {
		val status = remote.status
		val cached = store.locatedUids(folder.id)
		val lowest = cached.firstOrNull()
		val cachedModSeq = folder.highestModSeq
		val qresync = remote.qresyncChanges
		val (flagChanges, vanished) =
			when {
				lowest == null -> emptyList<RemoteFlagState>() to emptySet()
				qresync != null -> qresync.changed to qresync.vanished
				status.condstore && cachedModSeq != null && status.highestModSeq != null -> {
					val changed = if (status.highestModSeq == cachedModSeq) emptyList() else remote.flagsChangedSince(lowest, cachedModSeq)
					changed to (cached.toSet() - remote.uidsFrom(lowest).toSet())
				}
				else -> {
					val states = remote.flagsFrom(lowest)
					states to (cached.toSet() - states.map { it.uid }.toSet())
				}
			}
		// Only QRESYNC reports vanished UIDs instead of comparing UID sets; a verified sync compares them as well.
		val compareUids = verifyUids && qresync != null && lowest != null
		val gone = if (compareUids) vanished + (cached.toSet() - remote.uidsFrom(checkNotNull(lowest)).toSet()) else vanished
		val counts = store.reconcile(folder.id, flagChanges, gone)
		val previousNext = folder.uidNext ?: 1
		val arrivals =
			if (status.uidNext > previousNext) {
				val known = cached.toSet()
				remote.uidsFrom(previousNext).filter { it !in known }.chunked(BATCH_SIZE).fold(StoreCounts()) { acc, uids ->
					acc + store.upsert(account.id, folder.id, remote.headers(uids))
				}
			} else {
				StoreCounts()
			}
		store.finish(folder.id, status, clock.instant())
		val total = counts + arrivals
		return FolderSyncResult(folder.id, full = false, total.created, total.updated, total.removed, arrivals.createdIds)
	}

	private fun announce(result: FolderSyncResult) {
		if (result.changedAnything) changes.publish(FOLDER_EVENT, result.folderId, ChangeOp.UPDATED)
	}

	private val FolderSyncResult.changedAnything: Boolean get() = created + updated + removed > 0

	private fun lock(folderId: UUID) = locks.computeIfAbsent(folderId) { ReentrantLock() }

	private fun folder(folderId: UUID): MailFolder = folders.findById(folderId).orElse(null) ?: throw NotFoundException("Folder not found")

	private fun account(accountId: UUID): MailAccount =
		accounts.findById(accountId).orElse(null) ?: throw NotFoundException("Mail account not found")

	companion object {
		const val DEFAULT_OLDER_LIMIT = 100
		private const val BATCH_SIZE = 200
		private val WINDOW_START = Duration.ofDays(7)
		private const val FOLDER_EVENT = MailFolderService.FOLDER_EVENT
	}
}
