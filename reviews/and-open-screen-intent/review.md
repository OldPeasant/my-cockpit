# Code Review

Date: 2026-12-01

Task: and-open-screen-intent - Android: exported intent to open Today/Inbox/Upcoming/Waiting from other apps

Scope: ad3ef263779ae3857f58ce7f75f64ef1282cebe3..HEAD (code commit "and-open-screen-intent: exported OPEN_SCREEN intent ..."; HEAD was rebased onto board commits during the review, the code diff is identical to 0212a5a2b)

Requirements:
- tasks/and-open-screen-intent.md (acceptance criteria and the three recorded assumptions)
- AGENTS.md project notes (conventions, lint, touches)
- Existing reminder open-request pattern (reminders/ReminderOpenRequests.kt, ui/CockpitShell.kt)

Git range:
- Branch: main
- HEAD: b7e99c1dc87e74b6483968b440377dac2f0c9d96 (same code as 0212a5a2b)
- Base/start: ad3ef263779ae3857f58ce7f75f64ef1282cebe3
- Commits reviewed: 1 code commit (plus board-only assume/verify commits)
- Uncommitted changes: none at review start

Gradle was not run (parent instruction: another helper is running it). Findings are from reading the code.

Summary: 0 P0, 1 P1, 0 P2, 1 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | "upcoming" restores the Calendar tab's saved back stack instead of opening Calendar above the start screen**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt:324` (openAboveStart, BottomBar branch delegating to navigateToTopLevel at line 344)
    - Category: Correctness
    - Problem: Today, Inbox and Waiting are More-section destinations and take the new non-restoring branch. Calendar is a BottomBar destination, so `openAboveStart` calls `navigateToTopLevel`, which navigates with `popUpTo(start) { saveState = true }` and `restoreState = true`. With Navigation 2.9 this restores the entire back stack saved for the Calendar tab, and when Calendar is already current with screens on top of it, it re-saves and restores the current stack. Example: Dashboard -> Calendar -> task detail/search (or a task reminder that pushed Next + task detail on top of Calendar). A launcher `upcoming` request then leaves the user on the restored top entry (task detail, search result, Next), not on Calendar, and Back goes to Calendar rather than to the start screen. The same happens when another tab is current and the Calendar tab was left with a stacked screen.
    - Why it matters: Criterion 3 requires that a running app "goes to that screen ... back returns to the start screen". Criterion 2 also requires the request to never be used to navigate elsewhere or open an item; here the request can surface a previously opened task detail. The shell test only exercises a non-BottomBar target (`inbox`) with an existing stack, so the Calendar path with a saved stack is untested.
    - Suggested fix: Handle all four targets the same way in `openAboveStart`, without restoring tab state, e.g. `navigate(destination.route) { popUpTo(start) { saveState = true }; launchSingleTop = true }` (no `restoreState`) also for Calendar. Check that the Calendar tab's later reselection still works as intended. Add a LauncherShellTest case: Calendar with a stacked screen on top (e.g. a task detail route), then also from another tab, then `upcoming` -> Calendar shown, Back -> start, nothing below the start screen.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | `extras.keySet()` is outside the runCatching guard**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt:48`
    - Category: Security
    - Problem: `parse` wraps `intent.extras` and `getString` in `runCatching`, but `extras.keySet()` unparcels the bundle. On API 29-32 (minSdk 29) unparcelling an extra of an unknown Parcelable/Serializable class throws `BadParcelableException`, so any app can crash MainActivity's onCreate/onNewIntent with a crafted OPEN_SCREEN intent. The guard the author intended is incomplete.
    - Why it matters: Local denial of service of the app through the new exported entry point. Low impact (no data exposure), but the code is meant to be strict and robust on purpose.
    - Suggested fix: Move the key-set check inside the guard, e.g. `val keys = runCatching { intent.extras?.keySet() }.getOrNull() ?: return null`, and add a unit test with an extra that fails to unparcel if Robolectric allows it.

## Notes (verified, no finding)

- Security: the activity was already exported (LAUNCHER filter); the new filter only adds a navigation request. Parsing requires the exact action, no data URI, exactly one `screen` extra, and a case-sensitive whitelisted value mapped by an enum to fixed destinations; nothing is returned to the caller and no item id is accepted. ReminderOpenRequests is checked first and requires its own action, so an OPEN_SCREEN intent cannot open an item.
- Login: the request is a process-wide pending StateFlow taken by the shell's collector only after the shell composes, matching the reminder pattern; a cold start test confirms it stays pending behind the login screen.
- No replay: onCreate ignores the intent when `savedInstanceState != null` or the intent has `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`; both paths are tested in LauncherActivityIntentTest. onNewIntent calls `setIntent` and offers the request.
- Docs: docs/LAUNCHER.md matches the code (action, category, extra, values, package `ch.sonensei.cockpit` without debug suffix, flags, adb example, invalid cases).
- The CockpitShell.kt edit is outside the task's `touches`; it is recorded as an assumption and kept small.

## Review conclusion

Material issues found; fix before completing the task.
