package ch.sonensei.cockpit.capture.share

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The standalone `!!` token on the capture sheet: a High prio chip in the preview (SPEC.md §4.5, §5.2). */
@RunWith(AndroidJUnit4::class)
class CaptureHighPrioSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 3, 1)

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
    fun `a standalone double bang shows the high prio chip, text without it shows none`() {
        val update = show(stateFor("Call the plumber"))
        composeRule.onAllNodesWithTag(ShareTags.PREVIEW_HIGH_PRIO).assertCountEquals(0)
        composeRule.onAllNodesWithTag(ShareTags.PREVIEW).assertCountEquals(0)

        update(stateFor("Call the plumber !!"))

        composeRule.onNodeWithTag(ShareTags.PREVIEW).assertIsDisplayed()
        composeRule
            .onNode(hasTestTag(ShareTags.PREVIEW_HIGH_PRIO) and hasAnyDescendant(hasText("High prio")), useUnmergedTree = true)
            .assertIsDisplayed()

        update(stateFor("Call the plumber!!"))

        composeRule.onAllNodesWithTag(ShareTags.PREVIEW_HIGH_PRIO).assertCountEquals(0)
    }

    @Test
    fun `the high prio chip shows next to the other token chips`() {
        show(stateFor("!! Pay the rent !today >next"))

        composeRule.onNodeWithTag(ShareTags.PREVIEW_HIGH_PRIO).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTags.PREVIEW_NEXT).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTags.PREVIEW_DUE).assertIsDisplayed()
    }

    @Test
    fun `read later hides the high prio chip like the other tokens`() {
        show(stateFor("Read this !!", url = "https://example.org/a").copy(destination = ShareDestination.READ_LATER))

        composeRule.onAllNodesWithTag(ShareTags.PREVIEW_HIGH_PRIO).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "de")
    fun `the German chip says Hohe Prioritaet`() {
        show(stateFor("Klempner anrufen !!"))

        composeRule.onNodeWithText("Hohe Priorität", useUnmergedTree = true).assertIsDisplayed()
    }
}
