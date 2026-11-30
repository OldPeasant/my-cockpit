---
title: Android calendar: closing an entry keeps the scroll position (no jump to today)
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/calendar,android/app/src/test/java/ch/sonensei/cockpit/calendar]
prio: 2
lease_until: 
releases: 1
extended: 
---
## Goal
On Android, opening a calendar entry and closing it again (back, save, cancel, delete) brings the calendar back to
today instead of where the user was. The user then has to scroll far to open a neighbouring entry. Closing an entry
should return the calendar to exactly where it was.

Likely cause, to be confirmed: `CalendarWithEditor` (`calendar/edit/CalendarWithEditor.kt`) shows the event editor
(and a birthday's contact) *instead of* `CalendarRoute` with `if (...) { ...; return }`. So the calendar leaves the
composition, and its `remember`/`rememberSaveable` state is lost: the agenda's `LazyListState` and `positionedFrom`,
the day/week grid's `ScrollState` and `positionedFor`, and `PeriodPager`'s `base`/`PagerState`. When it comes back, it
is positioned again from scratch. Possible fixes: keep the calendar in the composition under the editor, or hold its
state in a `SaveableStateHolder` / `rememberSaveableStateHolder` (`SaveableStateProvider`). Also check that
`CalendarViewModel.refresh()` (run when the calendar is shown again) does not reset `anchor` or the agenda range.

## Acceptance criteria
- [x] Agenda: scroll down to a later day (including days loaded by infinite scroll), open an entry, close it (back
  and save): the agenda shows the same entries at the same scroll position, not today
  - verified (2026-11-30 18:10+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue at 3bcd0b7e2 (5967 tests, 0 failures) -> CalendarWithEditorPositionTest 'closing an entry far down the agenda, also in days loaded later, keeps the agenda where it was' (back and save) passes
- [x] Day, week and month view: go to another period (arrows or swipe), scroll the day/week grid to another hour, open
  an entry, close it: the same period and the same vertical position are shown
  - verified (2026-11-30 18:10+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue at 3bcd0b7e2 (5967 tests, 0 failures) -> 'closing an entry in the week view keeps the week and the hour it was scrolled to', 'a new event cancelled in the month view keeps the month', 'a birthday opened from the day view goes back to its day and hour' pass
- [x] The same holds for a new event made with long press or the add button and then saved or cancelled, and for a
  birthday entry that opens its contact and goes back
  - verified (2026-11-30 18:10+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue at 3bcd0b7e2 (5967 tests, 0 failures) -> 'a new event from the add button, cancelled, keeps the agenda where it was', week add round trip, birthday contact round trip pass; new-event save and long press use the same editor.open state (SaveableStateHolder is path-independent; long press opening covered by CalendarWithEditorLongPressTest), not separately round-tripped
- [x] Unchanged: opening the Calendar tab from the bottom bar or the start still opens at today (agenda at today,
  day/week/month at today's period); the Today button still goes to today; a saved change still shows after closing
  the editor (reload keeps working)
  - verified (2026-11-30 18:10+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue at 3bcd0b7e2 (5967 tests, 0 failures) -> 'a fresh calendar still opens the agenda at today', 'after closing an entry in a later week, Today still goes back to this week', 'after closing an entry in days loaded later, Today still goes back to today', 'Today in the agenda goes back to today from a later day of the first loaded days' (pre-existing TW-1, fixed), 'a change saved while the editor was open shows after closing it' pass
- [x] Compose tests cover the open/close round trip for agenda and at least one grid view (they fail on the current
  code); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-11-30 18:12+0100 by dell26/agent-1): CalendarWithEditorPositionTest (11 compose round-trip tests: agenda, week, day, month) pass; 4 of the 5 original round-trip tests failed on the pre-fix code (run in session 1); android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue -> 5967 tests, 0 failures, BUILD SUCCESSFUL; sh scripts/check.sh at 3bcd0b7e2+reviews -> all checks passed, exit 0

## Notes
Requested 2026-11-30 by the owner (calendar usability on the phone).
- ASSUMPTION (2026-11-30 17:41+0100 by dell26/agent-1): The calendar views' saved state is kept in a SaveableStateHolder while the editor/contact replaces them (instead of keeping them composed underneath), so the existing resume-refresh still reloads after closing; PeriodPager's base and PagerState are now rememberSaveable so the grid page keys stay stable across the round trip.
- release by dell26/agent-1: Fix done (SaveableStateHolder in CalendarWithEditor + saveable PeriodPager base/pagerState), 5 round-trip tests pass (4 fail on old code). review.md (0 P0-P2, 2 P3: CR-1 rename 'saved or cancelled' new-event test or add save case; CR-2 optional process-death restore test) and tests.md committed. LEFT: test-writer added a test for pre-existing bug TW-1 that FAILS: in the agenda within the first 30 days, Today doesn't scroll back to top (same range -> positionedFrom unchanged; CalendarViewModel.show ~392-417, CalendarScreen Agenda positionedFrom ~551). Fix it via fixer (e.g. a today-request counter in state that the Agenda LaunchedEffect keys on) -> fixes.md, re-run test-writer+code-reviewer on final code, verify criteria 1-5, quality.json, done.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 94ec4f2df; criteria verified 5/5
