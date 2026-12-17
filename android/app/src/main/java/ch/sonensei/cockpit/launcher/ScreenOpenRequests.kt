package ch.sonensei.cockpit.launcher

import android.content.Intent
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The screens another app (the owner's launcher, docs/LAUNCHER.md) may open: the targets of the Android dashboard cards
 * of the same sections, plus Mail (the Inbox card's other target). [value] is the public `screen` extra; nothing else can be asked for.
 */
enum class LauncherScreen(
    val value: String,
    val destination: CockpitDestination,
) {
    TODAY("today", CockpitDestination.Today),
    INBOX("inbox", CockpitDestination.Inbox),
    UPCOMING("upcoming", CockpitDestination.Calendar),
    WAITING_OVERDUE("waitingOverdue", CockpitDestination.Waiting),

    /** The Inbox card's target when the GTD Inbox is empty but mail is unread; the launcher picks it from its counts. */
    MAIL("mail", CockpitDestination.Mail),

    /** The High prio card's target: Next Actions, where the high-prio tasks are listed first (SPEC.md §5.3). */
    HIGH_PRIO("highPrio", CockpitDestination.Next),
    ;

    companion object {
        fun fromValue(value: String?): LauncherScreen? = entries.firstOrNull { it.value == value }
    }
}

/**
 * Hands the screen asked for by another app's exported `OPEN_SCREEN` intent from the activity to the shell. As with
 * reminder requests, the request waits until the shell takes it, so it also survives the login screen.
 *
 * Strict on purpose, as the intent is exported: only the action with exactly one `screen` extra holding one of the
 * [LauncherScreen] values and no data URI is a request; anything else is ignored, so the app opens on its start screen.
 */
object ScreenOpenRequests {
    const val ACTION_OPEN_SCREEN = "ch.sonensei.cockpit.action.OPEN_SCREEN"
    const val EXTRA_SCREEN = "screen"

    private val pending = MutableStateFlow<LauncherScreen?>(null)

    val requests: StateFlow<LauncherScreen?> = pending.asStateFlow()

    /** The screen [intent] asks for, or null if it is not a valid open-screen request. */
    fun parse(intent: Intent?): LauncherScreen? {
        if (intent?.action != ACTION_OPEN_SCREEN || intent.data != null) return null
        val extras = runCatching { intent.extras }.getOrNull() ?: return null
        // keySet() unparcels the bundle, which throws for an unknown Parcelable on API 29-32.
        val keys = runCatching { extras.keySet() }.getOrNull() ?: return null
        if (keys != setOf(EXTRA_SCREEN)) return null
        return LauncherScreen.fromValue(runCatching { extras.getString(EXTRA_SCREEN) }.getOrNull())
    }

    /** Keeps the request of [intent] if it is a valid one; returns whether it was. */
    fun offer(intent: Intent?): Boolean {
        val screen = parse(intent) ?: return false
        pending.value = screen
        return true
    }

    /** Takes [screen] if it is still the pending request; true for the one caller that gets it. */
    fun take(screen: LauncherScreen): Boolean = pending.compareAndSet(screen, null)
}
