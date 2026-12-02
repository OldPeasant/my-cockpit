# Code Review

Date: 2026-12-02

Task: and-open-screen-mail - Android: launcher intent can open Mail (screen=mail)

Scope: full task range `git diff 3d065cfd8..12f2fc550`. The production change is commit 787f8b64f (`launcher/ScreenOpenRequests.kt`, `launcher/ScreenOpenRequestsTest.kt`, `launcher/LauncherShellTest.kt`, `docs/LAUNCHER.md`). The test-writer's commit 12f2fc550 adds tests in `launcher/LauncherActivityIntentTest.kt`, `launcher/LauncherPendingShellTest.kt`, `launcher/LauncherShellTest.kt` and `launcher/ScreenOpenRequestsTest.kt`. This report covers the final revision 12f2fc550. The first round reviewed the production commit under its earlier hash c2930f908, and its findings are kept below.

Requirements:
- tasks/and-open-screen-mail.md acceptance criteria (primary)
- AGENTS.md project notes and conventions
- Existing code: `dashboard/DashboardScreen.kt` (`destinationFor`), `ui/CockpitShell.kt` (`openAboveStart`, `navigateToTopLevel`), `MainActivity.kt`, `ui/navigation/CockpitDestination.kt`

Git range:
- Branch: main
- HEAD: 12f2fc550374c55646c49f37e536bd54c659ea83
- Base/start: 3d065cfd884230a2ffd745195df72a6d7d4f145e
- Commits reviewed: 2 code commits (787f8b64f production plus tests, 12f2fc550 tests plus reports). The rest of the range is task-state commits (claim, heartbeat, verify).

Review method: static review only. The parent asked not to run Gradle. No build, lint or test was run by this review. Working tree was clean at the start of the session.

Summary: 0 P0, 0 P1, 0 P2, 1 P3 (CR-1, now resolved in 12f2fc550)

## Verification of the acceptance criteria

1. `screen=mail` opens Mail with the same rules:
   - `LauncherScreen.MAIL("mail", CockpitDestination.Mail)` is added to the enum. `CockpitDestination.Mail` is exactly what `WidgetId.destinationFor` returns for the Dashboard Inbox card when there are 0 tasks and unread mail, so both entry points open the same screen.
   - Parsing goes through the same `fromValue` exact-match lookup as the other values. Matching is case-sensitive. The strict checks are unchanged: an unknown or missing value, any other extra, a data URI or a non-string extra all still give null.
   - The shell handles every value in one generic path (`ScreenOpenRequests.requests` -> `take` -> `openAboveStart`). `openAboveStart` pops to the start destination, uses `launchSingleTop` and does not set `restoreState`. Mail is a bottom-bar destination like Calendar (`upcoming`), which already went through this path. Result: Back returns to the Dashboard, and a stack saved on the Mail tab is not restored.
   - `MainActivity` is untouched and handles every value the same way (`offerOpenRequest`: reminder first, then screen). Login first, reuse through `onNewIntent`, and no reopen on recreate or Recents (`savedInstanceState`/`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`) all apply to `mail` without special cases.
   - The four existing values and their mappings are unchanged.
2. `docs/LAUNCHER.md`:
   - The table lists `mail`, and the example comment lists `"mail"`.
   - The rules say "five values".
   - The recommended launcher rule is described in text and in code. The code returns `mail` only when both parts are `available` and `tasks.count == 0 && unreadMail.count > 0`, otherwise `inbox`. This matches the criterion, including the "`available: false` -> `inbox`" clause.
   - The doc says that `inbox` always opens the GTD Inbox and that the app loads no counts. This matches the goal.
3. Tests:
   - `ScreenOpenRequestsTest` parses `mail` and checks that the set of public values is exactly the five.
   - `LauncherShellTest` covers navigation for `mail` in the shared loop (opens Mail, Back -> start).
   - After 12f2fc550 there is also explicit `mail` coverage for: the real activity on a cold start behind the login screen, `onNewIntent`, replacing a pending `inbox`, recreate and Recents, case and extra-extra rejection, a pending request taken when the shell first appears, replacing an Inbox/Notes stack, and a repeated `mail` keeping one entry.
   - This review did not run the Gradle and `scripts/check.sh` part of the criterion. The parent must record that evidence.

