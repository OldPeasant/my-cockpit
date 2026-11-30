# Code Review

Date: 2026-11-30

Task: and-cal-keep-position - Android calendar: closing an entry keeps the scroll position (no jump to today)

Scope: round 2, final revision. Committed task changes `git diff 21ffeb3aa HEAD -- android` at HEAD 3bcd0b7e2. Android-touching commits: fa16a590c (fix), 2d0cb94e1 (round-trip tests), 039690f00 (test-writer round 1 incl. TW-1 test), 3bcd0b7e2 (TW-1 fix and CR-1 rename). The other commits in the range only touch `tasks/`/`reviews/` or are the merge of the wip branch. Working tree clean at review time.

Requirements:
- tasks/and-cal-keep-position.md (acceptance criteria 1-5, recorded assumption about the SaveableStateHolder)
- AGENTS.md project notes (conventions, lint contract)
- reviews/and-cal-keep-position/tests.md (TW-1) and fixes.md (TW-1, CR-1 fixed; CR-2 not fixed)
- Existing code conventions in calendar/agenda and calendar/edit

Git range:
- Branch: main
- HEAD: 3bcd0b7e2
- Base/start: 21ffeb3aa
- Commits reviewed: 8 in range (4 change `android/`)

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## What was verified (code reading only; Gradle not run, as instructed)

- CalendarWithEditor.kt: `rememberSaveableStateHolder()` is called before both early returns, so the holder is stable whether the contact, the editor or the views are shown. `CalendarRoute` is wrapped in `SaveableStateProvider("calendar-views")`, so the agenda's LazyListState and `positionedFrom`/`handledToday`, PeriodPager's `base` and PagerState and the per-page grid ScrollState/`positionedFor` are kept while the editor or contact replaces the views (criteria 1-3). The holder itself is saveable, so the state also survives a tab switch while the editor is open.
- Reload after closing: `refresh()` (resume effect of CalendarRoute) keeps `from`/`to`/`occurrences` unless nothing was loaded or the day changed, so the infinitely-scrolled range and `positionedFrom` match and nothing is repositioned; a saved change is reloaded (criterion 4, reload part).
- PeriodPager: `base` is `rememberSaveable` and the pager uses `rememberPagerState`, so the restored page equals `shownPage` and page keys match the saved per-page state. A restored page that differs from the target has no drag (`dragFrom == null`), so the settle collector follows rather than calling `move()`.
- TW-1 fix (3bcd0b7e2): `goToToday()` increments `CalendarUiState.todayRequests` and then calls `show(force = true)` unchanged. The Agenda effect keyed on `(todayRequests, hasItems)` scrolls to item 0 once per press when items exist, with `handledToday` in `rememberSaveable` initialised to the current counter. Checked cases:
  - Same range (scrolled only within the first 30 days): items stay, the effect scrolls to the top. This was the TW-1 defect.
  - Grown range: Today shrinks the range, items are cleared, `positionedFrom` resets and both effects scroll to item 0 once the days arrive (redundant but harmless).
  - Back from the editor/contact: `handledToday` is restored from the holder and equals the counter, so no scroll. This is the main feature, guarded by the new regression test.
  - Today pressed in a grid view, then switch to the agenda: the Agenda is a separate branch of `when (state.view)`, so it is composed fresh with `handledToday` equal to the counter. No unexpected scroll.
  - Process death: a new view model starts at 0 while `handledToday` may restore a higher value. The mismatch scrolls to the top once items arrive, which `positionedFrom` (reset while items are empty) does anyway, and the next press resynchronises the value. No visible defect.
  - The two `state.update` calls in `goToToday()` are synchronous on the main thread; the StateFlow collector is conflated, and even an intermediate emission would only cause an extra scroll to item 0.
- Criterion 4 (fresh start and Today unchanged): a fresh view model still starts at today, and the Today path keeps `force = true`. Tests cover a fresh agenda at today, Today after a round trip in a grown agenda and in a later week, and Today within the first loaded days (TW-1).
- CR-1 (round 1): the test is now named `a new event from the add button, cancelled, keeps the agenda where it was` and matches what it does.
- Tests (CalendarWithEditorPositionTest, 11 Robolectric compose tests) drive the real CalendarViewModel and EventEditorViewModel through CalendarWithEditor. They cover agenda (back and save, including infinitely loaded days), the add button, the week view (period and hour), the day view with a birthday contact, the month view, reload of a change saved meanwhile, and the Today cases. Criterion 5 (agenda plus at least one grid view) is covered by the tests. Whether they fail on the old code and whether the full Android suite and `sh scripts/check.sh` pass must come from the parent's recorded evidence; this review did not run them.
- Import order in the test file is now lexicographic (`io.mockk.*` before `kotlinx.coroutines.CompletableDeferred`). The round-1 note about the import order is resolved.
- No security, API, schema, logging or dependency changes. `CalendarUiState.todayRequests` is a trailing parameter with a default value, so existing constructors are unaffected.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | Restore with a fresh view model (process death) is still not tested after base/page became saveable**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt:756`
    - Category: Tests
    - Problem: Carried over from round 1, not fixed (fixes.md records it as skipped by the parent). The removed comment warned that a restored page next to a new base would read as a swipe. The current code relies on the `dragFrom` guard in the settle collector to make such a restore harmless. That reasoning holds, but no test restores the pager with a view-model anchor that differs from the saved one. The new saveable `handledToday` counter has the same untested restore-with-new-view-model path (harmless today, see above).
    - Why it matters: A later change to the settle collector or the Today effect could quietly bring back spurious `move()` calls or scrolls after a restart.
    - Suggested fix (optional): add a `StateRestorationTester` case in `CalendarSwipeInteractionTest`. Move to another period, reset the holder to today (simulating a new view model), call `emulateSavedInstanceStateRestore()`, and assert that no `move` was recorded and today's page is shown.

## Review conclusion

No material issues found. The single remaining P3 (CR-2) is an optional test improvement; the TW-1 fix and the CR-1 rename are correct in the final revision 3bcd0b7e2.
