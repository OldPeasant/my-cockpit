---
title: Android: exported intent to open Today/Inbox/Upcoming/Waiting from other apps
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/AndroidManifest.xml,android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt,android/app/src/main/java/ch/sonensei/cockpit/launcher,android/app/src/test/java/ch/sonensei/cockpit/launcher,docs/LAUNCHER.md]
prio: 2
lease_until: 
---
## Goal
The owner's custom launcher (a separate app, see `dash-summary-api`) shows the dashboard's Today, Inbox, Upcoming
events and Waiting For overdue sections. Tapping a section must open the cockpit Android app on the matching screen.
Today only the reminder notifications can open a given screen (`reminders/ReminderOpenRequests`, a non-public intent).
Add a small, documented, exported entry point for other apps.

## Acceptance criteria
- [x] An exported intent opens the app on a named screen, e.g. action `ch.sonensei.cockpit.action.OPEN_SCREEN` with
  extra `screen` = `today` | `inbox` | `upcoming` | `waitingOverdue` (an equivalent `cockpit://open/<screen>` deep link
  is fine too). The targets are the screens the Android dashboard cards open: Today, Inbox, Calendar, Waiting.
  - verified (2026-12-01 16:50+0100 by dell26/agent-1): LauncherActivityIntentTest (intent filter resolves ch.sonensei.cockpit.action.OPEN_SCREEN to MainActivity; extra screen) + LauncherShellTest/ScreenOpenRequestsTest (today->Today, inbox->Inbox, upcoming->Calendar, waitingOverdue->Waiting) via ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' -> 20 passed
- [x] Only these four values are accepted; anything else (missing, unknown, extra data) opens the app normally on its
  start screen and is never used to navigate elsewhere or open an item. The intent carries no data back.
  - verified (2026-12-01 16:50+0100 by dell26/agent-1): ScreenOpenRequestsTest (missing/unknown/case/non-string/extra extra/data URI/other action -> no request), LauncherActivityIntentTest (unknown or extended request -> no screen and no item request), LauncherShellTest invalid request stays on start screen; startActivity only, no result -> passed
- [x] Like reminder requests, the request survives the login screen (opens the screen after login) and is not replayed
  when the activity is recreated or relaunched from Recents. If the app is already running it goes to that screen
  (onNewIntent) with normal back navigation (back returns to the start screen).
  - verified (2026-12-01 16:50+0100 by dell26/agent-1): LauncherActivityIntentTest (cold start pending across login screen, onNewIntent, recreate and FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY no replay), LauncherPendingShellTest (pending request opened when shell appears after login), LauncherShellTest (Back returns to start with nothing below, incl. Calendar stack regression) -> passed
- [x] The contract (action/URI, values, example `Intent` code for the launcher) is documented in `docs/LAUNCHER.md`
  (create it or add a section if `dash-summary-api` created it already; on a conflict keep both sides).
  - verified (2026-12-01 16:35+0100 by dell26/agent-1): docs/LAUNCHER.md created (no existing one on origin/main): action, extra values, rules, example Intent code with flags, adb command -> present
- [x] Unit/Robolectric tests cover: each of the four values -> correct destination, unknown/missing value -> start
  screen, request kept across login, no replay from history.
  - verified (2026-12-01 16:50+0100 by dell26/agent-1): Robolectric tests in android/app/src/test/.../launcher: 4 values -> destination, unknown/missing -> start, request kept across login, no replay from history/recreate; ./gradlew testDebugUnitTest -> all pass
- [x] `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass.
  - verified (2026-12-01 16:50+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> exit 0; sh scripts/check.sh -> all checks passed (at 61bd31dfa + reports)

## Notes
Requested 2026-12-01 by the owner for a custom launcher. Independent of `dash-summary-api` (no server change).
- ASSUMPTION (2026-12-01 16:35+0100 by dell26/agent-1): Extra data = invalid: an OPEN_SCREEN intent with any extra besides 'screen' or with a data URI is ignored (start screen), as the criterion lists extra data among the invalid cases; values are case-sensitive.
- ASSUMPTION (2026-12-01 16:35+0100 by dell26/agent-1): Small edit outside touches in ui/CockpitShell.kt (a second LaunchedEffect + openAboveStart helper), as the shell owns the NavController; screens open with popUpTo(start) so Back returns to the Dashboard, unlike reminder requests which stack on the current screen.
- ASSUMPTION (2026-12-01 16:35+0100 by dell26/agent-1): Only the action+extra form is implemented, no cockpit://open/<screen> deep link (the criterion allows either); the launcher should use NEW_TASK|CLEAR_TOP|SINGLE_TOP as the reminder notifications do (documented in docs/LAUNCHER.md).
- done by dell26/agent-1: `sh scripts/check.sh` passed in 77s on ddfdf3e47; criteria verified 6/6
