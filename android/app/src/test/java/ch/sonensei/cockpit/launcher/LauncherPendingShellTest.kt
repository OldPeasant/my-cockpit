package ch.sonensei.cockpit.launcher

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.CockpitShellFrame
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import ch.sonensei.cockpit.ui.screenTag
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A request made before the shell exists (cold start while the login screen shows) is opened by the shell as soon as it
 * appears after the login, once, above the start screen.
 */
@RunWith(AndroidJUnit4::class)
class LauncherPendingShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @After
    fun tearDown() {
        ScreenOpenRequests.requests.value?.let { ScreenOpenRequests.take(it) }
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

    @Test
    fun `a request pending from before the login opens its screen when the shell appears`() {
        ScreenOpenRequests.offer(
            Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, "upcoming"),
        )

        showShell()

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Calendar)).assertIsDisplayed()
        assertNull("taken once", ScreenOpenRequests.requests.value)
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
        assertEquals(CockpitDestination.start.route, composeRule.runOnUiThread { navController.currentDestination?.route })
    }

    @Test
    fun `a mail request pending from before the login opens Mail when the shell appears`() {
        ScreenOpenRequests.offer(
            Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, "mail"),
        )

        showShell()

        composeRule.onNodeWithTag(screenTag(CockpitDestination.Mail)).assertIsDisplayed()
        assertNull("taken once", ScreenOpenRequests.requests.value)
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
        assertEquals(CockpitDestination.start.route, composeRule.runOnUiThread { navController.currentDestination?.route })
    }
}
