# Fix Report

Date: 2026-11-30

Task: and-cal-keep-position - Android calendar: closing an entry keeps the scroll position (no jump to today)

Scope: current task; findings TW-1 (reviews/and-cal-keep-position/tests.md), CR-1 and CR-2 (reviews/and-cal-keep-position/review.md). Changes limited to android/app/src/{main,test}/java/ch/sonensei/cockpit/calendar.

## Fixed findings

### TW-1 - Agenda Today button does nothing when the agenda has not loaded beyond its first days

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarViewModel.kt`
- `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditorPositionTest.kt` (one regression test added)

Problem:
Confirmed in the code. `goToToday()` calls `show(force = true)`; when the range is unchanged (agenda scrolled only within its first loaded days), the occurrences are kept, so the agenda items never become empty and `state.from` does not change. The Agenda positioning effect is keyed only on `state.from` and `hasItems`, so it never scrolled back to the first day.

Fix:
- `CalendarUiState` gets a `todayRequests: Int = 0` counter; `goToToday()` increments it before calling `show(...)` (behavior of `show` unchanged).
- The Agenda has a second `LaunchedEffect(state.todayRequests, hasItems)` that scrolls to item 0 once per press when items are present. The last handled value is kept in `rememberSaveable`, initialized with the current counter, so the agenda shown again (back from the editor or contact via the SaveableStateHolder, rotation) or first shown after a Today press in another view does not move. Without items the existing `positionedFrom` logic still positions the list when the days arrive.
- Regression test `a Today press already handled does not move the agenda again after closing an entry`: Today pressed, agenda scrolled down again, entry opened and closed, position kept and today's entry not shown. This guards the main feature of the task against a re-scroll caused by the counter.

Validation:
- `android/gradlew -p android ktlintFormat` - Pass (no output)
- `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*calendar*'` - Pass: 661 tests, 0 failures, 0 skipped; includes `Today in the agenda goes back to today from a later day of the first loaded days` (previously failing) and all 11 tests of CalendarWithEditorPositionTest.

### CR-1 - New-event save path is named but not exercised

Files changed:
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditorPositionTest.kt`

Problem:
The test named "a new event from the add button, saved or cancelled, keeps the agenda where it was" only cancels the editor; the repository mock has no create stub, so a save variant is not readily possible.

Fix:
Renamed to `a new event from the add button, cancelled, keeps the agenda where it was` so the name matches what it covers. No save variant added (would need a new create stub; the state preservation is the same path for any close of the editor).

Validation:
- `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*calendar*'` - Pass (test runs under its new name)

## Not fixed

### CR-2 - Restore with a fresh view model (process death) is not tested

Status:
Out of scope for this round (optional P3)

Reason:
The parent worker asked to skip this optional test improvement. The reviewer found no defect in the code, only a missing test for a process-death restore case that is not an acceptance criterion.

## Validation summary

Focused tests:
- `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*calendar*'` - Pass (661 tests, 0 failed; ktlintCheck pass)

Full test suite:
- Not run by the fixer (the parent worker runs the full Android suite, lintDebug and `.taskcheck`).

Lint/type-check/build:
- `android/gradlew -p android ktlintFormat` then `ktlintCheck` - Pass; Kotlin compilation of main and test sources succeeded as part of the test run.

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
1 (CR-2, optional P3, skipped as instructed)

## Final status

All validated findings fixed and validation passed (CR-2 skipped as optional by the parent's instruction).
