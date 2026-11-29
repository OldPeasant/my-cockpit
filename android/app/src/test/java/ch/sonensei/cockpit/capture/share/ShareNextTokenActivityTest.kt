package ch.sonensei.cockpit.capture.share

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import ch.sonensei.cockpit.capture.queue.CaptureQueueBindings
import ch.sonensei.cockpit.capture.queue.CaptureQueueDao
import ch.sonensei.cockpit.capture.queue.CaptureSyncScheduler
import ch.sonensei.cockpit.capture.queue.RecordingScheduler
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import javax.inject.Inject

/**
 * The `>next` token in the real share activity, Hilt graph and queue: the toast shown when the sheet closes (and after
 * "save and add another") names Next Actions, the text is queued as typed, and a read-later save ignores the token.
 */
@HiltAndroidTest
@UninstallModules(CaptureQueueBindings::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class ShareNextTokenActivityTest {
    private val hilt = HiltAndroidRule(this)
    private val composeRule = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(hilt).around(composeRule)

    @BindValue
    @JvmField
    val scheduler: CaptureSyncScheduler = RecordingScheduler()

    @Inject lateinit var dao: CaptureQueueDao

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<ShareActivity>? = null

    @Before
    fun setUp() {
        hilt.inject()
        ShadowToast.reset()
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launchText(text: String): ActivityScenario<ShareActivity> =
        launch(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

    private fun launch(intent: Intent): ActivityScenario<ShareActivity> =
        ActivityScenario.launch<ShareActivity>(intent.setClass(context, ShareActivity::class.java)).also { scenario = it }

    private fun ActivityScenario<ShareActivity>.closing(): Boolean {
        if (state == Lifecycle.State.DESTROYED) return true
        var finishing = false
        onActivity { finishing = it.isFinishing }
        return finishing
    }

    private fun stateOf(scenario: ActivityScenario<ShareActivity>): ShareUiState {
        lateinit var state: ShareUiState
        scenario.onActivity { state = ViewModelProvider(it)[ShareViewModel::class.java].uiState.value }
        return state
    }

    private fun queuedTexts(): List<String> = runBlocking { dao.sendable() }.map { it.capture.text }

    @Test
    fun `saving a next capture closes the sheet with a Next Actions toast and queues the text as typed`() {
        val scenario = launchText("Call the plumber")
        composeRule.onNodeWithTag(ShareTags.TEXT).performTextReplacement("Call the plumber >next")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag(ShareTags.PREVIEW_NEXT).fetchSemanticsNodes().size == 1 }
        composeRule.onNodeWithText("Save to Next Actions").assertIsDisplayed()

        composeRule.onNodeWithTag(ShareTags.SAVE).performClick()
        composeRule.waitUntil(5_000) { scenario.closing() }

        assertEquals("Saved to Next Actions", ShadowToast.getTextOfLatestToast())
        // The server parses `>next` again on upload: the queue keeps the token.
        assertEquals(listOf("Call the plumber >next"), queuedTexts())
    }

    @Test
    fun `save and add another names Next Actions, the next plain capture is confirmed for the Inbox again`() {
        val scenario = launchText("Order seeds >NEXT")
        composeRule.waitUntil(5_000) { stateOf(scenario).toNext }

        composeRule.onNodeWithTag(ShareTags.SAVE_ANOTHER).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { stateOf(scenario).savedAndCleared == 1 }
        composeRule.waitUntil(5_000) { ShadowToast.getTextOfLatestToast() == "Saved to Next Actions" }
        assertFalse(scenario.closing())
        assertTrue(stateOf(scenario).lastSavedNext)
        assertFalse(stateOf(scenario).toNext)

        composeRule.onNodeWithTag(ShareTags.TEXT).performTextReplacement("Water the lawn")
        composeRule.onNodeWithText("Save to Inbox").assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTags.SAVE).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { scenario.closing() }

        assertEquals("Saved to Inbox", ShadowToast.getTextOfLatestToast())
        assertEquals(listOf("Order seeds >NEXT", "Water the lawn"), queuedTexts().sorted())
    }

    @Test
    fun `a waiting token before next keeps the Inbox labels, the first list token wins`() {
        val scenario = launchText("Quote ^Anna >next")
        composeRule.waitUntil(5_000) { stateOf(scenario).preview?.waiting == true }

        composeRule.onAllNodesWithTag(ShareTags.PREVIEW_NEXT).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        composeRule.onNodeWithTag(ShareTags.PREVIEW_WAITING).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTags.SAVE).performClick()
        composeRule.waitUntil(5_000) { scenario.closing() }

        assertEquals("Saved to Inbox", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a shared page saved to read later with next is confirmed as read later`() {
        val scenario =
            launch(
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Garden tips >next")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.org/garden"),
            )
        composeRule.waitUntil(5_000) { stateOf(scenario).toNext }

        composeRule.onNodeWithTag(ShareTags.DESTINATION_READ_LATER).performClick()
        composeRule.waitUntil(5_000) { !stateOf(scenario).toNext }
        composeRule.onNodeWithTag(ShareTags.SAVE).performClick()
        composeRule.waitUntil(5_000) { scenario.closing() }

        assertEquals("Saved to read later", ShadowToast.getTextOfLatestToast())
        assertTrue(queuedTexts().isEmpty())
        assertEquals(1, runBlocking { dao.sendableBookmarks() }.size)
    }
}
