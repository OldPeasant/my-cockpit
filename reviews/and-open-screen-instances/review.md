# Code Review

Date: 2026-12-02

Task: and-open-screen-instances - Android: launcher/reminder open requests land in a hidden MainActivity (singleTask + lifecycle-aware)

Scope: the task's final revision 5d1688da7 on top of base 6bd8208a6 (`git diff 6bd8208a6..5d1688da7 -- android docs`). It has two code commits. The first review covered commit 275e477be: `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`, `docs/LAUNCHER.md`, and the new `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherStoppedShellTest.kt`. This delta review covers commit 5d1688da7 (`git diff 275e477be 5d1688da7 -- android`), where the test-writer added 4 tests and 2 helpers to `LauncherStoppedShellTest.kt` and changed no production code. The other files in 5d1688da7 (`reviews/`, `tasks/`) are reports and board data and were not reviewed as code.

Requirements:
- tasks/and-open-screen-instances.md (goal, fix description, acceptance criteria)
- AGENTS.md project notes and conventions
- Existing code read for context: `MainActivity.kt`, `auth/CockpitRoot.kt`, `launcher/ScreenOpenRequests.kt`, `reminders/ReminderOpenRequests.kt`, `reminders/ReminderNotifier.kt`, `ui/CockpitShell.kt` (the `open`, `openAboveStart` and nav host helpers), `gtd/task/TaskNavigation.kt` (`TaskRoutes`), `gtd/task/TaskDetailScreen.kt`, `launcher/LauncherActivityIntentTest.kt`, `launcher/ScreenOpenRequestsTest.kt`, `android/.editorconfig`, `gradle/libs.versions.toml`

Git range:
- Branch: main
- HEAD: 5d1688da7 (final reviewed revision)
- Base/start: 6bd8208a6fb0ac72e45ce7e8ce901c5659fbe268
- Commits reviewed: 2 code commits (275e477be, then 5d1688da7 as a delta)

Review method: static review only. For the first commit, shell commands were not permitted, so the review was based on reading the changed files in full. For this delta, the exact diff `275e477be..5d1688da7` and the full test file at 5d1688da7 were read, and every production symbol the new tests rely on was checked. No Gradle, lint or tests were run, because the parent worker is running Gradle. The parent must record those results and the `tasks.py verify` evidence.

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of the acceptance criteria

1. `MainActivity` is `singleTask` (`AndroidManifest.xml:21-24`). With singleTask, Android always reuses the one instance in the app's task, clears the activities above it and delivers the new intent through `onNewIntent`, whatever flags the caller sets. `MainActivity.onNewIntent` calls `setIntent` and `offerOpenRequest`, so every `screen` value (and every reminder) reaches the single instance. The device part of this criterion (`dumpsys activity activities`) cannot be checked statically. The parent must run it or skip it with a reason.
2. Requests are taken only while at least STARTED (`CockpitShell.kt:112-133`). Both collectors run inside `lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED)` and use `androidx.lifecycle.compose.LocalLifecycleOwner` (lifecycle 2.11.0). `lifecycle-runtime-compose` is already a dependency, because `CockpitRoot` uses `collectAsStateWithLifecycle`. `CockpitRoot` composes `CockpitShell` directly in the activity's composition, outside any `NavBackStackEntry`, so the owner is the activity, which is the intended scope. When the collector stops, the StateFlow keeps the pending value. When the activity starts again, the StateFlow replays the value and `take` (compareAndSet) gives it to exactly one caller.
3. Existing rules:
   - Recents and recreation: `MainActivity.onCreate` still offers a request only when `savedInstanceState == null` and `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` is not set. With singleTask, relaunching a live task from Recents does not call `onNewIntent`, and a restore after process death has a saved state, so nothing reopens.
   - Login: the shell is not composed while logged out, so the request stays pending. After login, the shell is composed while the activity is RESUMED and takes it. Unchanged.
   - Back to Dashboard: `openAboveStart` is unchanged. `MainActivity` is the task root, so Back from the Dashboard leaves the app as before.
   - Reminders: `ReminderNotifier.openItemIntent` (NEW_TASK | CLEAR_TOP | SINGLE_TOP) targets `MainActivity` explicitly, so the request reaches the single instance through `onNewIntent` (running app) or `onCreate` (cold start). For a stopped activity, `onNewIntent` runs before `onStart`, and the collectors only run from STARTED, so the request is offered first and taken right after the activity becomes visible.
   - `ShareActivity` and `CaptureActivity` keep `taskAffinity=""` and are unchanged, as the task says.
4. Tests: `LauncherStoppedShellTest` checks:
   - the parsed launch mode;
   - a screen request and a reminder request offered while the shell's activity is moved to CREATED: each stays pending, the route stays the start screen, and the request is taken once after the activity moves back to RESUMED;
   - every `LauncherScreen` value opening its destination in a running shell.

   With the earlier plain `LaunchedEffect`, the two stopped-shell tests would fail, so they are real regression tests. The existing `LauncherActivityIntentTest` covers the `onNewIntent` path with a running activity (`a request while the app runs is handed on through onNewIntent`, `a mail request while the app runs ...`). The four tests added in 5d1688da7 are reviewed in the "Delta review" section below. This review did not run the suites.
