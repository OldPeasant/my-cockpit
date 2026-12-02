# Code Review

Date: 2026-12-02

Task: and-open-screen-instances - Android: launcher/reminder open requests land in a hidden MainActivity (singleTask + lifecycle-aware)

Scope: task commit 275e477be on top of base 6bd8208a6 (`git diff 6bd8208a6..275e477be`), as given by the parent worker: `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`, `docs/LAUNCHER.md`, new `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherStoppedShellTest.kt`.

Requirements:
- tasks/and-open-screen-instances.md (goal, fix description, acceptance criteria)
- AGENTS.md project notes and conventions
- Existing code read for context: `MainActivity.kt`, `auth/CockpitRoot.kt`, `launcher/ScreenOpenRequests.kt`, `reminders/ReminderOpenRequests.kt`, `reminders/ReminderNotifier.kt`, `launcher/LauncherActivityIntentTest.kt`, `launcher/ScreenOpenRequestsTest.kt`, `gradle/libs.versions.toml`

Git range:
- Branch: main
- HEAD: 990838cd8a0951e9b7e4cd1110af931e75e57c95 (local main at review time; the reviewed code commit is 275e477be, later commits were not in the given scope)
- Base/start: 6bd8208a6fb0ac72e45ce7e8ce901c5659fbe268
- Commits reviewed: 1 (275e477be)

Review method: static review only. Shell commands were not permitted in this session, so the diff itself could not be printed; the review is based on reading the four changed files in full at the current working tree, plus the surrounding code listed above. No Gradle, lint or tests were run (the parent asked not to run Gradle). The `tasks.py verify` evidence could not be listed for the same reason; the parent must record it.

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of the acceptance criteria

1. `MainActivity` is `singleTask` (`AndroidManifest.xml:21-24`). With singleTask the platform always reuses the one instance in the app's task, clears activities above it and delivers the new intent through `onNewIntent`, independent of the caller's flags. `MainActivity.onNewIntent` calls `setIntent` and `offerOpenRequest`, so every `screen` value (and a reminder) reaches the single instance. The device part of the criterion (`dumpsys activity activities`) cannot be checked statically; the parent must run it or skip it with a reason.
2. Requests are taken only while at least STARTED (`CockpitShell.kt:112-133`). Both collectors run inside `lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED)`, using `androidx.lifecycle.compose.LocalLifecycleOwner` (lifecycle 2.11.0, `lifecycle-runtime-compose` is already a dependency because `CockpitRoot` uses `collectAsStateWithLifecycle`). `CockpitRoot` composes `CockpitShell` directly in the activity's composition, outside any `NavBackStackEntry`, so the owner is the activity, which is the intended scope. When the collector stops, the StateFlow keeps the pending value; when the activity is started again the StateFlow replays it and `take` (compareAndSet) gives it to exactly one caller.
3. Existing rules:
   - Recents and recreation: `MainActivity.onCreate` still offers only when `savedInstanceState == null` and `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` is not set. With singleTask, a Recents relaunch of a live task does not call `onNewIntent`, and a restore after process death has a saved state, so nothing reopens.
   - Login: the shell is not composed while logged out, so the request stays pending; after login the shell is composed while the activity is RESUMED and takes it. Unchanged.
   - Back to Dashboard: `openAboveStart` is unchanged; `MainActivity` is the task root, so Back from the Dashboard leaves the app as before.
   - Reminders: `ReminderNotifier.openItemIntent` (NEW_TASK | CLEAR_TOP | SINGLE_TOP) targets `MainActivity` explicitly, so it reaches the single instance through `onNewIntent` (running app) or `onCreate` (cold start). The order of `onNewIntent` (before `onStart` for a stopped activity) and the STARTED gate means the request is offered first and taken right after the activity becomes visible.
   - `ShareActivity` and `CaptureActivity` keep `taskAffinity=""` and are unchanged, as the task says.
4. Tests: `LauncherStoppedShellTest` checks the parsed launch mode, a screen request and a reminder request offered while the shell's activity is moved to CREATED (still pending, route still the start screen) and taken once after moving back to RESUMED, and every `LauncherScreen` value opening its destination in a running shell. With the previous plain `LaunchedEffect`, the two stopped-shell tests would fail, so they are real regression tests. The `onNewIntent` path with a running activity is covered by the existing `LauncherActivityIntentTest` (`a request while the app runs is handed on through onNewIntent`, `a mail request while the app runs ...`). This review did not run the suites.
5. `docs/LAUNCHER.md:72-79`: `0x34000000` is correct (FLAG_ACTIVITY_NEW_TASK 0x10000000 + FLAG_ACTIVITY_SINGLE_TOP 0x20000000 + FLAG_ACTIVITY_CLEAR_TOP 0x04000000). The adb example, the note about starting without the flags, the single-instance paragraph and the `dumpsys` hint are present. The Kotlin example and the flag explanation above it are consistent with the manifest.
6. Gradle and `scripts/check.sh`: not run by this review; the parent must record that evidence.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | singleTask side effect on activities above MainActivity is not recorded**
    - File: `android/app/src/main/AndroidManifest.xml:24`
    - Category: Architecture
    - Problem: With `launchMode="singleTask"`, every start of `MainActivity` into its existing task, including a plain tap on the app icon, clears all activities above it in that task. Before this change, an icon tap on a task whose root was the MAIN/LAUNCHER intent only brought the task to the front. Other apps' activities started from the cockpit without NEW_TASK live in the cockpit's task (for example the camera app for note photos, which the manifest's FileProvider comment describes, or a viewer for a Drive file opened in another app). If the user goes home during such an activity and returns through the app icon, that activity is now finished; for the camera, the photo result is cancelled.
    - Why it matters: It is a small, deliberate trade-off of the singleTask fix the task asks for, but it changes visible behavior outside the launcher flow, and nobody reading the board would know about it. Launcher and reminder intents already used CLEAR_TOP, so only the icon-tap path is new.
    - Suggested fix: No code change needed. Record it with `python tasks.py assume and-open-screen-instances "..."` (and optionally one sentence next to the singleTask comment in the manifest), so a human can revisit it if returning via the icon during a camera capture turns out to matter.

## Review conclusion

No material issues found. The singleTask launch mode and the STARTED-gated collectors match the task's fix description, keep the Recents/recreation, login and Back-to-Dashboard rules, and are covered by meaningful Robolectric tests. The parent still has to record the device (`dumpsys`) evidence or a skip reason, and the Gradle and `scripts/check.sh` results.
