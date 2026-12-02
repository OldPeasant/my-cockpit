package ch.sonensei.cockpit.launcher

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.MainActivity
import ch.sonensei.cockpit.gtd.task.TaskRoutes
import ch.sonensei.cockpit.reminders.OpenItemRequest
import ch.sonensei.cockpit.reminders.ReminderOpenRequests
import ch.sonensei.cockpit.ui.CockpitShellFrame
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import ch.sonensei.cockpit.ui.screenTag
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Only a visible shell takes open requests: a stopped activity (hidden behind another one) leaves a screen or reminder
 * request pending for the visible one, and takes it itself once it is started again. MainActivity is singleTask, so
 * there is only one instance to take them.
 */
@RunWith(AndroidJUnit4::class)
class LauncherStoppedShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @After
    fun tearDown() {
        ScreenOpenRequests.requests.value?.let { ScreenOpenRequests.take(it) }
        ReminderOpenRequests.requests.value?.let { ReminderOpenRequests.take(it) }
    }

    private fun showShell() {
        composeRule.setContent {
            navController = rememberNavController()
            CockpitTheme {
                CockpitShellFrame(navController, prompts = {}) { destination, _, modifier ->
                    Box(modifier.fillMaxSize().testTag(screenTag(destination)))
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun currentRoute(): String? = composeRule.runOnUiThread { navController.currentDestination?.route }

    private fun moveTo(state: Lifecycle.State) {
        composeRule.activityRule.scenario.moveToState(state)
        composeRule.waitForIdle()
    }

    private fun back() {
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
    }

    private fun screenRequest(screen: String): Intent =
        Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, screen)

    @Test
    fun `the main activity is singleTask`() {
        val info =
            composeRule.activity.packageManager.getActivityInfo(
                ComponentName(composeRule.activity, MainActivity::class.java),
                0,
            )
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, info.launchMode)
    }

    @Test
    fun `a stopped shell leaves a screen request pending and opens it when started again`() {
        showShell()
        moveTo(Lifecycle.State.CREATED)

        ScreenOpenRequests.offer(
            Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, "inbox"),
        )
        composeRule.waitForIdle()

        assertEquals("still pending", LauncherScreen.INBOX, ScreenOpenRequests.requests.value)
        assertEquals(CockpitDestination.start.route, currentRoute())

        moveTo(Lifecycle.State.RESUMED)

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Inbox)).assertIsDisplayed()
        assertNull("taken once", ScreenOpenRequests.requests.value)
    }

    @Test
    fun `a stopped shell leaves a reminder request pending and opens it when started again`() {
        showShell()
        moveTo(Lifecycle.State.CREATED)

        ReminderOpenRequests.offer(
            Intent(ReminderOpenRequests.ACTION_OPEN_ITEM)
                .putExtra(ReminderOpenRequests.EXTRA_ITEM_TYPE, "NOTE")
                .putExtra(ReminderOpenRequests.EXTRA_ITEM_ID, "0190a1b2-c3d4-7e5f-8a9b-0c1d2e3f4a5b"),
        )
        composeRule.waitForIdle()

        assertEquals(
            "still pending",
            OpenItemRequest("NOTE", "0190a1b2-c3d4-7e5f-8a9b-0c1d2e3f4a5b"),
            ReminderOpenRequests.requests.value,
        )
        assertEquals(CockpitDestination.start.route, currentRoute())

        moveTo(Lifecycle.State.RESUMED)

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Notes)).assertIsDisplayed()
        assertNull("taken once", ReminderOpenRequests.requests.value)
    }

    @Test
    fun `a task reminder taken after a restart opens the detail above Next`() {
        val taskId = "0190a1b2-c3d4-7e5f-8a9b-0c1d2e3f4a6c"
        showShell()
        moveTo(Lifecycle.State.CREATED)

        ReminderOpenRequests.offer(
            Intent(ReminderOpenRequests.ACTION_OPEN_ITEM)
                .putExtra(ReminderOpenRequests.EXTRA_ITEM_TYPE, "TASK")
                .putExtra(ReminderOpenRequests.EXTRA_ITEM_ID, taskId),
        )
        composeRule.waitForIdle()
        assertEquals("still pending", OpenItemRequest("TASK", taskId), ReminderOpenRequests.requests.value)

        moveTo(Lifecycle.State.RESUMED)

        assertEquals(TaskRoutes.DETAIL, currentRoute())
        assertEquals(
            taskId,
            composeRule.runOnUiThread { navController.currentBackStackEntry?.arguments?.getString(TaskRoutes.ARG_ID) },
        )
        assertNull("taken once", ReminderOpenRequests.requests.value)
        back()
        assertEquals(CockpitDestination.Next.route, currentRoute())
    }

    @Test
    fun `a later request while stopped replaces the pending one and only it opens, above the start screen`() {
        showShell()
        moveTo(Lifecycle.State.CREATED)

        ScreenOpenRequests.offer(screenRequest("inbox"))
        ScreenOpenRequests.offer(screenRequest("upcoming"))
        composeRule.waitForIdle()
        assertEquals("the later one is pending", LauncherScreen.UPCOMING, ScreenOpenRequests.requests.value)
        assertEquals(CockpitDestination.start.route, currentRoute())

        moveTo(Lifecycle.State.RESUMED)

        assertEquals(CockpitDestination.Calendar.route, currentRoute())
        assertNull("taken once", ScreenOpenRequests.requests.value)
        back()
        assertEquals("Back returns to the start screen", CockpitDestination.start.route, currentRoute())
        assertFalse("nothing below the start screen", composeRule.runOnUiThread { navController.previousBackStackEntry != null })
    }

    @Test
    fun `stopping and starting again does not reopen a request that was already taken`() {
        showShell()
        ScreenOpenRequests.offer(screenRequest("today"))
        composeRule.waitForIdle()
        assertEquals(CockpitDestination.Today.route, currentRoute())
        back()

        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.RESUMED)

        assertEquals(CockpitDestination.start.route, currentRoute())
    }

    @Test
    fun `a paused but still started shell takes a request`() {
        showShell()
        moveTo(Lifecycle.State.STARTED)

        ScreenOpenRequests.offer(screenRequest("waitingOverdue"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.Waiting.route, currentRoute())
        assertNull("taken once", ScreenOpenRequests.requests.value)
    }

    @Test
    fun `a running shell opens every screen asked for while it is visible`() {
        showShell()

        LauncherScreen.entries.forEach { screen ->
            ScreenOpenRequests.offer(
                Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, screen.value),
            )
            composeRule.waitForIdle()

            composeRule.onNodeWithTag(screenTag(screen.destination)).assertIsDisplayed()
            assertNull(screen.value, ScreenOpenRequests.requests.value)
        }
    }
}
