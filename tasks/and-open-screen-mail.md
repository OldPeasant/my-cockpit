---
title: Android: launcher intent can open Mail (screen=mail)
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/launcher,android/app/src/test/java/ch/sonensei/cockpit/launcher,docs/LAUNCHER.md]
prio: 2
lease_until: 
---
## Goal
Requested by the owner (2026-12-02): the custom launcher shows the Inbox section (ToDos + unread mail) from
`GET /api/v1/dashboard/summary`. When the GTD Inbox is empty but there is unread mail, tapping it should open Mail,
like the Android Dashboard's Inbox card does (task `and-dashboard-inbox-to-mail`). Today the launcher can only ask for
`today`, `inbox`, `upcoming`, `waitingOverdue` (`launcher/ScreenOpenRequests.kt`), so it cannot open Mail.

Add a fifth `screen` value `mail`. The launcher decides itself (it already has both counts): 0 Inbox tasks and at
least one unread mail -> `mail`, otherwise `inbox`. The cockpit app does not load counts for this; `inbox` keeps
opening the GTD Inbox.

## Acceptance criteria
- [x] The exported `OPEN_SCREEN` intent accepts `screen=mail` and opens Mail (`CockpitDestination.Mail`, the same
  screen as the Dashboard Inbox card's Mail target), with the same rules as the other values (login first, reuse of
  the running activity, Back returns to the Dashboard, no reopen on recreate/Recents); the four existing values and the
  strict validation (unknown/missing value, extra extras, data URI -> start screen) are unchanged
  - verified (2026-12-02 07:58+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (Robolectric, real MainActivity + CockpitShell): ScreenOpenRequestsTest/LauncherActivityIntentTest/LauncherShellTest/LauncherPendingShellTest cover screen=mail -> CockpitDestination.Mail (cold start across login, onNewIntent reuse, Back to Dashboard, no reopen on recreate/Recents, Mail/MAIL/extra extra rejected); existing four values + invalid-request tests unchanged -> all pass (32 launcher tests, 6025 total, 0 failures)
- [x] `docs/LAUNCHER.md` lists `mail` in the table and the example, and describes the recommended launcher rule
  (`inbox.tasks.count == 0 && inbox.unreadMail.count > 0` -> `mail`, else `inbox`; when a part is
  `available: false`, use `inbox`)
  - verified (2026-12-02 07:49+0100 by dell26/agent-1): grep -n mail docs/LAUNCHER.md -> table row 'mail | Mail', example comment lists "mail", new paragraph + Kotlin snippet: tasks.count == 0 && unreadMail.count > 0 -> mail, else inbox; available:false -> inbox; 'five values' rule
- [x] Unit/Robolectric tests in `android/app/src/test/java/ch/sonensei/cockpit/launcher` cover `mail` (parse and
  shell navigation); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-02 07:58+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> exit 0, 6025 tests 0 failures; launcher tests cover mail parse + shell navigation; sh scripts/check.sh -> all checks passed
- done by dell26/agent-1: `sh scripts/check.sh` passed in 84s on 24b8bd66d; criteria verified 3/3