5. `docs/LAUNCHER.md:72-79`: `0x34000000` is correct (FLAG_ACTIVITY_NEW_TASK 0x10000000 + FLAG_ACTIVITY_SINGLE_TOP 0x20000000 + FLAG_ACTIVITY_CLEAR_TOP 0x04000000). The adb example, the note about starting without the flags, the single-instance paragraph and the `dumpsys` hint are present. The Kotlin example and the flag explanation above it match the manifest.
6. Gradle and `scripts/check.sh`: not run by this review. The parent must record that evidence.

## Delta review of 5d1688da7 (test-writer additions)

All four new tests match the production behavior, and their assertions are specific enough to fail on a real regression.

- `a task reminder taken after a restart opens the detail above Next`: a TASK reminder maps to `CockpitDestination.Next` (`ReminderOpenRequests.kt:25`), and `taskId` parses the UUID (`:41`). The shell then opens Next and navigates to `TaskRoutes.detail(id)`. The test asserts the route `TaskRoutes.DETAIL` (`"task/{id}"`, `TaskNavigation.kt:47`) and the `ARG_ID` argument, and that Back returns to Next. The test host is a plain `ComponentActivity`, not a Hilt activity, so `TaskDetailScreen` renders nothing (`TaskDetailScreen.kt:129`) and needs no repositories. Other shell tests (`ReminderUiTest`, `CockpitShellSelectionTest`) already rely on this, so it adds no flakiness.
- `a later request while stopped replaces the pending one and only it opens, above the start screen`: `ScreenOpenRequests.offer` overwrites `pending.value` (`ScreenOpenRequests.kt:59`), so `UPCOMING` is pending. `UPCOMING` maps to `CockpitDestination.Calendar` (`:19`). After the restart, the test checks that Back reaches the start screen and that there is no entry below it. This proves the replaced `INBOX` request was not opened as well, and that `openAboveStart` keeps only the start screen below. The test is meaningful.
- `stopping and starting again does not reopen a request that was already taken`: this guards against a replay after a restart (for example a collector that reads without `take`, or a `take` that does not clear). It would also pass with the old `LaunchedEffect`, so it does not cover the STARTED gate itself, but that is not its purpose.
- `a paused but still started shell takes a request`: moving from RESUMED to STARTED only pauses the activity. The test confirms that a paused but visible activity (for example one behind a dialog) still takes requests, because the gate is STARTED and not RESUMED. `waitingOverdue` maps to `CockpitDestination.Waiting` (`ScreenOpenRequests.kt:20`).
- Flakiness: the new tests use the same patterns as the existing ones: Robolectric `scenario.moveToState` followed by `waitForIdle`, reading nav state through `runOnUiThread`, and resetting the global request singletons in `@After`. They have no timing waits, sleeps or ordering dependencies between tests. The fictitious UUIDs (`...4a6c`) differ from the existing ones.
- Conventions: the longest new line (the `assertFalse` with `previousBackStackEntry`) is about 129 characters, within ktlint_official's limit of 140 (`android/.editorconfig` sets no other limit). The imports `TaskRoutes` and `assertFalse` are both used. The new `screenRequest` helper is used only by the new tests, while the older tests still build the same intent inline. That is a small inconsistency with no engineering impact, so it is not reported as a finding. The lint result itself comes from the parent's Gradle run.

No new findings come from the delta.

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
    - Problem: With `launchMode="singleTask"`, every start of `MainActivity` into its existing task clears all activities above it in that task. This includes a plain tap on the app icon. Before this change, an icon tap on a task whose root was the MAIN/LAUNCHER intent only brought the task to the front. Activities of other apps that the cockpit starts without NEW_TASK live in the cockpit's task. Examples are the camera app for note photos, which the manifest's FileProvider comment describes, or a viewer for a Drive file opened in another app. If the user goes home during such an activity and comes back through the app icon, that activity is now finished. For the camera, the photo result is cancelled.
    - Why it matters: This is a small, deliberate trade-off of the singleTask fix the task asks for. However, it changes visible behavior outside the launcher flow, and nothing on the board records it. Launcher and reminder intents already used CLEAR_TOP, so only the icon-tap path is new.
    - Suggested fix: No code change is needed. Record it with `python tasks.py assume and-open-screen-instances "..."`, and optionally add one sentence next to the singleTask comment in the manifest, so a human can revisit it if returning through the icon during a camera capture turns out to matter.

## Review conclusion

No material issues found. The final revision 5d1688da7 includes the test-writer's four additional tests. The singleTask launch mode and the STARTED-gated collectors match the task's fix description and keep the Recents/recreation, login and Back-to-Dashboard rules. Meaningful Robolectric tests cover them, now including the task-reminder detail path, a request replaced while stopped, no replay after a restart, and a paused but started shell. The parent still has to record the device (`dumpsys`) evidence or a skip reason, plus the Gradle and `scripts/check.sh` results.
