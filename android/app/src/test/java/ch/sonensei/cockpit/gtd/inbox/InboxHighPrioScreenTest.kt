package ch.sonensei.cockpit.gtd.inbox

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The High prio chip of the processing panel and the "more than 3" snackbar of the Inbox (SPEC.md §5.2). */
@RunWith(AndroidJUnit4::class)
class InboxHighPrioScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val item = GtdTask(UUID.fromString("00000000-0000-7000-8000-000000000001"), "Call the plumber", TaskList.INBOX, 0, 1)
    private val processing =
        InboxUiState(
            tasks = listOf(item),
            refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
            today = LocalDate.of(2026, 10, 20),
            processing = true,
        )
    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(processing)

    private fun show(initial: InboxUiState) {
        state = initial
        val callbacks =
            InboxCallbacks(
                setHighPrio = { on ->
                    calls += "highPrio $on"
                    state = state.copy(clarification = state.clarification.copy(highPrio = on))
                },
                dismissHighPrioHint = { calls += "dismissHint $it" },
            )
        composeRule.setContent { CockpitTheme { InboxContent(state, callbacks) } }
    }

    private fun chip() = composeRule.onNodeWithTag(InboxTags.HIGH_PRIO).performScrollTo()

    @Test
    fun `the chip shows the flag and toggles it`() {
        show(processing)

        chip()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertIsNotSelected()
            .performClick()
        chip().assertIsSelected().performClick()
        chip().assertIsNotSelected()

        assertEquals(listOf("highPrio true", "highPrio false"), calls)
    }

    @Test
    fun `a flagged item shows the chip selected with its label`() {
        show(processing.copy(clarification = Clarification(highPrio = true)))

        chip().assertIsSelected()
        composeRule.onNodeWithText("High prio").assertIsDisplayed()
    }

    @Test
    fun `offline the chip cannot be used`() {
        show(processing.copy(offline = true))

        chip().assertIsNotEnabled()
    }

    @Test
    fun `the hint shows the count and is reported once it is gone`() {
        show(processing.copy(highPrioHint = 5))

        composeRule
            .onNodeWithText("You now have 5 high-prio tasks. Are they all really above everything else?")
            .assertIsDisplayed()
        // A long snackbar, dismissible: it goes after its time and is then reported as shown.
        composeRule.mainClock.advanceTimeBy(SNACKBAR_GONE_MS)
        composeRule.waitForIdle()

        assertEquals(listOf("dismissHint 5"), calls)
    }

    @Test
    fun `no hint, no snackbar`() {
        show(processing)

        composeRule.onNodeWithText("high-prio tasks", substring = true).assertDoesNotExist()
    }

    private companion object {
        /** Longer than a long snackbar (10 s) stays. */
        const val SNACKBAR_GONE_MS = 15_000L
    }
}
