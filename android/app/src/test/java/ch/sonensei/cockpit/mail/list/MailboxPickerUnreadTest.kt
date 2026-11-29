package ch.sonensei.cockpit.mail.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The mailbox picker shows unread badges: on folders, account labels, "All inboxes" and the top-bar button. */
@RunWith(AndroidJUnit4::class)
class MailboxPickerUnreadTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")
    private val workInbox = MailFolder(id(90), work.id, "INBOX", "INBOX", FolderRole.INBOX, 0, unreadCount = 3)
    private val sent = MailFolder(id(91), work.id, "Sent", "Sent", FolderRole.SENT, 0, unreadCount = 4)
    private val drafts = MailFolder(id(92), work.id, "Drafts", "Drafts", FolderRole.DRAFTS, 0, unreadCount = 5)
    private val trash = MailFolder(id(93), work.id, "Trash", "Trash", FolderRole.TRASH, 0, unreadCount = 6)
    private val projects = MailFolder(id(94), work.id, "Projects", "Projects", null, 0, unreadCount = 1500)
    private val quiet = MailFolder(id(95), work.id, "Quiet", "Quiet", null, 0, unreadCount = 0)
    private val homeInbox = MailFolder(id(96), home.id, "INBOX", "INBOX", FolderRole.INBOX, 0, unreadCount = 0)
    private val accounts =
        listOf(
            MailAccountFolders(work, listOf(workInbox, sent, drafts, trash, projects, quiet)),
            MailAccountFolders(home, listOf(homeInbox)),
        )

    private fun show(state: MailListUiState) {
        composeRule.setContent { CockpitTheme { MailListContent(state, MailListCallbacks()) } }
    }

    private fun openPicker() {
        composeRule.onNodeWithTag(MailListTags.MAILBOX).performClick()
        composeRule.waitForIdle()
    }

    private fun badge(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    /**
     * The top-bar badge is shown without a description of its own: the button already announces the count, so
     * TalkBack reads it once.
     */
    private fun assertShownBadge(description: String) {
        badge(MailListTags.UNREAD_SHOWN)
            .assertExists()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        composeRule
            .onNodeWithTag(MailListTags.MAILBOX)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Choose mailbox: $description")))
    }

    private fun fontWeightOf(text: String): FontWeight? {
        val node = composeRule.onNode(hasText(text), useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results
            .single()
            .layoutInput.style.fontWeight
    }

    @Test
    fun `folders with unread mail show a described badge and a bold name, Sent, Drafts, Trash and empty ones none`() {
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, workInbox.id), loaded = true))
        openPicker()

        badge(MailListTags.unread(workInbox.id)).assertContentDescriptionEquals("Inbox, 3 unread")
        badge(MailListTags.unread(projects.id)).assertContentDescriptionEquals("Projects, 1500 unread")
        listOf(sent, drafts, trash, quiet).forEach {
            composeRule.onNodeWithTag(MailListTags.folder(it.id)).assertExists()
            badge(MailListTags.unread(it.id)).assertDoesNotExist()
        }
        assertEquals(FontWeight.Bold, fontWeightOf("Projects"))
        assertEquals(FontWeight.Normal, fontWeightOf("Quiet"))
        assertEquals(FontWeight.Normal, fontWeightOf("Sent"))
    }

    @Test
    fun `each account label shows its Inbox count and All inboxes the sum`() {
        // A folder of the other account is shown, so "All inboxes" is only in the dropdown.
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(home.id, homeInbox.id), loaded = true))
        openPicker()

        badge(MailListTags.unread(work.id)).assertContentDescriptionEquals("me@example.org, 3 unread")
        badge(MailListTags.unread(home.id)).assertDoesNotExist()
        badge(MailListTags.UNREAD_UNIFIED).assertContentDescriptionEquals("All inboxes, 3 unread")
        assertEquals(FontWeight.Bold, fontWeightOf("All inboxes"))
    }

    @Test
    fun `the top-bar button shows the count of the shown folder`() {
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, workInbox.id), loaded = true))

        assertShownBadge("Inbox, 3 unread")
    }

    @Test
    fun `the top-bar button shows the All inboxes sum`() {
        val more = accounts.map { a -> if (a.account == home) a.copy(folders = listOf(homeInbox.copy(unreadCount = 2))) else a }
        show(MailListUiState(accounts = more, loaded = true))

        assertShownBadge("All inboxes, 5 unread")
    }

    @Test
    fun `the top-bar button shows no badge in Sent or without unread mail`() {
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, sent.id), loaded = true))

        badge(MailListTags.UNREAD_SHOWN).assertDoesNotExist()
        composeRule
            .onNodeWithTag(MailListTags.MAILBOX)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Choose mailbox: Sent")))
    }

    @Test
    fun `without any unread mail no badge is shown anywhere`() {
        val none = accounts.map { a -> a.copy(folders = a.folders.map { it.copy(unreadCount = 0) }) }
        show(MailListUiState(accounts = none, mailbox = Mailbox.Folder(work.id, workInbox.id), loaded = true))
        badge(MailListTags.UNREAD_SHOWN).assertDoesNotExist()
        openPicker()

        badge(MailListTags.UNREAD_UNIFIED).assertDoesNotExist()
        badge(MailListTags.unread(work.id)).assertDoesNotExist()
        badge(MailListTags.unread(workInbox.id)).assertDoesNotExist()
        badge(MailListTags.unread(projects.id)).assertDoesNotExist()
    }

    @Test
    fun `the badges follow new counts while shown`() {
        var state by mutableStateOf(
            MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, workInbox.id), loaded = true),
        )
        composeRule.setContent { CockpitTheme { MailListContent(state, MailListCallbacks()) } }
        assertShownBadge("Inbox, 3 unread")

        val oneLeft = accounts.map { a -> a.copy(folders = a.folders.map { if (it.id == workInbox.id) it.copy(unreadCount = 1) else it }) }
        state = state.copy(accounts = oneLeft)
        composeRule.waitForIdle()
        assertShownBadge("Inbox, 1 unread")

        state = state.copy(accounts = accounts.map { a -> a.copy(folders = a.folders.map { it.copy(unreadCount = 0) }) })
        composeRule.waitForIdle()
        badge(MailListTags.UNREAD_SHOWN).assertDoesNotExist()
    }
}
