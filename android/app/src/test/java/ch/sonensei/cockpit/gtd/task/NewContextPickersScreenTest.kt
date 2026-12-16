package ch.sonensei.cockpit.gtd.task

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.inbox.InboxCallbacks
import ch.sonensei.cockpit.gtd.inbox.InboxContent
import ch.sonensei.cockpit.gtd.inbox.InboxTags
import ch.sonensei.cockpit.gtd.inbox.InboxUiState
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The "New context…" chip of both context pickers (task detail and Inbox processing) and its name dialog. */
@RunWith(AndroidJUnit4::class)
class NewContextPickersScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val home = GtdContext(id(80), "@home", 0, 1)
    private val task = GtdTask(id(1), "Fix the bike", TaskList.NEXT, 0, version = 3)
    private val item = GtdTask(id(2), "Call the plumber", TaskList.INBOX, 0, 1)

    private val calls = mutableListOf<String>()

    private fun detailState(contexts: List<GtdContext>) =
        TaskDetailUiState(loading = false, detail = TaskDetail(task), contexts = contexts, draft = TaskDraft.of(task))

    private var detail by mutableStateOf(detailState(emptyList()))

    private fun showDetail(contexts: List<GtdContext>) {
        detail = detailState(contexts)
        val callbacks =
            TaskDetailCallbacks(
                openNewContext = {
                    calls += "open"
                    detail = detail.copy(newContext = NewContextState())
                },
                editNewContext = { name -> detail = detail.copy(newContext = detail.newContext?.copy(name = name)) },
                confirmNewContext = { calls += "confirm ${detail.newContext?.name}" },
                dismissNewContext = { calls += "dismiss" },
            )
        composeRule.setContent { CockpitTheme { TaskDetailContent(detail, callbacks) } }
    }

    private fun inboxState(contexts: List<GtdContext>) =
        InboxUiState(
            tasks = listOf(item),
            refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
            contexts = contexts,
            processing = true,
            today = LocalDate.of(2026, 10, 20),
        )

    private var inbox by mutableStateOf(inboxState(emptyList()))

    private fun showInbox(contexts: List<GtdContext>) {
        inbox = inboxState(contexts)
        val callbacks =
            InboxCallbacks(
                openNewContext = {
                    calls += "open"
                    inbox = inbox.copy(newContext = NewContextState())
                },
                editNewContext = { name -> inbox = inbox.copy(newContext = inbox.newContext?.copy(name = name)) },
                confirmNewContext = { calls += "confirm ${inbox.newContext?.name}" },
            )
        composeRule.setContent { CockpitTheme { InboxContent(inbox, callbacks) } }
    }

    private fun chip(tag: String) = composeRule.onNodeWithTag(tag).performScrollTo().assertTextContains("New context…")

    @Test
    fun `task detail offers New context after the contexts`() {
        showDetail(listOf(home))
        composeRule.onNodeWithTag(TaskDetailTags.context(home.id)).performScrollTo().assertExists()
        chip(TaskDetailTags.NEW_CONTEXT).assertIsEnabled()
    }

    @Test
    fun `task detail offers New context when there are no contexts yet`() {
        showDetail(emptyList())
        chip(TaskDetailTags.NEW_CONTEXT).assertIsEnabled()
    }

    @Test
    fun `the task detail dialog enables Create only for a name and confirms it`() {
        showDetail(emptyList())
        chip(TaskDetailTags.NEW_CONTEXT).performClick()

        composeRule.onNodeWithTag(NewContextTags.CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithTag(NewContextTags.INPUT).performTextInput("@")
        composeRule.onNodeWithTag(NewContextTags.CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithTag(NewContextTags.INPUT).performTextInput("garage")
        composeRule.onNodeWithTag(NewContextTags.CONFIRM).assertIsEnabled().performClick()

        assertEquals(listOf("open", "confirm @garage"), calls)
    }

    @Test
    fun `a failed create shows the error with the typed name kept`() {
        showDetail(emptyList())
        detail = detail.copy(newContext = NewContextState(name = "@garage", error = NewContextError.Offline))

        composeRule.onNodeWithTag(NewContextTags.ERROR).assertExists()
        composeRule.onNodeWithTag(NewContextTags.INPUT).assertTextContains("@garage")
        composeRule.onNodeWithTag(NewContextTags.CONFIRM).assertIsEnabled()

        detail = detail.copy(newContext = NewContextState(name = "@garage", error = NewContextError.Failed(400)))
        composeRule.onNodeWithTag(NewContextTags.ERROR).assertTextContains("400", substring = true)
    }

    @Test
    fun `a refused name shows the server's message, an unreadable answer a generic error`() {
        showDetail(emptyList())
        detail =
            detail.copy(
                newContext = NewContextState(name = "@garage", error = NewContextError.Failed(400, "must be at most 100 characters")),
            )
        composeRule.onNodeWithTag(NewContextTags.ERROR).assertTextContains("must be at most 100 characters")

        detail = detail.copy(newContext = NewContextState(name = "@garage", error = NewContextError.Failed(null)))
        composeRule.onNodeWithTag(NewContextTags.ERROR).assertTextContains("The context could not be created.")
        composeRule.onNodeWithTag(NewContextTags.INPUT).assertTextContains("@garage")
    }

    @Test
    fun `Inbox processing offers New context after the contexts`() {
        showInbox(listOf(home))
        composeRule.onNodeWithText("@home").performScrollTo().assertExists()
        chip(InboxTags.NEW_CONTEXT).assertIsEnabled()
    }

    @Test
    fun `Inbox processing offers New context when there are no contexts yet and opens the dialog`() {
        showInbox(emptyList())
        chip(InboxTags.NEW_CONTEXT).assertIsEnabled().performClick()
        composeRule.onNodeWithTag(NewContextTags.INPUT).performTextInput("@garage")
        composeRule.onNodeWithTag(NewContextTags.CONFIRM).performClick()

        assertEquals(listOf("open", "confirm @garage"), calls)
    }

    @Test
    fun `the Inbox chip is disabled offline`() {
        showInbox(emptyList())
        inbox = inbox.copy(offline = true)
        chip(InboxTags.NEW_CONTEXT).assertIsNotEnabled()
    }
}
