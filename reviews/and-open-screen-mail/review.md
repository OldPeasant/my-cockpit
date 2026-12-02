# Code Review

Date: 2026-12-02

Task: and-open-screen-mail - Android: launcher intent can open Mail (screen=mail)

Scope: task commit c2930f908 on top of base 3d065cfd8 (`git diff 3d065cfd8..c2930f908`): `launcher/ScreenOpenRequests.kt`, `launcher/ScreenOpenRequestsTest.kt`, `launcher/LauncherShellTest.kt`, `docs/LAUNCHER.md`

Requirements:
- tasks/and-open-screen-mail.md acceptance criteria (primary)
- AGENTS.md project notes and conventions
- Existing code: `dashboard/DashboardScreen.kt` (`destinationFor`), `ui/CockpitShell.kt` (`openAboveStart`, `navigateToTopLevel`), `MainActivity.kt`, `ui/navigation/CockpitDestination.kt`

Git range:
- Branch: main
- HEAD: c2930f908
- Base/start: 3d065cfd884230a2ffd745195df72a6d7d4f145e
- Commits reviewed: 1

Review method: static review only. Bash was not available to this reviewer, and the parent asked not to run Gradle, so the files were read in their current state (which is HEAD c2930f908, working tree clean per the session's git status) instead of through `git diff`. No build, lint or test was run by this review.

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of the acceptance criteria

1. `screen=mail` opens Mail with the same rules:
   - `LauncherScreen.MAIL("mail", CockpitDestination.Mail)` is added to the enum. `CockpitDestination.Mail` is exactly what `WidgetId.destinationFor` returns for the Dashboard Inbox card when there are 0 tasks and unread mail, so both entry points open the same screen.
   - Parsing goes through the same `fromValue` exact-match lookup as the other values. Matching is case-sensitive. The strict checks are unchanged: an unknown or missing value, any other extra, a data URI or a non-string extra all still give null.
   - The shell handles every value in one generic path (`ScreenOpenRequests.requests` -> `take` -> `openAboveStart`). `openAboveStart` pops to the start destination, uses `launchSingleTop` and does not set `restoreState`. Mail is a bottom-bar destination like Calendar (`upcoming`), which already went through this path. Result: Back returns to the Dashboard, and a stack saved on the Mail tab is not restored.
   - `MainActivity` is untouched and handles every value the same way. Login first, reuse through `onNewIntent`, and no reopen on recreate or Recents (`savedInstanceState`/`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`) all apply to `mail` without special cases.
   - The four existing values and their mappings are unchanged.
2. `docs/LAUNCHER.md`:
   - The table lists `mail`, and the example comment lists `"mail"`.
   - The rules say "five values".
   - The recommended launcher rule is described in text and in code. The code returns `mail` only when both parts are `available` and `tasks.count == 0 && unreadMail.count > 0`, otherwise `inbox`. This matches the criterion, including the "`available: false` -> `inbox`" clause.
   - The doc says that `inbox` always opens the GTD Inbox and that the app loads no counts. This matches the goal.
3. Tests:
   - `ScreenOpenRequestsTest` parses `mail` and checks that the set of public values is exactly the five.
   - `LauncherShellTest` covers navigation for `mail` in the shared loop (opens Mail, Back -> start). It also covers `mail` replacing an open Inbox/Notes stack above the start screen with nothing below the start, a repeated `mail` keeping a single entry, and a differently cased `Mail` leaving the start screen.
   - This review did not run the Gradle and `scripts/check.sh` part of the criterion. The parent must record that evidence.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Stale test class comment still says "four public values"**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/launcher/ScreenOpenRequestsTest.kt:15`
    - Category: Quality
    - Problem: The class KDoc reads "Only the four public values of the exported open-screen intent are requests". This commit added a fifth value (`mail`), and the test at line 39 now asserts that exactly five values exist.
    - Why it matters: The comment contradicts the test below it and the contract in `docs/LAUNCHER.md` ("Only these five values are accepted"). That can mislead the next person who changes the value set.
    - Suggested fix: Say "five", or drop the count ("Only the public values ...").

## Review conclusion

No material issues found. The implementation is a small, project-consistent extension of the existing value set, and it reuses the shared shell path that already works for `upcoming`. One cosmetic comment fix is optional. The parent still has to record the Gradle and `scripts/check.sh` evidence for criterion 3.
