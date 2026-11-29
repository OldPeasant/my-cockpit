package ch.sonensei.cockpit.mail.api

import ch.sonensei.cockpit.core.web.InvalidRequestException
import ch.sonensei.cockpit.core.web.NotFoundException
import ch.sonensei.cockpit.mail.imap.MailConnectionException
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailFolderRole
import ch.sonensei.cockpit.mail.sync.MailHeaderSyncService
import ch.sonensei.cockpit.mail.sync.RemoteFolderNotFoundException
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** How a requested check of one folder ended (within the wait). */
sealed interface FolderCheck {
	val folder: MailFolder

	/** The check finished; [folder] is its state afterwards. */
	data class Finished(
		override val folder: MailFolder,
	) : FolderCheck

	/** The check did not finish within the wait and continues in the background. */
	data class Running(
		override val folder: MailFolder,
	) : FolderCheck

	/** The check failed: the server could not be reached ([error]) or the folder is gone from it. */
	data class Failed(
		override val folder: MailFolder,
		val error: Exception,
	) : FolderCheck
}

/**
 * Checks folders against the mail server now, on request of a client, instead of at the next poll: a verified sync
 * ([MailHeaderSyncService.verifyFolderUnlessSyncedSince]) that finds new messages, flag changes and expunged messages by
 * UID set.
 *
 * Requests for a folder whose check is still running join it instead of queueing another one. A check is skipped
 * (no server contact) when a sync of the folder finished within [debounce] before the request, or while the request
 * waited for the folder's sync lock (a poll or IDLE sync already running). The syncs run through
 * [MailHeaderSyncService], so its per-folder lock and the connection pool apply.
 */
@Service
class MailFolderSyncNow internal constructor(
	private val sync: MailHeaderSyncService,
	private val folders: MailFolderRepository,
	private val accounts: MailAccountRepository,
	private val clock: Clock,
	private val executor: ExecutorService,
	private val debounce: Duration,
) {
	@Autowired
	constructor(
		sync: MailHeaderSyncService,
		folders: MailFolderRepository,
		accounts: MailAccountRepository,
		clock: Clock,
	) : this(sync, folders, accounts, clock, Executors.newVirtualThreadPerTaskExecutor(), DEBOUNCE)

	private val log = LoggerFactory.getLogger(javaClass)

	/** The running check per folder id. */
	private val running = ConcurrentHashMap<UUID, CompletableFuture<Unit>>()

	/**
	 * Checks one folder, waiting up to [wait] for the check to finish.
	 *
	 * @throws NotFoundException for an unknown folder, or one that no longer exists on the server
	 * @throws InvalidRequestException for a folder that cannot hold messages (`\Noselect`)
	 * @throws MailConnectionException when the server cannot be reached
	 */
	fun check(
		folderId: UUID,
		wait: Duration = WAIT,
	): FolderCheck =
		when (val result = await(start(selectable(folderId)), wait)) {
			is FolderCheck.Failed -> throw result.error
			else -> result
		}

	/**
	 * Checks the Inbox of every account at once, waiting up to [wait] in total. An account failing does not fail the
	 * others; accounts without a cached Inbox are left out.
	 */
	fun checkInboxes(wait: Duration = WAIT): List<FolderCheck> {
		val inboxes =
			accounts.findAllByOrderByDisplayNameAscIdAsc().mapNotNull { folders.findByAccountIdAndRole(it.id, MailFolderRole.INBOX) }
		val started = inboxes.filter { it.selectable }.map { start(it) }
		val deadline = System.nanoTime() + wait.toNanos()
		return started.map { await(it, Duration.ofNanos((deadline - System.nanoTime()).coerceAtLeast(0))) }
	}

	private fun selectable(folderId: UUID): MailFolder {
		val folder = folders.findById(folderId).orElse(null) ?: throw NotFoundException("Folder not found")
		if (!folder.selectable) throw InvalidRequestException("id", "The folder cannot hold messages")
		return folder
	}

	private fun start(folder: MailFolder): Pair<MailFolder, CompletableFuture<Unit>> {
		var created: CompletableFuture<Unit>? = null
		val future =
			running.computeIfAbsent(folder.id) {
				CompletableFuture<Unit>().also { created = it }
			}
		val mine = created ?: return folder to future
		// Syncs finished since then count as this check's result.
		val since = clock.instant().minus(debounce)
		try {
			executor.execute { run(folder.id, since, mine) }
		} catch (e: RejectedExecutionException) {
			log.debug("Check of mail folder {} dropped: shutting down", folder.id)
			running.remove(folder.id, mine)
			mine.completeExceptionally(e)
		}
		return folder to future
	}

	private fun run(
		folderId: UUID,
		since: Instant,
		future: CompletableFuture<Unit>,
	) {
		var error: Throwable? = null
		try {
			val result = sync.verifyFolderUnlessSyncedSince(folderId, since)
			log.debug("Checked mail folder {}: {}", folderId, result ?: "synced recently, skipped")
		} catch (e: Throwable) {
			error = e
			logFailure(folderId, e)
		} finally {
			// Removed before completing, so a request woken by the result starts a new check instead of joining this one.
			running.remove(folderId, future)
			if (error == null) future.complete(Unit) else future.completeExceptionally(error)
		}
		if (error is Error) throw error
	}

	/** Logged here, not when a request maps the failure: after a 202 nobody waits for the result any more. */
	private fun logFailure(
		folderId: UUID,
		e: Throwable,
	) {
		when (e) {
			is MailConnectionException -> {
				log.info("Check of mail folder {} failed: {}", folderId, e.error)
				log.debug("Check failure", e.cause)
			}
			is RemoteFolderNotFoundException -> log.debug("Mail folder {} is gone from the server", folderId, e)
			is NotFoundException -> log.debug("Mail folder {} is gone", folderId)
			else -> {
				log.warn("Check of mail folder {} failed ({})", folderId, e.javaClass.simpleName)
				log.debug("Check failure", e)
			}
		}
	}

	private fun await(
		started: Pair<MailFolder, CompletableFuture<Unit>>,
		wait: Duration,
	): FolderCheck {
		val (folder, future) = started
		return try {
			future.get(wait.toNanos(), TimeUnit.NANOSECONDS)
			FolderCheck.Finished(current(folder))
		} catch (_: TimeoutException) {
			FolderCheck.Running(current(folder))
		} catch (e: ExecutionException) {
			FolderCheck.Failed(current(folder), failure(e.cause))
		} catch (e: InterruptedException) {
			Thread.currentThread().interrupt()
			FolderCheck.Running(current(folder))
		}
	}

	/** Maps the failure of a check to the error of the request; [run] already logged it. */
	private fun failure(cause: Throwable?): Exception =
		when (cause) {
			is MailConnectionException -> cause
			is RemoteFolderNotFoundException -> NotFoundException("Mail folder not found on the server")
			is NotFoundException -> cause
			else -> IllegalStateException("Check of mail folder failed", cause)
		}

	/** The folder as stored now; the row as requested when it was removed meanwhile. */
	private fun current(folder: MailFolder): MailFolder = folders.findById(folder.id).orElse(folder)

	@PreDestroy
	fun shutdown() {
		executor.shutdown()
	}

	companion object {
		/** How long a request waits for its check before answering that it continues in the background. */
		val WAIT: Duration = Duration.ofSeconds(15)

		/** A sync that finished this recently answers a request without contacting the server again. */
		val DEBOUNCE: Duration = Duration.ofSeconds(5)
	}
}
