---
title: Android: launcher/reminder open requests land in a hidden MainActivity (singleTask + lifecycle-aware)
status: done
owner: dell26/agent-1
deps: [and-open-screen-mail]
touches: [android/app/src/main/AndroidManifest.xml,android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt,android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt,android/app/src/main/java/ch/sonensei/cockpit/launcher,android/app/src/main/java/ch/sonensei/cockpit/reminders/ReminderOpenRequests.kt,android/app/src/test/java/ch/sonensei/cockpit/launcher,android/app/src/test/java/ch/sonensei/cockpit/reminders,docs/LAUNCHER.md]
prio: 2
lease_until: 
---
## Goal
Bug reported 2026-12-02 by the owner's launcher (OnePlus 13, Android 17, versionCode 342): the launcher's documented
`OPEN_SCREEN` intent (`screen=inbox`, flags NEW_TASK | CLEAR_TOP | SINGLE_TOP, docs/LAUNCHER.md) brings my-cockpit to
the front but it stays on the Dashboard. `dumpsys activity activities` showed three `MainActivity` instances in one
task: #0 started by OPEN_SCREEN (task root), #1 and #2 started from the app icon (#2 visible). Back twice reached #0,
which had opened the Inbox: a hidden instance handled the request.

Cause (confirmed in the code):
1. `MainActivity` has the default launch mode (`AndroidManifest.xml`). When OPEN_SCREEN started the task, its root
   intent is not MAIN/LAUNCHER, so a later tap on the app icon adds another `MainActivity`; instances pile up.
2. `ScreenOpenRequests` and `ReminderOpenRequests` hold one pending request per process. Every instance's
   `CockpitShell` collects them in a plain `LaunchedEffect` (`ui/CockpitShell.kt`, ~lines 109-123) that keeps running
   while the activity is stopped; the first `take()` wins, which can be a hidden instance. Reminder notifications
   (`ReminderNotifier.openItemIntent`, same flags) are affected the same way.

Fix:
- `android:launchMode="singleTask"` on `MainActivity`, so there is only one instance and later requests arrive through
  `onNewIntent` (already calls `offerOpenRequest`). `ShareActivity` and `CaptureActivity` have `taskAffinity=""` and
  stay as they are.
- Take open requests (screen and reminder) only while the activity is at least STARTED (e.g. `repeatOnLifecycle` /
  `LocalLifecycleOwner` around the collect), so a hidden instance can never take a request.
- Keep the existing rules: no reopen on relaunch from Recents or on recreation, a request survives the login screen,
  the screen opens above the start screen so Back returns to the Dashboard. The launcher's intent and flags stay as
  documented; no change on the launcher side.

## Acceptance criteria
- [~] `MainActivity` is `singleTask`; with the app already running (opened from its icon, by an earlier OPEN_SCREEN,
  or both), every `screen` value (today, inbox, upcoming, waitingOverdue, mail) opens in the visible instance;
  after any mix of icon starts and OPEN_SCREEN requests there is exactly one `MainActivity`
  (on an emulator or device: `adb shell dumpsys activity activities`; if neither is available, skip with the reason)
  - skipped (2026-12-02 08:04+0100 by dell26/agent-1): no adb, emulator or device on this machine (which adb -> not found); singleTask checked in Robolectric instead (LauncherStoppedShellTest: the main activity is singleTask, passed)
- [x] Screen and reminder open requests are only taken while the activity is at least STARTED; a stopped instance
  leaves a pending request for the visible one
  - verified (2026-12-02 08:14+0100 by dell26/agent-1): android/gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' -> LauncherStoppedShellTest: stopped (CREATED) shell leaves screen and reminder requests pending, resumed shell takes them once; STARTED (paused) shell takes them; 8/8 passed
- [x] Reminder notifications still open their item, also when the app is already running; the existing rules above
  (Recents/recreation, login, Back to Dashboard) still hold
  - verified (2026-12-02 08:14+0100 by dell26/agent-1): android/gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.reminders.*' -> 155 passed, 0 failed: ReminderActivityIntentTest (onNewIntent while open, no reopen on recreate/Recents), LauncherPendingShellTest (request survives login, Back to Dashboard), LauncherStoppedShellTest (TASK reminder opens detail above Next after restart)
- [x] Robolectric tests cover a request arriving while the app is already running (`onNewIntent`) and a request
  not taken by a stopped shell; existing launcher and reminder tests pass
  - verified (2026-12-02 08:14+0100 by dell26/agent-1): LauncherActivityIntentTest (onNewIntent while running, 13 passed) + new LauncherStoppedShellTest (request not taken by a stopped shell, 8 passed); all launcher and reminder tests pass (155/155)
- [x] `docs/LAUNCHER.md`: the adb example uses the launcher's flags (`-f 0x34000000`, NEW_TASK | CLEAR_TOP |
  SINGLE_TOP), with a note that without them a running app is only brought to the front; mention the single instance
  - verified (2026-12-02 08:04+0100 by dell26/agent-1): git diff docs/LAUNCHER.md -> adb example uses -f 0x34000000 (NEW_TASK 0x10000000 | CLEAR_TOP 0x04000000 | SINGLE_TOP 0x20000000), note that without the flags a running app is only brought to the front, singleTask single-instance paragraph added
- [x] `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-02 08:14+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug -> BUILD SUCCESSFUL; sh scripts/check.sh -> == all checks passed
- ASSUMPTION (2026-12-02 08:04+0100 by dell26/agent-1): singleTask on a real device assumed to give one MainActivity and route OPEN_SCREEN/reminder intents to onNewIntent (standard Android behaviour); not checked with dumpsys because no device/emulator is available
- ASSUMPTION (2026-12-02 08:06+0100 by dell26/agent-1): singleTask side effect accepted (review CR-1): an app icon tap now clears activities above MainActivity in its task (e.g. the camera opened for a note photo); the task requires singleTask and ShareActivity/CaptureActivity live in their own tasks
- done by dell26/agent-1: `sh scripts/check.sh` passed in 77s on 74edd8670; criteria verified 5/6, skipped #1
