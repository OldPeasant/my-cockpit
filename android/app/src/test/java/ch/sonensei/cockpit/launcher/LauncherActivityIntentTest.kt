package ch.sonensei.cockpit.launcher

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.MainActivity
import ch.sonensei.cockpit.reminders.ReminderOpenRequests
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController

/**
 * The real activity hands another app's open-screen request to the shell, on a cold start and while running. Without
 * stored tokens the login screen shows, so the request stays pending until the shell (after the login) takes it.
 */
@RunWith(AndroidJUnit4::class)
class LauncherActivityIntentTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var controller: ActivityController<MainActivity>? = null

    @After
    fun tearDown() {
        controller?.pause()?.stop()?.destroy()
        ScreenOpenRequests.requests.value?.let { ScreenOpenRequests.take(it) }
        ReminderOpenRequests.requests.value?.let { ReminderOpenRequests.take(it) }
    }

    private fun openScreen(screen: String): Intent =
        Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN)
            .setClass(context, MainActivity::class.java)
            .putExtra(ScreenOpenRequests.EXTRA_SCREEN, screen)

    @Test
    fun `the exported intent filter resolves the action to the main activity`() {
        val resolved =
            context.packageManager.queryIntentActivities(
                Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).setPackage(context.packageName),
                0,
            )
        assertEquals(listOf(MainActivity::class.java.name), resolved.map { it.activityInfo.name })
    }

    @Test
    fun `a cold start keeps the request across the login screen`() {
        controller = Robolectric.buildActivity(MainActivity::class.java, openScreen("inbox")).setup()

        assertEquals(LauncherScreen.INBOX, ScreenOpenRequests.requests.value)
    }

    @Test
    fun `a request while the app runs is handed on through onNewIntent`() {
        controller = Robolectric.buildActivity(MainActivity::class.java, Intent(context, MainActivity::class.java)).setup()
        assertNull(ScreenOpenRequests.requests.value)
        val request = openScreen("waitingOverdue")

        controller!!.newIntent(request)

        assertEquals(LauncherScreen.WAITING_OVERDUE, ScreenOpenRequests.requests.value)
        assertEquals(request, controller!!.get().intent)
    }

    @Test
    fun `a recreated activity does not open the screen again`() {
        controller = Robolectric.buildActivity(MainActivity::class.java, openScreen("today")).setup()
        ScreenOpenRequests.take(ScreenOpenRequests.requests.value!!)

        controller!!.recreate()

        assertNull(ScreenOpenRequests.requests.value)
    }

    @Test
    fun `a relaunch from Recents does not open the screen again`() {
        val replayed = openScreen("upcoming").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        controller = Robolectric.buildActivity(MainActivity::class.java, replayed).setup()

        assertNull(ScreenOpenRequests.requests.value)
    }

    @Test
    fun `an unknown or extended request opens the app normally and opens no item`() {
        controller = Robolectric.buildActivity(MainActivity::class.java, openScreen("settings")).setup()
        controller!!.newIntent(openScreen("inbox").putExtra(ReminderOpenRequests.EXTRA_ITEM_ID, "x"))

        assertNull(ScreenOpenRequests.requests.value)
        assertNull(ReminderOpenRequests.requests.value)
    }
}
