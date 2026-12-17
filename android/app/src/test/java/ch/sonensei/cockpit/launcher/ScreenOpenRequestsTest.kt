package ch.sonensei.cockpit.launcher

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Only the five public values of the exported open-screen intent are requests; everything else is ignored. */
@RunWith(AndroidJUnit4::class)
class ScreenOpenRequestsTest {
    @After
    fun tearDown() {
        ScreenOpenRequests.requests.value?.let { ScreenOpenRequests.take(it) }
    }

    private fun request(screen: String?): Intent =
        Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).apply { if (screen != null) putExtra(ScreenOpenRequests.EXTRA_SCREEN, screen) }

    @Test
    fun `each public value opens the screen its dashboard card opens`() {
        val expected =
            mapOf(
                "today" to CockpitDestination.Today,
                "inbox" to CockpitDestination.Inbox,
                "upcoming" to CockpitDestination.Calendar,
                "waitingOverdue" to CockpitDestination.Waiting,
                "mail" to CockpitDestination.Mail,
                "highPrio" to CockpitDestination.Next,
            )
        expected.forEach { (value, destination) ->
            assertEquals(value, destination, ScreenOpenRequests.parse(request(value))?.destination)
        }
        assertEquals(expected.keys, LauncherScreen.entries.map { it.value }.toSet())
    }

    @Test
    fun `missing, unknown or differently cased values are no request`() {
        listOf(null, "", "Today", "TODAY", "calendar", "settings", "dashboard", " inbox").forEach {
            assertNull("value $it", ScreenOpenRequests.parse(request(it)))
        }
    }

    @Test
    fun `mail is matched exactly, like the other values`() {
        listOf("Mail", "MAIL", " mail", "mail ", "mails", "unreadMail").forEach {
            assertNull("value $it", ScreenOpenRequests.parse(request(it)))
        }
        assertEquals(LauncherScreen.MAIL, LauncherScreen.fromValue("mail"))
    }

    @Test
    fun `a mail request with extra data is no request`() {
        assertNull("other extra", ScreenOpenRequests.parse(request("mail").putExtra("messageId", "x")))
        assertNull("data URI", ScreenOpenRequests.parse(request("mail").setData(Uri.parse("cockpit://open/mail"))))
        assertNull("other action", ScreenOpenRequests.parse(Intent(Intent.ACTION_VIEW).putExtra(ScreenOpenRequests.EXTRA_SCREEN, "mail")))
    }

    @Test
    fun `an offered mail request is taken once, and a later value replaces it`() {
        assertTrue(ScreenOpenRequests.offer(request("inbox")))
        assertTrue(ScreenOpenRequests.offer(request("mail")))
        assertEquals(LauncherScreen.MAIL, ScreenOpenRequests.requests.value)
        assertFalse("replaced", ScreenOpenRequests.take(LauncherScreen.INBOX))

        assertFalse("invalid keeps the pending one", ScreenOpenRequests.offer(request("Mail")))
        assertTrue(ScreenOpenRequests.take(LauncherScreen.MAIL))
        assertFalse("taken once", ScreenOpenRequests.take(LauncherScreen.MAIL))
        assertNull(ScreenOpenRequests.requests.value)
    }

    @Test
    fun `a non-string screen extra is no request`() {
        assertNull(ScreenOpenRequests.parse(Intent(ScreenOpenRequests.ACTION_OPEN_SCREEN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, 1)))
    }

    @Test
    fun `extra data makes the request invalid`() {
        assertNull("other extra", ScreenOpenRequests.parse(request("inbox").putExtra("itemId", "x")))
        assertNull("data URI", ScreenOpenRequests.parse(request("inbox").setData(Uri.parse("cockpit://open/inbox"))))
    }

    @Test
    fun `another action or no intent is no request`() {
        assertNull(ScreenOpenRequests.parse(null))
        assertNull(ScreenOpenRequests.parse(Intent(Intent.ACTION_MAIN).putExtra(ScreenOpenRequests.EXTRA_SCREEN, "inbox")))
        assertNull(ScreenOpenRequests.parse(Intent().putExtra(ScreenOpenRequests.EXTRA_SCREEN, "inbox")))
    }

    @Test
    fun `an offered request waits until one caller takes it`() {
        assertFalse(ScreenOpenRequests.offer(request("nope")))
        assertNull(ScreenOpenRequests.requests.value)

        assertTrue(ScreenOpenRequests.offer(request("today")))
        assertEquals(LauncherScreen.TODAY, ScreenOpenRequests.requests.value)
        assertFalse("not the pending one", ScreenOpenRequests.take(LauncherScreen.INBOX))
        assertTrue(ScreenOpenRequests.take(LauncherScreen.TODAY))
        assertFalse("taken once", ScreenOpenRequests.take(LauncherScreen.TODAY))
        assertNull(ScreenOpenRequests.requests.value)
    }
}
