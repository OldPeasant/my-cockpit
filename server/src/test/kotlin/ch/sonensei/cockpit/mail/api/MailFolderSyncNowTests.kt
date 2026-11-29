package ch.sonensei.cockpit.mail.api

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import ch.sonensei.cockpit.core.web.InvalidRequestException
import ch.sonensei.cockpit.core.web.NotFoundException
import ch.sonensei.cockpit.mail.imap.MailConnectionError
import ch.sonensei.cockpit.mail.imap.MailConnectionException
import ch.sonensei.cockpit.mail.model.MailAccount
import ch.sonensei.cockpit.mail.model.MailAccountRepository
import ch.sonensei.cockpit.mail.model.MailAccountType
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRepository
import ch.sonensei.cockpit.mail.model.MailFolderRole
import ch.sonensei.cockpit.mail.model.MailSecurity
import ch.sonensei.cockpit.mail.sync.FolderSyncResult
import ch.sonensei.cockpit.mail.sync.MailHeaderSyncService
import ch.sonensei.cockpit.mail.sync.RemoteFolderNotFoundException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Optional
import java.util.UUID
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** [MailFolderSyncNow] with the header sync and repositories replaced, and executors the test controls. */
@Timeout(30, unit = TimeUnit.SECONDS)
class MailFolderSyncNowTests {
	private val now = Instant.parse("2026-11-20T10:00:00Z")
	private val clock = Clock.fixed(now, ZoneOffset.UTC)
	private val debounce = Duration.ofSeconds(5)
	private val sync = mockk<MailHeaderSyncService>()
	private val folders = mockk<MailFolderRepository>()
	private val accounts = mockk<MailAccountRepository>()
	private val threads = Executors.newVirtualThreadPerTaskExecutor()
	private val accountId = UUID.randomUUID()
	private val folder = MailFolder(accountId, "Projects", "Projects")

	init {
		every { folders.findById(folder.id) } returns Optional.of(folder)
		every { sync.verifyFolderUnlessSyncedSince(any(), any()) } answers { FolderSyncResult(firstArg(), full = false, 0, 0, 0) }
	}

	private val logger = LoggerFactory.getLogger(MailFolderSyncNow::class.java) as Logger
	private val appender = ListAppender<ILoggingEvent>()
	private val previousLevel: Level? = logger.level

	init {
		logger.level = Level.DEBUG
		appender.start()
		logger.addAppender(appender)
	}

	@AfterEach
	fun tearDown() {
		threads.shutdownNow()
		logger.detachAppender(appender)
		logger.level = previousLevel
	}

	private fun logged(minimum: Level) = appender.list.filter { it.level.isGreaterOrEqual(minimum) }

	private fun syncNow(executor: ExecutorService) = MailFolderSyncNow(sync, folders, accounts, clock, executor, debounce)

