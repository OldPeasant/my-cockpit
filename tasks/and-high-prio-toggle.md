---
title: Android high prio toggle and more-than-3 hint
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline, and-high-prio-sort]
prio: 2
parent: and-high-prio
lease_until: 
releases: 0
extended: 
hold: 
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: The user can set and clear high prio on Android (SPEC.md §5.2, §5.3), matching the web.

## Acceptance criteria
- [x] Toggle in task detail / task create and in Inbox processing; it sends `highPrio` to the server (If-Match as usual)
  - verified (2026-12-17 00:25+0100 by dell26/agent-1): Code: TaskDetailScreen HighPrioSwitch (edit+create) and Inbox clarification High prio chip send highPrio (PATCH with If-Match via existing repo path); tests TaskDraftHighPrioTest, TaskDetailHighPrioViewModelTest/ScreenTest, InboxHighPrioRepositoryTest/ScreenTest: cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*' --tests '*Inbox*' --tests '*TaskDetail*' -> 662 tests, 0 failures
- [x] When setting the flag makes more than 3 open high-prio tasks, a non-blocking snackbar hint ("You now have 4 high-prio tasks. Are they all really above everything else?", German too)
  - verified (2026-12-17 00:25+0100 by dell26/agent-1): TaskDetailHighPrioViewModelTest/ScreenTest + InboxHighPrioHintTest: hint snackbar only when count >3 (not at 3, not when already flagged, not on failed count), EN+DE plurals tasks_high_prio_hint; ./gradlew testDebugUnitTest --tests '*HighPrio*' -> pass
- [x] Unit/Robolectric tests for toggle and hint; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-17 00:25+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck lintDebug -> pass; ./gradlew testDebugUnitTest (full, with coverage) -> 6248 tests pass; sh scripts/check.sh -> all checks passed

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 20:12+0100 by dell26/agent-1): Android counts open high-prio tasks for the >3 hint via GET /api/v1/dashboard/summary?sections=highPrio&limit=1 (total); a failed count shows no hint. The create form shows the hint snackbar before it closes (Back closes at once).
- release by dell26/agent-1: Done (commit b68be9610, compiles): TaskDraft.highPrio (+highPrioAllowed/savedHighPrio, off on SOMEDAY/tickler), sent in createRequest and PATCH (field HIGH_PRIO); switch in the task form (TaskDetailTags.HIGH_PRIO_SWITCH); HighPrioCounter (data/HighPrio.kt, dashboard summary total) injected into TaskDetailViewModel as highPrioCount; DetailMessage.HighPrioHint(count) after save/create when count>3; plurals tasks_high_prio_hint EN+DE; create form waits for the hint before closing. LEFT: (1) Inbox processing toggle: add highPrio to Clarification (patchFrom 'highPrio'; keep task value for Someday/Tickler actions), UI chip/switch in InboxScreen clarification, InboxViewModel hint via HighPrioCounter after Processed; (2) Robolectric/unit tests for draft patch/createRequest, VM hint, switch, inbox; (3) ktlintCheck testDebugUnitTest lintDebug + check.sh; (4) test-writer/code-reviewer, verify, done.
- ASSUMPTION (2026-12-16 20:16+0100 by dell26/agent-1): Inbox processing: the High prio chip is saved only with Next/Waiting/Schedule (Someday/Tickler keep the saved value since the server clears it; Done/Trash/Reference/Calendar save no flag); the >3 hint only after such an action succeeds and the item was not flagged before.
- release by dell26/agent-1: Done: Inbox processing High prio chip (Clarification.highPrio, patch only for Next/Waiting/Schedule, InboxViewModel hint via HighPrioCounter, snackbar), task detail/create switch + hint (earlier). Own InboxHighPrioToggleTest passes. Code review round 1 committed (reviews/and-high-prio-toggle/review.md): P1 CR-1 missing TaskDetail tests, P3 CR-2 (form hint Short w/o dismiss), CR-3 (busy until count returns), CR-4 (InboxRepository Someday/Tickler not tested). Test-writer was mid-run: its partial, UNVERIFIED tests are committed in 231aefb64 (TaskDetailHighPrio*Test, TaskDraftHighPrioTest, ...); no tests.md yet. LEFT: run those tests and fix, rerun test-writer (tests.md, coverage) + code-reviewer on final code, fixer for P3s if wanted, ktlintCheck testDebugUnitTest lintDebug + check.sh, verify 3 criteria, quality.json, done.
- release by dell26/agent-1: Done: all toggle/hint code; tests round 2 by test-writer committed (tests.md with coverage; CR-1 and CR-4 covered; HighPrioAgeTest updated for hint plurals). One intentionally FAILING test: TaskDetailHighPrioScreenTest 'a save the server refuses at highPrio shows its problem at the switch' = TW-1 (HighPrioSwitch in TaskDetailScreen.kt ~1351 does not show state.problems[HIGH_PRIO]; add ProblemText under the switch). LEFT: fixer for TW-1 (+ optionally CR-2 snackbar Long+dismiss; CR-3 can be deferred as P3), fixes.md; rerun code-reviewer on final code (review.md is round 1, stale); ktlintCheck testDebugUnitTest lintDebug + check.sh; verify 3 criteria; quality.json; done.
- unhold by Peter Gürtler: Finish only: fix TW-1 (show state.problems[HIGH_PRIO] under HighPrioSwitch, TaskDetailScreen.kt ~1351), rerun code-reviewer on the final code, ktlintCheck testDebugUnitTest lintDebug + check.sh, verify, quality.json, done. CR-2 and CR-3 (P3) are deferred by the owner: record them as accepted, don't fix them.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 79s on df703138f; criteria verified 3/3
