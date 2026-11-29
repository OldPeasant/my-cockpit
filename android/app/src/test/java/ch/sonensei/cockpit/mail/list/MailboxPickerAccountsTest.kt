package ch.sonensei.cockpit.mail.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The accounts of the mailbox picker are collapsible sections, one open at a time, and never navigate. */
@RunWith(AndroidJUnit4::class)
class MailboxPickerAccountsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")
    private val workInbox = MailFolder(id(90), work.id, "INBOX", "INBOX", FolderRole.INBOX, 0)
    private val projects = MailFolder(id(92), work.id, "Projects", "Projects", null, 0)
    private val homeInbox = MailFolder(id(93), home.id, "INBOX", "INBOX", FolderRole.INBOX, 0)
    private val accounts = listOf(MailAccountFolders(work, listOf(workInbox, projects)), MailAccountFolders(home, listOf(homeInbox)))

    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(MailListUiState(accounts = accounts, loaded = true))

    private fun show(initial: MailListUiState = state) {
        state = initial
        composeRule.setContent {
            CockpitTheme {
                MailListContent(
                    state,
                    MailListCallbacks(
                        select = {
                            calls += "select $it"
                            state = state.copy(mailbox = it)
                        },
                    ),
                )
            }
        }
    }

    private fun openPicker() {
        composeRule.onNodeWithTag(MailListTags.MAILBOX).performClick()
        composeRule.waitForIdle()
    }

    private fun header(account: MailAccount) = composeRule.onNodeWithTag(MailListTags.account(account.id))

    private fun assertOpen(
        account: MailAccount,
        open: Boolean,
    ) {
        header(account).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, if (open) "Expanded" else "Collapsed"))
    }

    private fun assertFolders(
        shown: List<MailFolder>,
        hidden: List<MailFolder>,
    ) {
        shown.forEach { composeRule.onNodeWithTag(MailListTags.folder(it.id)).assertExists() }
        hidden.forEach { composeRule.onNodeWithTag(MailListTags.folder(it.id)).assertDoesNotExist() }
    }

    @Test
    fun `with All inboxes shown the first time no account is open and no folder is listed`() {
        show()
        openPicker()

        composeRule.onNodeWithTag(MailListTags.UNIFIED).assertExists()
        assertOpen(work, false)
        assertOpen(home, false)
        assertFolders(shown = emptyList(), hidden = listOf(workInbox, projects, homeInbox))
    }

    @Test
    fun `tapping a closed account opens it in place and closes the others, without navigating`() {
        show()
        openPicker()

        header(work).performClick()
        assertOpen(work, true)
        assertFolders(shown = listOf(workInbox, projects), hidden = listOf(homeInbox))

        header(home).performClick()
        assertOpen(home, true)
        assertOpen(work, false)
        assertFolders(shown = listOf(homeInbox), hidden = listOf(workInbox, projects))

        // The dropdown stayed open and nothing was selected.
        composeRule.onNodeWithTag(MailListTags.UNIFIED).assertExists()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `tapping the open account closes it`() {
        show()
        openPicker()

        header(work).performClick()
        header(work).performClick()

        assertOpen(work, false)
        assertOpen(home, false)
        assertFolders(shown = emptyList(), hidden = listOf(workInbox, projects, homeInbox))
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `the header is a 48dp button with expanded or collapsed state and an expand action for TalkBack`() {
        show()
        openPicker()

        header(work)
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
        header(work).performSemanticsAction(SemanticsActions.Expand)
        assertOpen(work, true)
        header(work).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
        header(work).performSemanticsAction(SemanticsActions.Collapse)
        assertOpen(work, false)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `each time the picker opens, the account of the shown folder is open`() {
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(home.id, homeInbox.id), loaded = true))
        openPicker()
        assertOpen(home, true)
        assertOpen(work, false)

        // Collapse it, pick nothing and close the picker by choosing a folder elsewhere.
        header(work).performClick()
        composeRule.onNodeWithTag(MailListTags.folder(projects.id)).performClick()
        assertEquals(listOf("select ${Mailbox.Folder(work.id, projects.id)}"), calls)

        openPicker()
        assertOpen(work, true)
        assertOpen(home, false)
    }

    @Test
    fun `with All inboxes shown the last opened account is open again`() {
        show()
        openPicker()
        header(home).performClick()
        composeRule.onNodeWithTag(MailListTags.UNIFIED).performClick()
        composeRule.onNodeWithTag(MailListTags.UNIFIED).assertDoesNotExist()

        openPicker()
        assertOpen(home, true)
        assertOpen(work, false)
        assertFolders(shown = listOf(homeInbox), hidden = listOf(workInbox, projects))
    }

    @Test
    fun `back to All inboxes from a folder, the account of that folder stays open`() {
        show(MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, projects.id), loaded = true))
        openPicker()
        composeRule.onNodeWithTag(MailListTags.UNIFIED).performClick()

        openPicker()
        assertOpen(work, true)
        assertOpen(home, false)
    }
}
