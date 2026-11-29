package ch.sonensei.cockpit.mail.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * The per-account "new folder" button and the folder overflow actions keep working with collapsible accounts, and
 * the last opened account is remembered (also across a saved state restore).
 */
@RunWith(AndroidJUnit4::class)
class MailboxPickerAccountActionsTest {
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

    @Composable
    private fun Content() {
        CockpitTheme {
            MailListContent(
                state,
                MailListCallbacks(
                    select = {
                        calls += "select $it"
                        state = state.copy(mailbox = it)
                    },
                    folders =
                        FolderCallbacks(
                            create = { account, parent -> calls += "create $account ${parent?.name}" },
                            rename = { calls += "rename ${it.name}" },
                            delete = { calls += "delete ${it.name}" },
                        ),
                ),
            )
        }
    }

    private fun show() {
        composeRule.setContent { Content() }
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

    private fun assertPickerClosed() {
        composeRule.onNodeWithTag(MailListTags.UNIFIED).assertDoesNotExist()
    }

    @Test
    fun `the new folder button of a collapsed account creates a top-level folder there and closes the picker`() {
        show()
        openPicker()
        assertOpen(home, false)

        composeRule.onNodeWithTag(MailListTags.newFolder(home.id)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("create ${home.id} null"), calls)
        assertPickerClosed()
    }

    @Test
    fun `the new folder button of the open account is a separate button from its header`() {
        show()
        openPicker()
        header(work).performClick()
        assertOpen(work, true)
        // Toggling the header never asks for a new folder.
        assertEquals(emptyList<String>(), calls)

        composeRule.onNodeWithTag(MailListTags.newFolder(work.id)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("create ${work.id} null"), calls)
        assertPickerClosed()
    }

    @Test
    fun `folders of a collapsed account offer no overflow actions, those of the open account still work`() {
        show()
        openPicker()
        composeRule.onNodeWithTag(MailListTags.folderActions(projects.id)).assertDoesNotExist()

        header(work).performClick()
        composeRule.onNodeWithTag(MailListTags.folderActions(projects.id)).performClick()
        composeRule.onNodeWithTag(MailListTags.FOLDER_RENAME).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("rename Projects"), calls)
        assertPickerClosed()

        openPicker()
        // "All inboxes" is still shown: the last opened account is open again, with its actions.
        assertOpen(work, true)
        composeRule.onNodeWithTag(MailListTags.folderActions(projects.id)).performClick()
        composeRule.onNodeWithTag(MailListTags.FOLDER_NEW_SUB).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("rename Projects", "create ${work.id} Projects"), calls)

        openPicker()
        composeRule.onNodeWithTag(MailListTags.folderActions(projects.id)).performClick()
        composeRule.onNodeWithTag(MailListTags.FOLDER_DELETE).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("rename Projects", "create ${work.id} Projects", "delete Projects"), calls)
        assertPickerClosed()
    }

    @Test
    fun `with the shown folder's account open, its folder actions are reachable without tapping the header`() {
        state = MailListUiState(accounts = accounts, mailbox = Mailbox.Folder(work.id, projects.id), loaded = true)
        show()
        openPicker()

        assertOpen(work, true)
        composeRule.onNodeWithTag(MailListTags.folderActions(projects.id)).performClick()
        composeRule.onNodeWithTag(MailListTags.FOLDER_RENAME).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("rename Projects"), calls)
    }

    @Test
    fun `a collapsed last opened account is open again the next time with All inboxes shown`() {
        show()
        openPicker()
        header(home).performClick()
        header(home).performClick()
        assertOpen(home, false)
        composeRule.onNodeWithTag(MailListTags.UNIFIED).performClick()
        assertPickerClosed()

        openPicker()
        assertOpen(home, true)
        assertOpen(work, false)
    }

    @Test
    fun `the last opened account survives a saved state restore`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Content() }
        openPicker()
        header(home).performClick()
        composeRule.onNodeWithTag(MailListTags.UNIFIED).performClick()
        assertPickerClosed()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        openPicker()
        assertOpen(home, true)
        assertOpen(work, false)
        composeRule.onNodeWithTag(MailListTags.folder(homeInbox.id)).assertExists()
    }
}