## Delta review of 12f2fc550 (test-writer additions)

Production code is unchanged by this commit. `git diff --stat 3d065cfd8..12f2fc550` shows `ScreenOpenRequests.kt` changed only in the production commit. Only test files and reports changed.

Correctness of the new tests (checked against `ScreenOpenRequests.kt` and `MainActivity.kt`):
- `ScreenOpenRequestsTest`:
  - The exact-match test covers case, whitespace, plural and prefix variants of `mail`.
  - The extra-data test covers another extra, a data URI and another action. Each one fails a separate guard in `parse`.
  - The offer/take test matches the `MutableStateFlow.compareAndSet` semantics. A later `offer` replaces the pending value, so `take(INBOX)` returns false. An invalid `offer` returns false and keeps the pending value. A second `take` returns false.
  - The new imports (`Uri`, `assertTrue`, `assertFalse`) are present.
- `LauncherActivityIntentTest`:
  - The cold-start case and the `onNewIntent` case mirror the existing `inbox`/`waitingOverdue` tests.
  - The "extended" case puts `ReminderOpenRequests.EXTRA_ITEM_ID` on an `OPEN_SCREEN` intent. `MainActivity.offerOpenRequest` tries reminders first and then screens. Both reject it, so asserting null for both flows is correct.
  - The recreate/Recents test takes the cold-start request, then recreates. A non-null `savedInstanceState` means no re-offer. It then destroys that controller by hand before building a second one with `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`. `tearDown` destroys only the second, so no activity is leaked or destroyed twice. If the first assertion fails, `tearDown` still destroys the first controller.
- `LauncherPendingShellTest`: the new case offers before `setContent`, which matches the cold-start path the existing `upcoming` case already proves. It asserts that the request is taken once and that Back returns to the start screen.
- `LauncherShellTest`:
  - The Inbox/Notes replacement test asserts the route, the displayed tag, the take-once behavior, and that nothing is below the start screen after Back.
  - The repeated-`mail` test shows a single Mail entry: one Back returns to the start screen. If there were a second Mail entry, that Back would land on Mail.
  - The case test matches the existing "invalid request" test.

Flakiness: all new shell tests use `waitForIdle`/`runOnIdle` before reading the route, the same as the existing tests in these classes. There are no timing sleeps and no dependence on test order.

Shared `ScreenOpenRequests` state: this is a process-wide singleton. All four test classes clear it in `@After` (`requests.value?.let { take(it) }`). `LauncherActivityIntentTest` also clears `ReminderOpenRequests`. Each new test starts from the state the previous test's `tearDown` leaves, the same as the existing tests, so no new leak path is introduced.

Minor observation, not a finding: `a mail request replaces an earlier pending inbox request` does not first assert that `INBOX` was pending. The replacement itself is already proven precisely in `ScreenOpenRequestsTest`, and the cold-start `inbox` case is asserted in `a cold start keeps the request across the login screen`, so the gap has no practical effect.

CR-1 status: resolved. `ScreenOpenRequestsTest.kt:15` now reads "Only the five public values ...", which matches the test of the five values and `docs/LAUNCHER.md`.

No new findings in the delta.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [x] **CR-1 | Stale test class comment still says "four public values"** (resolved in 12f2fc550)
    - File: `android/app/src/test/java/ch/sonensei/cockpit/launcher/ScreenOpenRequestsTest.kt:15`
    - Category: Quality
    - Problem: The class KDoc read "Only the four public values of the exported open-screen intent are requests" after the production commit added a fifth value (`mail`). The test below it asserts that exactly five values exist.
    - Why it matters: The comment contradicted the test below it and the contract in `docs/LAUNCHER.md` ("Only these five values are accepted"). That could mislead the next person who changes the value set.
    - Suggested fix: Say "five", or drop the count. Done in 12f2fc550 ("five").

## Review conclusion

No material issues found. The implementation is a small, project-consistent extension of the existing value set, and it reuses the shared shell path that already works for `upcoming`. The test-writer's additions are correct, use the same synchronization as the existing tests, and clean up the shared request state. CR-1 is resolved. The parent still has to record the Gradle and `scripts/check.sh` evidence for criterion 3.
