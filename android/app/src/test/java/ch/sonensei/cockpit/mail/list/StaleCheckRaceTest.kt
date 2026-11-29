package ch.sonensei.cockpit.mail.list

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * Overlapping checks against the mail server (and-mail-refresh, code review CR-1 and CR-2): a mailbox opened while the
 * check of the mailbox shown before still waits for the mail server (the server waits up to 15 s) is checked too and
 * has its own indicator, and a reload after a finished check never leaves a manual load's loading bar on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StaleCheckRaceTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = mockk<MailRepository>()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val now = Instant.parse("2026-10-21T08:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val old = now.minusSeconds(3_600)

    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val inboxFolder = MailFolder(id(90), work.id, "INBOX", "INBOX", FolderRole.INBOX, 0, lastSyncedAt = old)
    private val projectsFolder = MailFolder(id(92), work.id, "Projects", "Projects", null, 0, lastSyncedAt = old)
    private val inbox = Mailbox.Folder(work.id, inboxFolder.id)
    private val projects = Mailbox.Folder(work.id, projectsFolder.id)

    private fun mail(n: Int) = MailSummary(id(n), work.id, "Anna Example", "Subject $n", "", Instant.EPOCH, false, false, false)

    private val inboxCheck = CompletableDeferred<MailResult<MailSync>>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repo.accounts() } returns MailResult.Ok(listOf(MailAccountFolders(work, listOf(inboxFolder, projectsFolder))))
        coEvery { repo.messages(inbox, null) } returns MailResult.Ok(MailPage(listOf(mail(1)), null))
        coEvery { repo.messages(projects, null) } returns MailResult.Ok(MailPage(listOf(mail(20)), null))
        coEvery { repo.sync(inbox) } coAnswers { inboxCheck.await() }
        coEvery { repo.sync(projects) } returns MailResult.Ok(MailSync(true))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.shownInbox(): MailListViewModel {
        val vm = MailListViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.checkStaleOnOpen(clock) }
        vm.select(inbox)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `a stale folder opened while the previous folder's background check runs is checked too`() =
        runTest(dispatcher) {
            val vm = shownInbox()
            coVerify(exactly = 1) { repo.sync(inbox) }

            vm.select(projects)
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(projects) }
            inboxCheck.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()
        }

    @Test
    fun `a stale folder opened while a pull-to-refresh of the previous folder runs is checked too`() =
        runTest(dispatcher) {
            val vm = shownInbox()
            // The background check of the Inbox is taken over by "Refresh", which waits for the mail server.
            vm.pullRefresh()
            advanceUntilIdle()

            vm.select(projects)
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.sync(projects) }
            inboxCheck.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()
        }

    @Test
    fun `the folder opened while the previous one refreshes shows no indicator and can be refreshed`() =
        runTest(dispatcher) {
            val vm = shownInbox()
            vm.pullRefresh()
            advanceUntilIdle()

            vm.select(projects)
            advanceUntilIdle()
            assertFalse("the indicator belongs to the Inbox's check", vm.uiState.value.refreshing)

            vm.pullRefresh()
            advanceUntilIdle()
            coVerify(atLeast = 1) { repo.sync(projects) }
            inboxCheck.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()
        }

    @Test
    fun `a manual reload running when a refresh finishes still ends its loading bar`() =
        runTest(dispatcher) {
            val retried = CompletableDeferred<MailResult<MailPage>>()
            var calls = 0
            coEvery { repo.messages(inbox, null) } coAnswers {
                when (++calls) {
                    1 -> MailResult.Ok(MailPage(listOf(mail(1)), null))
                    2 -> retried.await()
                    else -> MailResult.Offline
                }
            }
            val vm = shownInbox()
            vm.pullRefresh()
            advanceUntilIdle()

            // Retry (or the reload on returning to the app) starts a manual load while the check runs.
            vm.refresh()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.loading)

            // The check finishes; its reload finds the server gone.
            inboxCheck.complete(MailResult.Ok(MailSync(true)))
            advanceUntilIdle()

            assertFalse("every load ends its loading bar", vm.uiState.value.loading)
            assertFalse(vm.uiState.value.refreshing)
            assertEquals(
                listOf(id(1)),
                vm.uiState.value.messages
                    .map { it.id },
            )
        }
}
