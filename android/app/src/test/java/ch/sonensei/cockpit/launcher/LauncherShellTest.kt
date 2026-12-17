package ch.sonensei.cockpit.launcher

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.CockpitShellFrame
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import ch.sonensei.cockpit.ui.screenTag
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The shell opens the screen another app asked for, on top of the start screen, so Back returns to the Dashboard. */
@RunWith(AndroidJUnit4::class)
class LauncherShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        composeRule.setContent {
            navController = rememberNavController()
            CockpitTheme {
                CockpitShellFrame(navController, prompts = {}) { destination, _, modifier ->
                    Box(modifier.fillMaxSize().testTag(screenTag(destination)))
                }
            }
        }
        composeRule.onNodeWithTag(screenTag(CockpitDestination.Dashboard)).assertIsDisplayed()
    }

    @After
    fun tearDown() {
        ScreenOpenRequests.requests.value?.let { ScreenOpenRequests.take(it) }
    }

    private fun request(screen: String): Intent =
        Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, screen)

    private fun route(): String? = composeRule.runOnUiThread { navController.currentDestination?.route }

    private fun back() {
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
    }

    @Test
    fun `each value opens its screen, and back returns to the start screen`() {
        mapOf(
            "today" to CockpitDestination.Today,
            "inbox" to CockpitDestination.Inbox,
            "upcoming" to CockpitDestination.Calendar,
            "waitingOverdue" to CockpitDestination.Waiting,
            "mail" to CockpitDestination.Mail,
            "highPrio" to CockpitDestination.Next,
        ).forEach { (value, destination) ->
            ScreenOpenRequests.offer(request(value))
            composeRule.waitForIdle()

            composeRule.onNodeWithTag(screenTag(destination)).assertIsDisplayed()
            assertNull("taken once", ScreenOpenRequests.requests.value)

            back()
            assertEquals(value, CockpitDestination.start.route, route())
        }
    }

    @Test
    fun `a request while another screen is open replaces it above the start screen`() {
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Mail.route) }
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Notes.route) }
        composeRule.waitForIdle()

        ScreenOpenRequests.offer(request("inbox"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Inbox)).assertIsDisplayed()
        back()
        assertEquals(CockpitDestination.start.route, route())
        assertFalse("nothing below the start screen", composeRule.runOnUiThread { navController.previousBackStackEntry != null })
    }

    @Test
    fun `mail while the Inbox is open replaces it above the start screen`() {
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Inbox.route) }
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Notes.route) }
        composeRule.waitForIdle()

        ScreenOpenRequests.offer(request("mail"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.Mail.route, route())
        composeRule.onNodeWithTag(screenTag(CockpitDestination.Mail)).assertIsDisplayed()
        assertNull("taken once", ScreenOpenRequests.requests.value)
        back()
        assertEquals(CockpitDestination.start.route, route())
        assertFalse("nothing below the start screen", composeRule.runOnUiThread { navController.previousBackStackEntry != null })
    }

    @Test
    fun `mail while Mail is already shown keeps a single Mail entry`() {
        ScreenOpenRequests.offer(request("mail"))
        composeRule.waitForIdle()
        ScreenOpenRequests.offer(request("mail"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.Mail.route, route())
        back()
        assertEquals(CockpitDestination.start.route, route())
    }

    @Test
    fun `a differently cased mail request leaves the start screen shown`() {
        ScreenOpenRequests.offer(request("Mail"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.start.route, route())
    }

    private fun tab(label: String): SemanticsNodeInteraction = composeRule.onNode(hasText(label) and isSelectable())

    private fun assertUpcomingOpensCalendarAboveStart() {
        ScreenOpenRequests.offer(request("upcoming"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.Calendar.route, route())
        composeRule.onNodeWithTag(screenTag(CockpitDestination.Calendar)).assertIsDisplayed()
        tab("Calendar").assertIsSelected()
        back()
        assertEquals(CockpitDestination.start.route, route())
        assertFalse("nothing below the start screen", composeRule.runOnUiThread { navController.previousBackStackEntry != null })
    }

    @Test
    fun `upcoming does not restore a screen saved on top of the Calendar tab`() {
        tab("Calendar").performClick()
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Notes.route) }
        composeRule.waitForIdle()
        tab("Dashboard").performClick()
        composeRule.waitForIdle()
        assertEquals(CockpitDestination.start.route, route())

        assertUpcomingOpensCalendarAboveStart()
    }

    @Test
    fun `upcoming while a screen is open on top of Calendar shows Calendar itself`() {
        tab("Calendar").performClick()
        composeRule.runOnIdle { navController.navigate(CockpitDestination.Notes.route) }
        composeRule.waitForIdle()

        assertUpcomingOpensCalendarAboveStart()
    }

    @Test
    fun `an invalid request leaves the start screen shown`() {
        ScreenOpenRequests.offer(request("settings"))
        composeRule.waitForIdle()

        assertEquals(CockpitDestination.start.route, route())
    }
}
