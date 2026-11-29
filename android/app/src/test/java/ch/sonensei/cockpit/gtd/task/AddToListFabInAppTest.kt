package ch.sonensei.cockpit.gtd.task

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import ch.sonensei.cockpit.MainActivity
import ch.sonensei.cockpit.auth.PersistentTokenStore
import ch.sonensei.cockpit.capture.entry.CaptureButtonTags
import ch.sonensei.cockpit.core.network.AuthTokens
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import ch.sonensei.cockpit.ui.screenTag
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * In the real app (Hilt activity, real shell, real list screens) Next, Waiting, Scheduled and Someday show one FAB, the
 * labelled Add button, and the capture button in the app bar; other screens keep the capture FAB and have no Add button.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AddToListFabInAppTest {
    private val hilt = HiltAndroidRule(this)
    private val composeRule = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(hilt).around(composeRule)

    @Inject lateinit var tokenStore: PersistentTokenStore

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        hilt.inject()
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        tokenStore.login(AuthTokens("access-fictitious", "refresh-fictitious"), null)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    /** Opens [destination] from the More list, as a user does, and waits until its screen is shown. */
    private fun openFromMore(
        destination: CockpitDestination,
        label: String,
    ) {
        composeRule.onNode(hasText("More") and isSelectable()).performClick()
        val more = hasAnyAncestor(hasTestTag(screenTag(CockpitDestination.More)))
        composeRule.onNodeWithTag(screenTag(CockpitDestination.More)).performScrollToNode(hasText(label))
        composeRule.onNode(hasText(label) and more).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(screenTag(destination)).assertIsDisplayed()
    }

    @Test
    fun `each GTD list shows exactly one FAB, the labelled Add button, and capture in the app bar`() {
        LISTS.forEach { list ->
            openFromMore(list.destination, list.navLabel)

            composeRule.onAllNodesWithTag(TaskCreateTags.FAB).assertCountEquals(1)
            composeRule
                .onNodeWithTag(TaskCreateTags.FAB)
                .assertIsDisplayed()
                .assertContentDescriptionEquals(list.description)
            // Material 3's extended FAB clears its text's semantics: the drawn label is only in the unmerged tree.
            composeRule
                .onNode(hasText(list.fabText) and hasAnyAncestor(hasTestTag(TaskCreateTags.FAB)), useUnmergedTree = true)
                .assertIsDisplayed()
            composeRule.onAllNodesWithTag(CaptureButtonTags.FAB).assertCountEquals(0)
            composeRule.onAllNodesWithTag(CaptureButtonTags.ACTION).assertCountEquals(1)
            composeRule.onNodeWithTag(CaptureButtonTags.ACTION).assertIsDisplayed()
        }
    }

    @Test
    fun `the Add button sits in the bottom corner like other screens' own FABs, not stacked above a capture FAB`() {
        LISTS.forEach { list ->
            openFromMore(list.destination, list.navLabel)

            val screen = composeRule.onNodeWithTag(screenTag(list.destination)).getBoundsInRoot()
            val fab = composeRule.onNodeWithTag(TaskCreateTags.FAB).getBoundsInRoot()
            // 16 dp from the content's bottom and end edge; the old stacked button was 72 dp higher.
            assertEquals("bottom gap on ${list.destination}", 16f, (screen.bottom - fab.bottom).value, EPSILON_DP)
            assertEquals("end gap on ${list.destination}", 16f, (screen.right - fab.right).value, EPSILON_DP)
            assertEquals("FAB height on ${list.destination}", 56f, (fab.bottom - fab.top).value, EPSILON_DP)
        }
    }

    @Test
    fun `Inbox keeps the capture FAB and has no Add button`() {
        openFromMore(CockpitDestination.Inbox, "Inbox")

        composeRule.onAllNodesWithTag(CaptureButtonTags.FAB).assertCountEquals(1)
        composeRule.onNodeWithTag(CaptureButtonTags.FAB).assertIsDisplayed()
        composeRule.onAllNodesWithTag(CaptureButtonTags.ACTION).assertCountEquals(0)
        composeRule.onAllNodesWithTag(TaskCreateTags.FAB).assertCountEquals(0)
    }

    @Test
    fun `leaving a GTD list for the Dashboard brings the capture FAB back and leaves no Add button behind`() {
        openFromMore(CockpitDestination.Waiting, "Waiting")
        composeRule.onAllNodesWithTag(TaskCreateTags.FAB).assertCountEquals(1)

        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Dashboard)).assertIsDisplayed()
        composeRule.onAllNodesWithTag(CaptureButtonTags.FAB).assertCountEquals(1)
        composeRule.onAllNodesWithTag(CaptureButtonTags.ACTION).assertCountEquals(0)
        composeRule.onAllNodesWithTag(TaskCreateTags.FAB).assertCountEquals(0)
    }

    private data class ListCase(
        val destination: CockpitDestination,
        val navLabel: String,
        val fabText: String,
        val description: String,
    )

    private companion object {
        const val EPSILON_DP = 0.5f
        val LISTS =
            listOf(
                ListCase(CockpitDestination.Next, "Next", "Next action", "Add next action"),
                ListCase(CockpitDestination.Waiting, "Waiting", "Waiting for", "Add waiting for"),
                ListCase(CockpitDestination.Scheduled, "Scheduled", "Scheduled", "Add scheduled task"),
                ListCase(CockpitDestination.Someday, "Someday", "Someday", "Add someday idea"),
            )
    }
}
