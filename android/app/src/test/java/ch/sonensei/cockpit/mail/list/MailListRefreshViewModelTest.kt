package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.gtd.data.ChangeSignal
import ch.sonensei.cockpit.gtd.data.MailRefreshTriggers
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * Pull-to-refresh and the automatic check of stale mailboxes (and-mail-refresh): the sync call per mailbox type, the
 * refresh indicator, the reload after a finished check, a check still running (202), failures with the server's reason
 * (per account for "All inboxes"), offline, and one background check per opening of a stale mailbox.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MailListRefreshViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = mockk<MailRepository>()
    private val signals = MutableSharedFlow<ChangeSignal>(extraBufferCapacity = 64)

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val now = Instant.parse("2026-10-21T08:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val fresh = now.minusSeconds(10)
    private val old = now.minusSeconds(3_600)

    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")

    private fun inboxFolder(syncedAt: Instant?) =
        MailFolder(id(90), work.id, "INBOX", "INBOX", FolderRole.INBOX, 0, lastSyncedAt = syncedAt)

    private fun projectsFolder(syncedAt: Instant?) = MailFolder(id(92), work.id, "Projects", "Projects", null, 0, lastSyncedAt = syncedAt)

    private fun homeInboxFolder(syncedAt: Instant?) =
        MailFolder(id(95), home.id, "INBOX", "INBOX", FolderRole.INBOX, 0, lastSyncedAt = syncedAt)

    private val inbox = Mailbox.Folder(work.id, id(90))
    private val projects = Mailbox.Folder(work.id, id(92))

    private fun mail(n: Int) = MailSummary(id(n), work.id, "Anna Example", "Subject $n", "", Instant.EPOCH, false, false, false)

    private fun page(vararg ns: Int) = MailResult.Ok(MailPage(ns.map(::mail), null))

    /** The accounts as the server lists them, every folder checked at [syncedAt]. */
    private fun accountsSyncedAt(
        syncedAt: Instant?,
        homeSyncedAt: Instant? = syncedAt,
    ) = coEvery { repo.accounts() } returns
        MailResult.Ok(
            listOf(
                MailAccountFolders(work, listOf(inboxFolder(syncedAt), projectsFolder(syncedAt))),
                MailAccountFolders(home, listOf(homeInboxFolder(homeSyncedAt))),
            ),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        accountsSyncedAt(fresh)
        coEvery { repo.messages(Mailbox.Unified, null) } returns page(1, 2)
        coEvery { repo.messages(inbox, null) } returns page(1)
        coEvery { repo.messages(projects, null) } returns page(20)
        coEvery { repo.sync(any()) } returns MailResult.Ok(MailSync(true))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The list as `MailRoute` shows it: collecting the stale check (and, if asked, the mail changes), then loaded. */
    private fun TestScope.shown(
        mailbox: Mailbox = Mailbox.Unified,
        followChanges: Boolean = false,
    ): MailListViewModel {
        val vm = MailListViewModel(repo, MailRefreshTriggers(signals, QUIET_MS))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.checkStaleOnOpen(clock) }
        if (followChanges) backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.followMailChanges() }
        if (mailbox == Mailbox.Unified) vm.refresh() else vm.select(mailbox)
        advanceUntilIdle()
        return vm
    }

    private fun MailListViewModel.ids() = uiState.value.messages.map { it.id }

    // ---- Pull-to-refresh ----

    @Test
    fun `refreshing a folder syncs that folder, shows the indicator meanwhile, then reloads the first page`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            val synced = CompletableDeferred<MailResult<MailSync>>()
            coEvery { repo.sync(inbox) } coAnswers { synced.await() }
            coEvery { repo.messages(inbox, null) } returns page(7, 1)

            vm.pullRefresh()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.refreshing)
            assertEquals("the cached list stays meanwhile", listOf(id(1)), vm.ids())
            assertFalse("no full-screen loading for a refresh", vm.uiState.value.loading)

            synced.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()

            assertEquals(listOf(id(7), id(1)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
            assertNull(vm.uiState.value.message)
            coVerify(exactly = 1) { repo.sync(inbox) }
            coVerify(exactly = 0) { repo.sync(Mailbox.Unified) }
        }

    @Test
    fun `refreshing All inboxes syncs the Inboxes of all accounts`() =
        runTest(dispatcher) {
            val vm = shown()
            coEvery { repo.messages(Mailbox.Unified, null) } returns page(3, 1, 2)

            vm.pullRefresh()
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(Mailbox.Unified) }
            coVerify(exactly = 0) { repo.sync(ofType<Mailbox.Folder>()) }
            assertEquals(listOf(id(3), id(1), id(2)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `the indicator stays until the reloaded first page is shown`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            val reloaded = CompletableDeferred<MailResult<MailPage>>()
            coEvery { repo.messages(inbox, null) } coAnswers { reloaded.await() }

            vm.pullRefresh()
            advanceUntilIdle()
            assertTrue("the check ended, the reload still runs", vm.uiState.value.refreshing)

            reloaded.complete(page(8, 1))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.refreshing)
            assertEquals(listOf(id(8), id(1)), vm.ids())
        }

    @Test
    fun `a check still running (202) ends the indicator without a reload, the change event reloads later`() =
        runTest(dispatcher) {
            val vm = shown(inbox, followChanges = true)
            coEvery { repo.sync(inbox) } returns MailResult.Ok(MailSync(finished = false))
            coEvery { repo.messages(inbox, null) } returns page(9, 1)

            vm.pullRefresh()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.refreshing)
            assertEquals("no reload yet", listOf(id(1)), vm.ids())
            assertNull(vm.uiState.value.message)
            coVerify(exactly = 1) { repo.messages(inbox, null) }

            // The background check ends and changed the folder: the server's change event reloads the list.
            signals.tryEmit(ChangeSignal.Changed("EMAIL"))
            advanceTimeBy(QUIET_MS + 1)
            advanceUntilIdle()
            assertEquals(listOf(id(9), id(1)), vm.ids())
            coVerify(exactly = 1) { repo.sync(inbox) }
        }

    @Test
    fun `a refresh while one runs is ignored`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            val synced = CompletableDeferred<MailResult<MailSync>>()
            coEvery { repo.sync(inbox) } coAnswers { synced.await() }

            vm.pullRefresh()
            advanceUntilIdle()
            vm.pullRefresh()
            advanceUntilIdle()
            synced.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(inbox) }
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `there is no refresh while search results are shown`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            vm.openSearch()

            vm.pullRefresh()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.refreshing)
            coVerify(exactly = 0) { repo.sync(any()) }
        }

    @Test
    fun `leaving the mailbox while it refreshes ends the indicator and drops the answer`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            val synced = CompletableDeferred<MailResult<MailSync>>()
            coEvery { repo.sync(inbox) } coAnswers { synced.await() }

            vm.pullRefresh()
            advanceUntilIdle()
            vm.select(projects)
            advanceUntilIdle()
            synced.complete(MailResult.Ok(MailSync(false, listOf(MailSyncFailure(work.id, "AUTH_FAILED")))))
            advanceUntilIdle()

            assertEquals(projects, vm.uiState.value.mailbox)
            assertEquals(listOf(id(20)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
            assertNull(vm.uiState.value.message)
            assertEquals(emptyList<MailSyncFailure>(), vm.uiState.value.syncFailures)
        }

    // ---- Failures ----

    @Test
    fun `a folder whose mail server failed shows the server's reason and keeps the list without a reload`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            val failure = MailSyncFailure(work.id, "AUTH_FAILED")
            coEvery { repo.sync(inbox) } returns MailResult.Ok(MailSync(true, listOf(failure)))

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.SYNC_FAILED, vm.uiState.value.message)
            assertEquals(listOf(failure), vm.uiState.value.syncFailures)
            assertEquals(listOf(id(1)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
            coVerify(exactly = 1) { repo.messages(inbox, null) }
        }

    @Test
    fun `All inboxes with some failed accounts names them and still reloads the others' mail`() =
        runTest(dispatcher) {
            val vm = shown()
            val failure = MailSyncFailure(home.id, "CONNECT_FAILED")
            coEvery { repo.sync(Mailbox.Unified) } returns MailResult.Ok(MailSync(true, listOf(failure)))
            coEvery { repo.messages(Mailbox.Unified, null) } returns page(5, 1, 2)

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.SYNC_FAILED, vm.uiState.value.message)
            assertEquals(listOf(failure), vm.uiState.value.syncFailures)
            assertEquals(listOf(id(5), id(1), id(2)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `All inboxes whose accounts all failed keeps the list without a reload`() =
        runTest(dispatcher) {
            val vm = shown()
            val failures = listOf(MailSyncFailure(work.id, "AUTH_FAILED"), MailSyncFailure(home.id, "CONNECT_FAILED"))
            coEvery { repo.sync(Mailbox.Unified) } returns MailResult.Ok(MailSync(true, failures))

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.SYNC_FAILED, vm.uiState.value.message)
            assertEquals(failures, vm.uiState.value.syncFailures)
            assertEquals(listOf(id(1), id(2)), vm.ids())
            coVerify(exactly = 1) { repo.messages(Mailbox.Unified, null) }
        }

    @Test
    fun `offline ends the refresh with the offline message and keeps the list`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            coEvery { repo.sync(inbox) } returns MailResult.Offline

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.OFFLINE, vm.uiState.value.message)
            assertEquals(emptyList<MailSyncFailure>(), vm.uiState.value.syncFailures)
            assertEquals(listOf(id(1)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
            coVerify(exactly = 1) { repo.messages(inbox, null) }
        }

    @Test
    fun `a refused sync ends the refresh with the failure message and keeps the list`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            coEvery { repo.sync(inbox) } returns MailResult.Failed(404)

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.FAILED, vm.uiState.value.message)
            assertEquals(listOf(id(1)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `a successful refresh clears the last sync failure and the offline message`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            coEvery { repo.sync(inbox) } returnsMany
                listOf(
                    MailResult.Ok(MailSync(true, listOf(MailSyncFailure(work.id, "AUTH_FAILED")))),
                    MailResult.Ok(MailSync(true)),
                    MailResult.Offline,
                    MailResult.Ok(MailSync(false)),
                )

            vm.pullRefresh()
            advanceUntilIdle()
            assertEquals(MailListMessage.SYNC_FAILED, vm.uiState.value.message)

            vm.pullRefresh()
            advanceUntilIdle()
            assertNull(vm.uiState.value.message)
            assertEquals(emptyList<MailSyncFailure>(), vm.uiState.value.syncFailures)

            vm.pullRefresh()
            advanceUntilIdle()
            assertEquals(MailListMessage.OFFLINE, vm.uiState.value.message)

            vm.pullRefresh()
            advanceUntilIdle()
            assertNull("a 202 means the server is reachable again", vm.uiState.value.message)
        }

    @Test
    fun `a successful refresh keeps the message of an unrelated action`() =
        runTest(dispatcher) {
            coEvery { repo.actAll(any(), any(), any()) } returns MailResult.Failed(403)
            val vm = shown(inbox)
            vm.act(id(1), MailListAction.DELETE)
            advanceUntilIdle()
            val actionMessage = vm.uiState.value.message
            assertTrue(actionMessage != null && actionMessage != MailListMessage.SYNC_FAILED)

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(actionMessage, vm.uiState.value.message)
        }

    // ---- The automatic check of stale mailboxes ----

    @Test
    fun `opening a folder checked over 60 s ago checks it in the background while the cached mail shows`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            val synced = CompletableDeferred<MailResult<MailSync>>()
            coEvery { repo.sync(inbox) } coAnswers { synced.await() }
            val vm = shown(inbox)

            coVerify(exactly = 1) { repo.sync(inbox) }
            assertEquals("the cached mail shows", listOf(id(1)), vm.ids())
            assertFalse("no indicator for the background check", vm.uiState.value.refreshing)
            assertFalse(vm.uiState.value.loading)

            coEvery { repo.messages(inbox, null) } returns page(6, 1)
            synced.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()
            assertEquals("a finished check reloads the list", listOf(id(6), id(1)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `opening a folder checked within 60 s does not check it`() =
        runTest(dispatcher) {
            accountsSyncedAt(now.minusSeconds(59))
            shown(inbox)
            coVerify(exactly = 0) { repo.sync(any()) }
        }

    @Test
    fun `opening a folder whose check time is unknown (older server) checks it`() =
        runTest(dispatcher) {
            accountsSyncedAt(null)
            shown(projects)
            coVerify(exactly = 1) { repo.sync(projects) }
        }

    @Test
    fun `opening All inboxes checks all Inboxes when any account's Inbox is stale`() =
        runTest(dispatcher) {
            accountsSyncedAt(fresh, homeSyncedAt = old)
            shown()
            coVerify(exactly = 1) { repo.sync(Mailbox.Unified) }
        }

    @Test
    fun `All inboxes with every Inbox fresh is not checked`() =
        runTest(dispatcher) {
            accountsSyncedAt(fresh)
            shown()
            coVerify(exactly = 0) { repo.sync(any()) }
        }

    @Test
    fun `each opening is checked once, reloads after the check or a change event are not openings`() =
        runTest(dispatcher) {
            // The server keeps answering with the old check time, so every reload would look stale again.
            accountsSyncedAt(old)
            val vm = shown(inbox, followChanges = true)
            coVerify(exactly = 1) { repo.sync(inbox) }
            coVerify(exactly = 2) { repo.messages(inbox, null) }

            signals.tryEmit(ChangeSignal.Changed("EMAIL"))
            advanceTimeBy(QUIET_MS + 1)
            advanceUntilIdle()
            coVerify(exactly = 3) { repo.messages(inbox, null) }
            coVerify(exactly = 1) { repo.sync(inbox) }

            // Opening it again is a new opening.
            vm.select(projects)
            advanceUntilIdle()
            vm.select(inbox)
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.sync(projects) }
            coVerify(exactly = 2) { repo.sync(inbox) }
        }

    @Test
    fun `selecting the mailbox already shown is not a new opening`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            val vm = shown(inbox)
            vm.select(inbox)
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.sync(inbox) }
        }

    @Test
    fun `the screen collecting again (app back in the foreground) does not check the same opening again`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            val vm = MailListViewModel(repo)
            val first = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.checkStaleOnOpen(clock) }
            vm.select(inbox)
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.sync(inbox) }

            first.cancel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.checkStaleOnOpen(clock) }
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(inbox) }
        }

    @Test
    fun `an opening while the screen did not collect is checked once it collects again`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            val vm = MailListViewModel(repo)
            vm.select(inbox)
            advanceUntilIdle()
            coVerify(exactly = 0) { repo.sync(any()) }

            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.checkStaleOnOpen(clock) }
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(inbox) }
        }

    @Test
    fun `no automatic check while search results are shown`() =
        runTest(dispatcher) {
            val vm = shown(inbox)
            accountsSyncedAt(old)
            vm.openSearch()

            // Reloading the mailbox behind the search is an opening, but the search is shown.
            vm.refresh()
            advanceUntilIdle()

            coVerify(exactly = 0) { repo.sync(any()) }
        }

    @Test
    fun `a failed background check is silent and keeps the list`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            coEvery { repo.sync(inbox) } returns MailResult.Ok(MailSync(true, listOf(MailSyncFailure(work.id, "AUTH_FAILED"))))
            coEvery { repo.sync(projects) } returns MailResult.Offline
            coEvery { repo.sync(Mailbox.Unified) } returns MailResult.Failed(403)

            val vm = shown(inbox)
            assertNull(vm.uiState.value.message)
            assertEquals(emptyList<MailSyncFailure>(), vm.uiState.value.syncFailures)
            assertEquals(listOf(id(1)), vm.ids())

            vm.select(projects)
            advanceUntilIdle()
            assertNull(vm.uiState.value.message)
            assertEquals(listOf(id(20)), vm.ids())

            vm.select(Mailbox.Unified)
            advanceUntilIdle()
            assertNull(vm.uiState.value.message)
            assertEquals(listOf(id(1), id(2)), vm.ids())
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun `a check still running in the background (202) does not reload`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            coEvery { repo.sync(inbox) } returns MailResult.Ok(MailSync(false))
            shown(inbox)
            coVerify(exactly = 1) { repo.sync(inbox) }
            coVerify(exactly = 1) { repo.messages(inbox, null) }
        }

    @Test
    fun `a pull-to-refresh during the background check takes over and shows its result`() =
        runTest(dispatcher) {
            accountsSyncedAt(old)
            val background = CompletableDeferred<MailResult<MailSync>>()
            coEvery { repo.sync(inbox) } coAnswers { background.await() } andThen MailResult.Offline
            val vm = shown(inbox)

            vm.pullRefresh()
            advanceUntilIdle()

            assertEquals(MailListMessage.OFFLINE, vm.uiState.value.message)
            assertFalse(vm.uiState.value.refreshing)
            coVerify(exactly = 2) { repo.sync(inbox) }
        }

    private companion object {
        const val QUIET_MS = 1_000L
    }
}
