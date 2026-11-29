package ch.sonensei.cockpit.mail.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Pull-to-refresh on the list (and-mail-refresh): the gesture, the "Refresh" accessibility action for TalkBack, the
 * refresh indicator, and the line saying why the check failed (per account in "All inboxes") with its retry.
 */
@RunWith(AndroidJUnit4::class)
class MailListRefreshScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val clock = Clock.fixed(Instant.parse("2026-10-21T08:00:00Z"), ZoneId.of("Europe/Zurich"))
    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")
    private val workInbox = MailFolder(id(90), work.id, "INBOX", "INBOX", FolderRole.INBOX, 0)
    private val homeInbox = MailFolder(id(95), home.id, "INBOX", "INBOX", FolderRole.INBOX, 0)
    private val accounts = listOf(MailAccountFolders(work, listOf(workInbox)), MailAccountFolders(home, listOf(homeInbox)))

    private fun mail(n: Int) =
        MailSummary(id(n), work.id, "Anna Example", "Subject $n", "Snippet $n", Instant.parse("2026-10-21T07:00:00Z"), true, false, false)

    private val calls = mutableListOf<String>()

    private fun show(state: MailListUiState) =
        composeRule.setContent {
            CockpitTheme {
                MailListContent(
                    state,
                    MailListCallbacks(
                        retry = { calls += "retry" },
                        refresh = { calls += "refresh" },
                    ),
                    clock = clock,
                )
            }
        }

    private fun refreshActions() =
        composeRule
            .onNodeWithTag(MailListTags.REFRESH)
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]

    private fun spinners() =
        composeRule
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate))
            .fetchSemanticsNodes()
            .size

    @Test
    fun `TalkBack reaches Refresh as an accessibility action of the list`() {
        show(MailListUiState(accounts = accounts, messages = listOf(mail(1)), loaded = true))

        val actions = refreshActions()
        assertEquals(listOf("Refresh"), actions.map { it.label })
        actions.single().action()
        assertEquals(listOf("refresh"), calls)
    }

    @Test
    fun `an empty mailbox can be refreshed too`() {
        show(MailListUiState(mailbox = Mailbox.Folder(work.id, workInbox.id), accounts = accounts, loaded = true))

        refreshActions().single().action()
        assertEquals(listOf("refresh"), calls)
    }

    @Test
    fun `pulling the list down refreshes it`() {
        show(MailListUiState(accounts = accounts, messages = listOf(mail(1), mail(2)), loaded = true))

        composeRule.onNodeWithTag(MailListTags.REFRESH).performTouchInput { swipeDown(startY = top + 10f, endY = bottom) }
        composeRule.waitForIdle()

        assertEquals(listOf("refresh"), calls)
    }

    @Test
    fun `the refresh indicator shows while refreshing only`() {
        var state by mutableStateOf(MailListUiState(accounts = accounts, messages = listOf(mail(1)), loaded = true))
        composeRule.setContent { CockpitTheme { MailListContent(state, MailListCallbacks(), clock = clock) } }
        assertEquals(0, spinners())

        state = state.copy(refreshing = true)
        composeRule.waitForIdle()
        assertEquals(1, spinners())

        state = state.copy(refreshing = false)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        assertEquals(0, spinners())
    }

    @Test
    fun `a failed check of All inboxes names the failed accounts, and retry refreshes again`() {
        show(
            MailListUiState(
                accounts = accounts,
                messages = listOf(mail(1)),
                loaded = true,
                message = MailListMessage.SYNC_FAILED,
                syncFailures = listOf(MailSyncFailure(work.id, "AUTH_FAILED"), MailSyncFailure(home.id, "CONNECT_FAILED")),
            ),
        )

        composeRule
            .onNodeWithTag(MailListTags.SYNC_FAILURES)
            .assertTextEquals("Could not check the mail server: me@example.org: AUTH_FAILED; me@example.net: CONNECT_FAILED")
        // The cached list stays.
        composeRule.onNodeWithTag(MailListTags.row(id(1))).fetchSemanticsNode()

        composeRule.onNodeWithTag(MailListTags.RETRY).performClick()
        assertEquals(listOf("refresh"), calls)
    }

    @Test
    fun `a failed check of a folder gives the server's reason without the account`() {
        show(
            MailListUiState(
                mailbox = Mailbox.Folder(work.id, workInbox.id),
                accounts = accounts,
                messages = listOf(mail(1)),
                loaded = true,
                message = MailListMessage.SYNC_FAILED,
                syncFailures = listOf(MailSyncFailure(work.id, "POOL_EXHAUSTED")),
            ),
        )

        composeRule.onNodeWithTag(MailListTags.SYNC_FAILURES).assertTextEquals("Could not check the mail server: POOL_EXHAUSTED")
    }

    @Test
    fun `a failure without a reason or a known account still says the check failed`() {
        show(
            MailListUiState(
                accounts = accounts,
                messages = listOf(mail(1)),
                loaded = true,
                message = MailListMessage.SYNC_FAILED,
                syncFailures = listOf(MailSyncFailure(work.id, null), MailSyncFailure(id(99), "SYNC_FAILED")),
            ),
        )

        composeRule
            .onNodeWithTag(MailListTags.SYNC_FAILURES)
            .assertTextEquals("Could not check the mail server: me@example.org: unknown reason; SYNC_FAILED")
    }

    @Test
    fun `offline after a refresh shows the existing offline message`() {
        show(MailListUiState(accounts = accounts, messages = listOf(mail(1)), loaded = true, message = MailListMessage.OFFLINE))

        composeRule.onNodeWithTag(MailListTags.MESSAGE).assertExists()
        composeRule.onAllNodesWithTag(MailListTags.SYNC_FAILURES).assertCountEquals(0)
    }
}
