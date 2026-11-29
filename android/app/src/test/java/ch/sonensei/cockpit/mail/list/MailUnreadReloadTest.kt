package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.gtd.data.ChangeSignal
import ch.sonensei.cockpit.gtd.data.MailRefreshTriggers
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.UUID

/**
 * The unread counts follow without leaving the screen: the folders are reloaded after list actions, after the read view
 * marked or removed a mail, and on mail change events (one reload per burst).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MailUnreadReloadTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = mockk<MailRepository>()
    private val signals = MutableSharedFlow<ChangeSignal>(extraBufferCapacity = 64)

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val account = MailAccount(id(80), "Ann Example", "me@example.org")
    private val archive = MailFolder(id(91), account.id, "Archive", "Archive", FolderRole.ARCHIVE, 0)

    private fun inbox(unread: Int) = MailFolder(id(90), account.id, "INBOX", "INBOX", FolderRole.INBOX, 0, unreadCount = unread)

    private fun folders(unread: Int) = MailResult.Ok(listOf(MailAccountFolders(account, listOf(inbox(unread), archive))))

    private fun mail(n: Int) =
        MailSummary(id(n), account.id, "Bea Sample", "Subject $n", "", Instant.EPOCH, false, false, false, archive.id)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repo.accounts() } returnsMany listOf(folders(3), folders(2), folders(1), folders(0))
        coEvery { repo.messages(Mailbox.Unified, null) } returns MailResult.Ok(MailPage(listOf(mail(1), mail(2)), null))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.shown(): MailListViewModel {
        val vm = MailListViewModel(repo, MailRefreshTriggers(signals, QUIET_MS))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.followMailChanges() }
        vm.refresh()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.shownUnread)
        return vm
    }

    private fun MailListViewModel.unread() = uiState.value.shownUnread

    @Test
    fun `a swipe action the server did reloads the folders and shows the new count`() =
        runTest(dispatcher) {
            coEvery { repo.actAll(listOf(id(1)), MailListAction.ARCHIVE, null) } returns MailResult.Ok(setOf(id(1)))
            val vm = shown()

            vm.act(id(1), MailListAction.ARCHIVE)
            advanceUntilIdle()

            coVerify(exactly = 2) { repo.accounts() }
            assertEquals(2, vm.unread())
        }

    @Test
    fun `marking the selection read reloads the folders`() =
        runTest(dispatcher) {
            coEvery { repo.actAll(listOf(id(1), id(2)), MailListAction.READ, null) } returns MailResult.Ok(setOf(id(1), id(2)))
            val vm = shown()
            vm.toggleSelection(id(1))
            vm.toggleSelection(id(2))

            vm.actOnSelection(MailListAction.READ)
            advanceUntilIdle()

            coVerify(exactly = 2) { repo.accounts() }
            assertEquals(2, vm.unread())
        }

    @Test
    fun `moving, deleting and spam each reload the folders`() =
        runTest(dispatcher) {
            val target = MailFolder(id(97), account.id, "Projects", "Projects", null, 0)
            coEvery { repo.accounts() } returnsMany
                listOf(
                    MailResult.Ok(listOf(MailAccountFolders(account, listOf(inbox(3), archive, target)))),
                    folders(2),
                    folders(1),
                    folders(0),
                )
            coEvery { repo.messages(Mailbox.Unified, null) } returns MailResult.Ok(MailPage(listOf(mail(1), mail(2), mail(3)), null))
            coEvery { repo.actAll(any(), any(), any()) } answers { MailResult.Ok(firstArg<List<UUID>>().toSet()) }
            val vm = shown()

            vm.toggleSelection(id(1))
            vm.moveSelection(target)
            advanceUntilIdle()
            vm.act(id(2), MailListAction.DELETE)
            advanceUntilIdle()
            vm.toggleSelection(id(3))
            vm.actOnSelection(MailListAction.SPAM)
            advanceUntilIdle()

            coVerify(exactly = 4) { repo.accounts() }
            assertEquals(0, vm.unread())
        }

    @Test
    fun `an action the server refused does not reload the folders`() =
        runTest(dispatcher) {
            coEvery { repo.actAll(listOf(id(1)), MailListAction.ARCHIVE, null) } returns MailResult.Failed(500)
            val vm = shown()

            vm.act(id(1), MailListAction.ARCHIVE)
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.accounts() }
            assertEquals(3, vm.unread())
        }

    @Test
    fun `undoing a mark read reloads the folders again`() =
        runTest(dispatcher) {
            coEvery { repo.actAll(listOf(id(1)), MailListAction.READ, null) } returns MailResult.Ok(setOf(id(1)))
            coEvery { repo.actAll(listOf(id(1)), MailListAction.UNREAD, null) } returns MailResult.Ok(setOf(id(1)))
            val vm = shown()
            vm.toggleSelection(id(1))
            vm.actOnSelection(MailListAction.READ)
            advanceUntilIdle()

            vm.undo(checkNotNull(vm.uiState.value.undo))
            advanceUntilIdle()

            coVerify(exactly = 3) { repo.accounts() }
            assertEquals(1, vm.unread())
        }

    @Test
    fun `the read view opening, marking or removing a mail reloads the folders each time`() =
        runTest(dispatcher) {
            val vm = shown()

            vm.markSeen(id(1))
            advanceUntilIdle()
            assertEquals(2, vm.unread())

            vm.marked(id(1), MailListAction.UNREAD)
            advanceUntilIdle()
            assertEquals(1, vm.unread())

            vm.removed(id(2))
            advanceUntilIdle()
            assertEquals(0, vm.unread())
            coVerify(exactly = 4) { repo.accounts() }
        }

    @Test
    fun `a removing action reported by the read view as marked does not reload`() =
        runTest(dispatcher) {
            val vm = shown()

            vm.marked(id(1), MailListAction.ARCHIVE)
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.accounts() }
        }

    @Test
    fun `a mail change event reloads the folders and shows the new count`() =
        runTest(dispatcher) {
            val vm = shown()

            signals.tryEmit(ChangeSignal.Changed("EMAIL"))
            advanceTimeBy(QUIET_MS + 1)
            advanceUntilIdle()

            coVerify(exactly = 2) { repo.accounts() }
            assertEquals(2, vm.unread())
        }

    @Test
    fun `a burst of mail change events reloads the folders once`() =
        runTest(dispatcher) {
            val vm = shown()

            repeat(10) {
                signals.tryEmit(ChangeSignal.Changed(if (it % 2 == 0) "EMAIL" else "MAIL_FOLDER"))
                advanceTimeBy(100)
            }
            advanceTimeBy(QUIET_MS + 1)
            advanceUntilIdle()

            coVerify(exactly = 2) { repo.accounts() }
            assertEquals(2, vm.unread())
        }

    @Test
    fun `a failed folder reload keeps the counts shown`() =
        runTest(dispatcher) {
            coEvery { repo.accounts() } returnsMany listOf(folders(3), MailResult.Offline)
            val vm = shown()

            vm.markSeen(id(1))
            advanceUntilIdle()

            assertEquals(3, vm.unread())
        }

    private companion object {
        const val QUIET_MS = 1_000L
    }
}
