package ch.sonensei.cockpit.capture.share

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.capture.queue.CaptureQueue
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate
import java.util.UUID

/** The `>next` token on the capture sheet: the Next heading and chip instead of the Inbox, and where the toast says it went. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CaptureNextTokenSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 3, 1)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun stateFor(
        text: String,
        url: String? = null,
    ) = ShareUiState(text = text, url = url, preview = CaptureSyntax.parse(text, today, CaptureVocabulary.EMPTY))

    private fun show(initial: ShareUiState): (ShareUiState) -> Unit {
        var state by mutableStateOf(initial)
        composeRule.setContent {
            CaptureSheet(state = state, onTextChange = {}, onNotesChange = {}, onSave = {}, onCancel = {})
        }
        return { state = it }
    }

    @Test
    fun `next shows the Next heading, chip and save button instead of the Inbox`() {
        val update = show(stateFor("Call the plumber"))
        composeRule.onNodeWithText("Inbox").assertIsDisplayed()
        composeRule.onNodeWithText("Save to Inbox").assertIsDisplayed()
        composeRule.onAllNodesWithTag(ShareTags.PREVIEW_NEXT).assertCountEquals(0)

        update(stateFor(">next Call the plumber"))

        composeRule.onAllNodesWithText("Inbox").assertCountEquals(0)
        composeRule.onNodeWithTag(ShareTags.PREVIEW_NEXT).assertIsDisplayed()
        composeRule.onAllNodesWithText("Next").assertCountEquals(2)
        composeRule.onNodeWithText("Save to Next Actions").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de")
    fun `the German sheet names Next as Naechste`() {
        show(stateFor("Klempner anrufen >next"))

        composeRule.onAllNodesWithText("Nächste").assertCountEquals(2)
        composeRule.onNodeWithText("In Nächste Aktionen speichern").assertIsDisplayed()
    }

    @Test
    fun `a shared page with next names Next in the destination choice, read later ignores the token`() {
        val update = show(stateFor(">next Read this", url = "https://example.org/a"))
        composeRule.onNodeWithTag(ShareTags.DESTINATION_INBOX).assertIsDisplayed()
        composeRule.onAllNodesWithText("Inbox").assertCountEquals(0)

        val readLater = stateFor(">next Read this", url = "https://example.org/a").copy(destination = ShareDestination.READ_LATER)
        assertFalse(readLater.toNext)
        update(readLater)
        composeRule.onNodeWithText("Inbox").assertIsDisplayed()
        composeRule.onNodeWithText("Save to read later").assertIsDisplayed()
    }

    @Test
    fun `the saved toast names Next Actions after a next capture`() {
        assertEquals("Saved to Next Actions", context.getString(savedMessage(readLater = false, toNext = true)))
        assertEquals("Saved to Inbox", context.getString(savedMessage(readLater = false, toNext = false)))
        assertEquals("Saved to read later", context.getString(savedMessage(readLater = true, toNext = true)))

        var state by mutableStateOf(ShareUiState())
        composeRule.setContent { SavedAndClearedToast(state) }
        state = ShareUiState(savedAndCleared = 1, lastSavedNext = true)
        composeRule.waitForIdle()
        assertEquals("Saved to Next Actions", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `the view model previews next and remembers it for the add-another toast`() {
        val queue = mockk<CaptureQueue>()
        coEvery { queue.capture(any(), any(), any()) } returns UUID.fromString("00000000-0000-7000-9000-000000000001")
        val viewModel = ShareViewModel(queue, context, flowOf(CaptureVocabulary.EMPTY)) { today }

        viewModel.onTextChange("Call the plumber >next")
        assertTrue(viewModel.uiState.value.toNext)
        viewModel.save(addAnother = true)

        val cleared = runBlocking { withTimeout(5_000) { viewModel.uiState.first { it.savedAndCleared == 1 } } }
        assertTrue(cleared.lastSavedNext)
        assertFalse(cleared.toNext)
        // The text goes to the queue as typed: the server parses `>next` again on upload.
        coVerify { queue.capture("Call the plumber >next", "", emptyList()) }
    }
}
