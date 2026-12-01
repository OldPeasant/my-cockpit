# Launcher integration

The owner's custom launcher (a separate app) shows the dashboard's Today, Inbox, Upcoming events and Waiting For
overdue sections. This page is the contract between that launcher and the cockpit apps.

## Android: open a screen of the cockpit app

`MainActivity` is exported with this intent filter:

| | |
|---|---|
| Action | `ch.sonensei.cockpit.action.OPEN_SCREEN` |
| Category | `android.intent.category.DEFAULT` |
| Extra | `screen` (String), exactly one of the values below |
| Package | `ch.sonensei.cockpit` |

| `screen` | Opens (same target as the Android dashboard card) |
|---|---|
| `today` | Today |
| `inbox` | Inbox |
| `upcoming` | Calendar |
| `waitingOverdue` | Waiting |

Rules:

- Only these four values are accepted (case-sensitive). A missing or unknown value, any other extra, or a data URI
  makes the request invalid: the app then opens normally on its start screen (Dashboard), as from the home screen.
  The request never opens an item, and no other screen can be asked for.
- Nothing is returned to the caller (start it with `startActivity`, not for a result).
- If the user is not logged in, the login screen shows first and the screen opens after the login.
- If the app is already running it switches to the screen. The screen opens on top of the start screen, so Back
  returns to the Dashboard.
- A relaunch from Recents or a recreated activity (rotation, theme change) does not open the screen again.

Example (Kotlin, in the launcher):

```kotlin
fun openCockpitScreen(context: Context, screen: String) {
    val intent =
        Intent("ch.sonensei.cockpit.action.OPEN_SCREEN")
            .setPackage("ch.sonensei.cockpit")
            .putExtra("screen", screen) // "today" | "inbox" | "upcoming" | "waitingOverdue"
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Cockpit app not installed.
    }
}
```

`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP` open the cockpit in its own task and
reuse the running activity (it gets the request through `onNewIntent`) instead of stacking a second one. On Android 11+
the launcher needs a `<queries>` entry for `ch.sonensei.cockpit` (or the intent action) to resolve the intent first;
`startActivity` itself works without it.

Adb, to try it: `adb shell am start -a ch.sonensei.cockpit.action.OPEN_SCREEN -p ch.sonensei.cockpit --es screen inbox`.

Implementation: `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`.
