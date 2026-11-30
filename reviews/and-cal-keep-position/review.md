# Code Review

Date: 2026-11-30

Task: and-cal-keep-position - Android calendar: closing an entry keeps the scroll position (no jump to today)

Scope: committed task changes `git diff d3adeafcb..HEAD -- android` (commits a25a4735e, 2792c8298). Uncommitted edits to the test file by the parallel test-writer were not part of the reviewed scope.

Requirements:
- tasks/and-cal-keep-position.md (acceptance criteria and recorded assumption)
- AGENTS.md project notes (conventions, lint contract)
- Existing code conventions in calendar/agenda and calendar/edit, ui/CockpitShell.kt (tab navigation with saveState/restoreState)

Git range:
- Branch: main
- HEAD: 2792c8298
- Base/start: d3adeafcb0bccb425faabdbb978ef1d0f461130b
- Commits reviewed: 2

Summary: 0 P0, 0 P1, 0 P2, 2 P3

## What was verified (code reading only, Gradle not run as instructed)

- CalendarWithEditor.kt: `rememberSaveableStateHolder()` is called before both early returns, so its slot is stable whether the contact, the editor or the views are shown. `CalendarRoute` is wrapped in `SaveableStateProvider("calendar-views")`; when the views leave the composition their rememberSaveable values (agenda LazyListState and `positionedFrom`, PeriodPager `base` and PagerState, the pager's per-page saved state incl. TimeGrid ScrollState and `positionedFor`, `showCalendars`) are kept in the holder, and the holder itself is saveable, so it also survives a tab switch while the editor is open.
- Reload after closing: `LifecycleResumeEffect` in CalendarRoute runs `refresh()` again on re-entry. `CalendarViewModel.refresh()` keeps `from`/`to`/`occurrences`/`loaded` unless the day changed (agenda) or nothing was loaded, so the infinitely-scrolled agenda range is kept and `shown` stays true; `positionedFrom`/`positionedFor` therefore match and nothing is repositioned. Keyed agenda items keep the position when the reloaded list arrives.
- PeriodPager: `base` is now `rememberSaveable` and the pager uses `rememberPagerState`, so on return the restored page equals `shownPage` and page keys (and thus the per-page grid state) match. `LocalDate` is Serializable, so it is bundle-saveable.
- Spurious `move()` on restore: the settle collector only calls `move` when a scroll ended, a drag started it (`dragFrom != null`) and the page differs from the target. A restored page that differs from the target (fresh view model after process death, or a week start changed while away) has no drag, so the first emission takes the follow branch (`scrollToPage`/`animateScrollToPage`) and the scroll end that follows has `dragFrom == null`. No move is issued. After process death the view model starts in AGENDA, so the restored day/week/month values are only consumed when the user later selects that view, with the same follow-only result.
- Tab switch (CockpitShell `navigateToTopLevel`, restoreState true for Calendar unless it is the start destination): the view model is retained with the back-stack entry, and the saved base/page now match its anchor, so the restored pager is consistent; `key(state.view)` around PeriodPager keeps separate saved values per view (enum keys hash by ordinal). The existing `CalendarSwipeInteractionTest` "a restored screen keeps the period without moving the view model again" covers the same-holder restore. A fresh Calendar view model still starts at today (`anchor = today`, agenda range from today), and the Today button still goes through `goToToday()` with `force = true`; neither path was changed.
- Tests (committed): five Robolectric compose tests drive the real CalendarViewModel and EventEditorViewModel through CalendarWithEditor: agenda beyond the first loaded chunk (back and save, range unchanged after reload), add button over the agenda, week view (period and vertical scroll, entry and add button), birthday contact from the day view, month view. They cover criterion 5 (agenda plus at least one grid view).
- No security, API or schema impact; no logging added; no dependency changes.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | New-event save path is named but not exercised; long press not covered**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditorPositionTest.kt:207`
    - Category: Tests
    - Problem: The test "a new event from the add button, saved or cancelled, keeps the agenda where it was" only closes with `EventEditorTags.CLOSE`; the save of a new event (criterion 3: "saved or cancelled") and a new event opened by long press are not exercised by any round-trip test. `editRepo` has no create stub, so a save would currently not be possible in this test class.
    - Why it matters: The test name claims coverage it does not give; the state preservation itself is path-independent (any `editor.open` replaces the views), so the risk is low, but a regression in the save-then-reload path for new events would go unnoticed.
    - Suggested fix: Either rename the test to say "cancelled", or stub the create call and add the save variant; optionally add one long-press round trip in a grid view.

- [ ] **CR-2 | Restore with a fresh view model (process death) is not tested after base/page became saveable**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt:745`
    - Category: Tests
    - Problem: The previous code deliberately kept `base` and the PagerState non-saveable because "a restored page next to a new base would read as a swipe and move the view model". The change now relies on the `dragFrom` guard to make a restored page that disagrees with a new anchor harmless. That reasoning holds in the current code, but no test restores the pager with a different view-model anchor than the one saved (the existing restoration test reuses the same holder).
    - Why it matters: The safety that the removed comment warned about now rests on an untested interaction between saved state and the settle collector; a later change to that collector could silently reintroduce spurious `move()` calls after a restart.
    - Suggested fix: Add a `StateRestorationTester` case in `CalendarSwipeInteractionTest`: move to another period, set the holder back to today (simulating a new view model), call `emulateSavedInstanceStateRestore()`, and assert that no `move` was recorded and today's page is shown.

## Review conclusion

No material issues found. The two P3 items are optional test improvements.

Note for the parent worker: the working tree currently holds uncommitted additions to the test file (from the parallel test-writer). In that version `import kotlinx.coroutines.CompletableDeferred` sits between the two `io.mockk` imports, which ktlint's lexicographic import ordering will likely reject; run `ktlintCheck`/`ktlintFormat` before committing it, and re-review if the final test file differs materially.
