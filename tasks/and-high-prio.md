---
title: Android: high prio badge, toggle, sorting and hint
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline, and-high-prio-sort, and-high-prio-badge, and-high-prio-toggle, and-high-prio-capture]
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd,android/app/src/main/java/ch/sonensei/cockpit/capture,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/gtd,android/app/src/test/java/ch/sonensei/cockpit/capture]
prio: 2
lease_until: 
subtasks: and-high-prio-sort, and-high-prio-badge, and-high-prio-toggle, and-high-prio-capture
releases: 1
extended: 
---
## Goal
High prio in the Android task views (SPEC.md §5.3 "High prio display", §5.2 "High prio", §4.5 `!!`), matching the web.

## Acceptance criteria
- [x] Toggle in task detail / task create and in Inbox processing
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): TaskDetailScreen HighPrioSwitch (edit+create), Inbox processing High prio chip; TaskDetailHighPrioViewModelTest/ScreenTest, InboxHighPrioScreenTest, TaskDraftHighPrioTest via cd android && ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> 6257 tests, 0 failures
- [x] A high-prio task shows an icon plus the text "High prio" / "Hohe Priorität" and its age, not color only, in every
  task list, project detail and task detail
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): HighPrioBadgeScreensTest (Robolectric: Inbox row+card, Next, Today, Waiting, Scheduled, Tickler, Someday, Logbook, project detail, task detail: icon + 'High prio · 12 days'), HighPrioBadgeTest de ('Hohe Priorität · seit heute/1 Tag/12 Tage') via ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> pass
- [x] Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (oldest
  `highPrioSince` first), then "New today", then the rest; filters still apply. Project detail keeps its manual order
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): HighPrioListViewModelsTest, NextViewModelHighPrioTest (with filter), TodayViewModelHighPrioTest, InboxViewModelHighPrioTest, ProjectDetailHighPrioOrderTest (manual order kept) via ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> pass
- [x] The more-than-3 hint (SPEC.md §5.2) as a non-blocking snackbar
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): TaskDetailHighPrioScreenTest (long snackbar with Dismiss, form not blocked), InboxHighPrioHintTest (only when count >3) via ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> pass
- [x] Room cache stores `highPrioSince` (schema version bump with migration or the cache's existing
  destructive-fallback policy); cached lists sort the same way offline
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): GtdCacheDatabase v4 + schema 4.json, destructive fallback; HighPrioCacheTest, HighPrioCacheMigrationTest, HighPrioOfflineViewsTest (offline cached lists sort same) via ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> pass
- [x] `CaptureSyntax` preview recognises `!!`
  - verified (2026-12-17 01:08+0100 by dell26/agent-1): CaptureSyntaxTest (standalone !! sets highPrio, Wow!!/a!!b/!!! stay text), CaptureHighPrioSheetTest preview chip via ./gradlew testDebugUnitTest --rerun at 1a66d31fa208362bf8702747c0f53e0295665775 -> pass
- [x] Unit/Robolectric tests for sorting, badge, toggle, hint, `!!`;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-17 01:09+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug at 1a66d31fa208362bf8702747c0f53e0295665775 -> exit 0, 6257 tests 0 failures (fixer + test-writer runs); sh scripts/check.sh on merge with origin/main d1116eaf5 -> all checks passed
  - verified (2026-12-17 01:09+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug at 1a66d31fa -> exit 0, 6257 tests 0 failures (fixer + test-writer runs); sh scripts/check.sh on merge with origin/main d1116eaf5 -> all checks passed
- split by dell26/agent-1: into and-high-prio-sort, and-high-prio-badge, and-high-prio-toggle, and-high-prio-capture. Data layer done and compiles (commit efcb3610a): highPrioSince in model/Room cache v4, highPrioFirst applied to Inbox/Next/Today/Waiting/Scheduled/Tickler. No tests yet. Badge UI, toggle+hint, capture !! split out; the original only integrates and verifies. Once they are done, this task is only integration: merge what is left on wip/and-high-prio (if anything), verify the acceptance criteria end to end, done.
- release by dell26/agent-1: Integration only. wip merged (superseded, no diff). Round-1 code review committed (reviews/and-high-prio/review.md): CR-1 P2 Logbook rows lack HighPrioBadge (LogbookScreen.kt:212), CR-2 P3 German day-0 'heute' vs web 'seit heute', CR-3 P3 hint snackbar duration/dismiss differs inbox vs task detail. Test-writer added 3 test files (committed, unverified - run Gradle) but no tests.md yet. Left: run fixer for CR-1..3, re-run test-writer + code-reviewer on final code, verify 7 criteria (subtasks' evidence covers each), quality.json, done.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on c3609d3d1; criteria verified 7/7