	@Test
	fun `a check runs one verified sync that counts syncs finished within the debounce, and answers the folder as stored`() {
		val stored = MailFolder(accountId, "Projects", "Projects", folder.id).apply { lastSyncedAt = now }
		every { folders.findById(folder.id) } returnsMany listOf(Optional.of(folder), Optional.of(stored))

		val check = syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1))

		check shouldBe FolderCheck.Finished(stored)
		check.folder.lastSyncedAt shouldBe now
		verify(exactly = 1) { sync.verifyFolderUnlessSyncedSince(folder.id, now.minus(debounce)) }
	}

	@Test
	fun `a check the sync skipped because of a recent sync answers Finished`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } returns null

		syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1)) shouldBe FolderCheck.Finished(folder)
		verify(exactly = 1) { sync.verifyFolderUnlessSyncedSince(folder.id, now.minus(debounce)) }
	}

	@Test
	fun `a folder removed while its check ran is answered as it was requested`() {
		every { folders.findById(folder.id) } returnsMany listOf(Optional.of(folder), Optional.empty())

		syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1)).folder shouldBeSameInstanceAs folder
	}

	@Test
	fun `requests for a folder whose check is pending join it instead of starting another`() {
		val executor = ManualExecutor()
		val syncNow = syncNow(executor)

		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()
		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()
		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()

		executor.tasks shouldHaveSize 1
		executor.runAll()
		verify(exactly = 1) { sync.verifyFolderUnlessSyncedSince(any(), any()) }

		// Once the check finished, a new request starts a new one (the sync itself decides whether to skip it).
		syncNow.check(folder.id, Duration.ZERO)
		executor.tasks shouldHaveSize 1
	}

	@Test
	fun `concurrent requests on several threads coalesce into one sync and all see it finish`() {
		val started = CountDownLatch(1)
		val release = CountDownLatch(1)
		val calls = AtomicInteger()
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } answers {
			calls.incrementAndGet()
			started.countDown()
			release.await()
			FolderSyncResult(folder.id, full = false, 1, 0, 1)
		}
		val syncNow = syncNow(threads)
		val callers = Executors.newFixedThreadPool(4)
		try {
			val first = callers.submit<FolderCheck> { syncNow.check(folder.id, Duration.ofSeconds(10)) }
			started.await(5, TimeUnit.SECONDS) shouldBe true
			val others = (1..3).map { callers.submit<FolderCheck> { syncNow.check(folder.id, Duration.ofSeconds(10)) } }
			// Give the joining requests time to reach the running check before it finishes.
			Thread.sleep(200)
			release.countDown()

			(listOf(first) + others).forEach { it.get(10, TimeUnit.SECONDS).shouldBeInstanceOf<FolderCheck.Finished>() }
			calls.get() shouldBe 1
		} finally {
			release.countDown()
			callers.shutdownNow()
		}
	}

	@Test
	fun `a check that does not finish within the wait answers Running and continues in the background`() {
		val release = CountDownLatch(1)
		val done = CountDownLatch(1)
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } answers {
			release.await()
			done.countDown()
			FolderSyncResult(folder.id, full = false, 0, 0, 0)
		}
		val syncNow = syncNow(threads)

		syncNow.check(folder.id, Duration.ofMillis(50)) shouldBe FolderCheck.Running(folder)

		release.countDown()
		done.await(5, TimeUnit.SECONDS) shouldBe true
		verify(exactly = 1) { sync.verifyFolderUnlessSyncedSince(folder.id, any()) }
	}

	@Test
	fun `an interrupted wait answers Running and keeps the interrupt flag`() {
		val syncNow = syncNow(ManualExecutor())
		Thread.currentThread().interrupt()
		try {
			syncNow.check(folder.id, Duration.ofSeconds(5)).shouldBeInstanceOf<FolderCheck.Running>()
			Thread.currentThread().isInterrupted shouldBe true
		} finally {
			Thread.interrupted()
		}
	}

	@Test
	fun `a mail server failure is thrown as the same connection exception, and a later request tries again`() {
		val failure = MailConnectionException(MailConnectionError.CONNECTION_FAILED, RuntimeException("down"))
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws failure
		val syncNow = syncNow(DirectExecutor())

		shouldThrow<MailConnectionException> { syncNow.check(folder.id, Duration.ofSeconds(1)) } shouldBeSameInstanceAs failure
		shouldThrow<MailConnectionException> { syncNow.check(folder.id, Duration.ofSeconds(1)) }
		verify(exactly = 2) { sync.verifyFolderUnlessSyncedSince(folder.id, any()) }
	}

	@Test
	fun `a folder gone from the server is not found`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws RemoteFolderNotFoundException("Projects")

		shouldThrow<NotFoundException> { syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1)) }
	}

	@Test
	fun `a folder removed from the cache before its sync is not found`() {
		val gone = NotFoundException("Mail folder not found")
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws gone

		shouldThrow<NotFoundException> { syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1)) } shouldBeSameInstanceAs gone
	}

	@Test
	fun `an unexpected failure is wrapped without its message, keeping the cause`() {
		val cause = IllegalArgumentException("fictitious internal detail")
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws cause

		val thrown = shouldThrow<IllegalStateException> { syncNow(DirectExecutor()).check(folder.id, Duration.ofSeconds(1)) }
		thrown.cause shouldBeSameInstanceAs cause
		thrown.message shouldBe "Check of mail folder failed"
	}

	@Test
	fun `an unknown folder is not found and a non-selectable one invalid, both without contacting the server`() {
		val unknown = UUID.randomUUID()
		every { folders.findById(unknown) } returns Optional.empty()
		val group = MailFolder(accountId, "Group", "Group").apply { selectable = false }
		every { folders.findById(group.id) } returns Optional.of(group)
		val syncNow = syncNow(DirectExecutor())

		shouldThrow<NotFoundException> { syncNow.check(unknown, Duration.ofSeconds(1)) }
		val invalid = shouldThrow<InvalidRequestException> { syncNow.check(group.id, Duration.ofSeconds(1)) }
		invalid.fieldErrors.single().field shouldBe "id"
		verify(exactly = 0) { sync.verifyFolderUnlessSyncedSince(any(), any()) }
	}

	@Test
	fun `a request after shutdown fails without leaving a check behind that later requests would join`() {
		val executor = ManualExecutor()
		val syncNow = syncNow(executor)
		syncNow.shutdown()
		executor.isShutdown shouldBe true

		shouldThrow<IllegalStateException> { syncNow.check(folder.id, Duration.ofSeconds(1)) }
		shouldThrow<IllegalStateException> { syncNow.check(folder.id, Duration.ofSeconds(1)) }
		executor.rejected shouldBe 2
	}

	@Test
	fun `an Error thrown by the sync completes the check and removes it, so a later request starts a new one`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws FictitiousError()
		val executor = ManualExecutor()
		val syncNow = syncNow(executor)

		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()
		// The Error is rethrown on the executor thread after the check was completed and removed.
		shouldThrow<FictitiousError> { executor.runAll() }

		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } answers { FolderSyncResult(folder.id, full = false, 0, 0, 0) }
		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()
		executor.tasks shouldHaveSize 1
		executor.runAll()
		verify(exactly = 2) { sync.verifyFolderUnlessSyncedSince(folder.id, any()) }
	}

	@Test
	fun `a request waiting on a check that throws an Error gets the wrapped failure instead of hanging`() {
		val error = FictitiousError()
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws error
		val syncNow = syncNow(threads)

		val thrown = shouldThrow<IllegalStateException> { syncNow.check(folder.id, Duration.ofSeconds(5)) }
		thrown.cause shouldBeSameInstanceAs error
	}

	@Test
	fun `a connection failure is logged once at INFO with its error code, however many requests joined`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws
			MailConnectionException(MailConnectionError.AUTHENTICATION_FAILED, RuntimeException("fictitious server reply"))
		val executor = ManualExecutor()
		val syncNow = syncNow(executor)
		repeat(3) { syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>() }

		executor.runAll()

		val info = logged(Level.INFO)
		info shouldHaveSize 1
		info.single().level shouldBe Level.INFO
		info.single().formattedMessage shouldBe "Check of mail folder ${folder.id} failed: AUTHENTICATION_FAILED"
		info.single().throwableProxy shouldBe null
	}

	@Test
	fun `a check failing after the request answered Running is still logged`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws IllegalArgumentException("fictitious internal detail")
		val executor = ManualExecutor()
		val syncNow = syncNow(executor)
		syncNow.check(folder.id, Duration.ZERO).shouldBeInstanceOf<FolderCheck.Running>()
		logged(Level.INFO).shouldBeEmpty()

		executor.runAll()

		val warn = logged(Level.INFO).single()
		warn.level shouldBe Level.WARN
		warn.formattedMessage shouldBe "Check of mail folder ${folder.id} failed (IllegalArgumentException)"
		warn.throwableProxy shouldBe null
		// The detail and stack trace only at DEBUG.
		appender.list.filter { it.level == Level.DEBUG }.any { it.throwableProxy?.message == "fictitious internal detail" } shouldBe true
	}

	@Test
	fun `a folder gone from the server or the cache is logged only at DEBUG`() {
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws RemoteFolderNotFoundException("Projects")
		val syncNow = syncNow(DirectExecutor())
		shouldThrow<NotFoundException> { syncNow.check(folder.id, Duration.ofSeconds(1)) }
		every { sync.verifyFolderUnlessSyncedSince(folder.id, any()) } throws NotFoundException("Mail folder not found")
		shouldThrow<NotFoundException> { syncNow.check(folder.id, Duration.ofSeconds(1)) }

		logged(Level.INFO).shouldBeEmpty()
		appender.list.map { it.formattedMessage } shouldBe
			listOf("Mail folder ${folder.id} is gone from the server", "Mail folder ${folder.id} is gone")
	}

	@Test
	fun `checking all inboxes reports a failing account and still finishes the others`() {
		val ok = account("Ann")
		val failing = account("Bob")
		val withoutInbox = account("Cid")
		val groupOnly = account("Dee")
		val okInbox = inbox(ok)
		val failingInbox = inbox(failing)
		val groupInbox = inbox(groupOnly).apply { selectable = false }
		every { accounts.findAllByOrderByDisplayNameAscIdAsc() } returns listOf(ok, failing, withoutInbox, groupOnly)
		every { folders.findByAccountIdAndRole(withoutInbox.id, MailFolderRole.INBOX) } returns null
		val failure = MailConnectionException(MailConnectionError.AUTHENTICATION_FAILED)
		every { sync.verifyFolderUnlessSyncedSince(failingInbox.id, any()) } throws failure

		val checks = syncNow(DirectExecutor()).checkInboxes(Duration.ofSeconds(1))

		checks shouldBe listOf(FolderCheck.Finished(okInbox), FolderCheck.Failed(failingInbox, failure))
		verify(exactly = 1) { sync.verifyFolderUnlessSyncedSince(okInbox.id, now.minus(debounce)) }
		verify(exactly = 0) { sync.verifyFolderUnlessSyncedSince(groupInbox.id, any()) }
	}

	@Test
	fun `checking all inboxes maps a vanished inbox and an unexpected failure like a single check`() {
		val gone = account("Ann")
		val broken = account("Bob")
		val goneInbox = inbox(gone)
		val brokenInbox = inbox(broken)
		every { accounts.findAllByOrderByDisplayNameAscIdAsc() } returns listOf(gone, broken)
		every { sync.verifyFolderUnlessSyncedSince(goneInbox.id, any()) } throws RemoteFolderNotFoundException("INBOX")
		every { sync.verifyFolderUnlessSyncedSince(brokenInbox.id, any()) } throws IllegalArgumentException("fictitious")

		val (first, second) = syncNow(DirectExecutor()).checkInboxes(Duration.ofSeconds(1))

		first.shouldBeInstanceOf<FolderCheck.Failed>().error.shouldBeInstanceOf<NotFoundException>()
		second.shouldBeInstanceOf<FolderCheck.Failed>().error.shouldBeInstanceOf<IllegalStateException>()
	}

	@Test
	fun `checking all inboxes shares one wait, a slow inbox is Running while a fast one finished`() {
		val fast = account("Ann")
		val slow = account("Bob")
		val fastInbox = inbox(fast)
		val slowInbox = inbox(slow)
		val release = CountDownLatch(1)
		every { accounts.findAllByOrderByDisplayNameAscIdAsc() } returns listOf(slow, fast)
		every { sync.verifyFolderUnlessSyncedSince(slowInbox.id, any()) } answers {
			release.await()
			FolderSyncResult(slowInbox.id, full = false, 0, 0, 0)
		}
		try {
			val checks = syncNow(threads).checkInboxes(Duration.ofMillis(300))

			checks shouldBe listOf(FolderCheck.Running(slowInbox), FolderCheck.Finished(fastInbox))
		} finally {
			release.countDown()
		}
	}

	@Test
	fun `checking all inboxes without accounts checks nothing`() {
		every { accounts.findAllByOrderByDisplayNameAscIdAsc() } returns emptyList()

		syncNow(DirectExecutor()).checkInboxes(Duration.ofSeconds(1)).shouldBeEmpty()
	}

	private fun account(name: String) =
		MailAccount(
			MailAccountType.IMAP_SMTP,
			name,
			"${name.lowercase()}@example.test",
			"imap.example.test",
			993,
			MailSecurity.SSL_TLS,
			"smtp.example.test",
			465,
			MailSecurity.SSL_TLS,
			name.lowercase(),
		)

	private fun inbox(account: MailAccount): MailFolder {
		val inbox = MailFolder(account.id, "INBOX", "INBOX").apply { role = MailFolderRole.INBOX }
		every { folders.findByAccountIdAndRole(account.id, MailFolderRole.INBOX) } returns inbox
		every { folders.findById(inbox.id) } returns Optional.of(inbox)
		return inbox
	}

	private class FictitiousError : Error("fictitious")

	/** Runs every task on the calling thread right away. */
	private class DirectExecutor : AbstractExecutorService() {
		private var down = false

		override fun execute(command: Runnable) = command.run()

		override fun shutdown() {
			down = true
		}

		override fun shutdownNow(): List<Runnable> = emptyList<Runnable>().also { down = true }

		override fun isShutdown() = down

		override fun isTerminated() = down

		override fun awaitTermination(
			timeout: Long,
			unit: TimeUnit,
		) = true
	}

	/** Runs tasks only when the test says so; rejects them after shutdown. */
	private class ManualExecutor : AbstractExecutorService() {
		val tasks = ArrayDeque<Runnable>()
		var rejected = 0
		private var down = false

		override fun execute(command: Runnable) {
			if (down) {
				rejected++
				throw RejectedExecutionException("shut down")
			}
			tasks += command
		}

		fun runAll() {
			while (tasks.isNotEmpty()) tasks.removeFirst().run()
		}

		override fun shutdown() {
			down = true
		}

		override fun shutdownNow(): List<Runnable> = emptyList<Runnable>().also { down = true }

		override fun isShutdown() = down

		override fun isTerminated() = down

		override fun awaitTermination(
			timeout: Long,
			unit: TimeUnit,
		) = true
	}
}
