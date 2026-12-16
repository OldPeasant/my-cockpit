# Code Review

Date: 2026-12-16

Task: and-high-prio-badge - Android high prio badge

Scope: final revision 2825e774d on top of base fc42e037e (`git diff fc42e037e..2825e774d`): implementation commit 451f4bf1e (code-identical to bf83e4aef, reviewed in round 1) plus test commit 2825e774d (three new test files, test-writer report, round-1 review)

Requirements:
- tasks/and-high-prio-badge.md acceptance criteria and recorded assumption (badge under the title, "High prio · N days", "today" for day 0, calendar days in the device zone)
- SPEC.md §5.2 "High prio" and §5.3 "High prio display"
- AGENTS.md project notes (conventions, lint, feature folders, fictitious test data)

Git range:
- Branch: main
- HEAD: 2825e774d
- Base/start: fc42e037e8c998d2e890409d7ea9ba06a0304575
- Commits reviewed: 2 (451f4bf1e implementation, 2825e774d tests and reports)

Summary: 0 P0, 0 P1, 0 P2, 2 P3

Review method: code read only (Gradle was not run, at the parent's request). Test results are taken from the test-writer report (`reviews/and-high-prio-badge/tests.md`: 34 new tests, full Android unit suite 6169 tests, ktlintCheck and lintDebug passing); `sh scripts/check.sh` is still to be run by the parent.

Production code unchanged since round 1: `git diff --name-only bf83e4aef 2825e774d` lists only the three new test files under `android/app/src/test`, `reviews/and-high-prio-badge/review.md`, `reviews/and-high-prio-badge/tests.md` and `tasks/and-high-prio-badge.md`. No file under `android/app/src/main` changed.

Verified by reading (round 1, still valid):
- `HighPrioBadge` renders icon plus text "High prio · N days" / "Hohe Priorität · N Tage" in error color with bold text, so it is not color only; it renders nothing when `highPrioSince` is null.
- Every view named in criterion 1 is covered: Next and Today via `TaskRow` (TaskListUi.kt:169); Waiting, Scheduled, Tickler, Someday and project detail via `LiveTaskRow` (ListUi.kt:198); Inbox list row (InboxScreen.kt:351), Inbox processing card (InboxScreen.kt:421) and task detail (TaskDetailScreen.kt:447) directly.
- `highPrioAgeDays` counts calendar days in the device zone, clamped at 0.
- English and German strings with `one`/`other` plurals (criterion 2). No secrets, logging or data exposure changes.

Tests against criterion 3 (shown/hidden, label, age, EN and DE), verified by reading:
- Shown: `HighPrioBadgeTest` asserts the badge node and its text for 12 days, 1 day (singular), day 0 ("today") and a future flag ("today", never negative). `HighPrioBadgeScreensTest` renders the real content composables of Inbox list, Inbox processing card, Next, Today, Waiting, Scheduled, Tickler, Someday, project detail and task detail and asserts the badge text in each.
- Hidden: each screens test also renders a normal task in the same list and asserts its badge does not exist; separate tests cover the normal task in the Inbox processing card, task detail, `TaskHeadline` and a bare `HighPrioBadge` (including a check that no "High prio" text appears at all).
- Label and age: asserted as the full accessible text ("High prio · 12 days"). Because the badge uses `clearAndSetSemantics` with the same `text` the visible `Text` renders, this checks the visible label too. The icon is not assertable through semantics; the test-writer recorded this openly.
- Placement: `a Next row shows the badge under the title` checks bounds (badge top below title bottom, inside the row), matching the recorded assumption.
- Age arithmetic: `HighPrioAgeTest` covers midnight boundaries, a zone boundary (Zurich vs UTC vs New York, offsets checked against October 2026 summer time), the 2026-10-25 DST change, future flags, `LocalDate.MIN`/`MAX` clamping and the default zone. The instants used are correct for the stated local times.
- German: `@Config(qualifiers = "de")` tests assert "Hohe Priorität · 12 Tage", "1 Tag" and "heute" on the badge, in a list row and in task detail; `HighPrioAgeTest` parses both resource files and checks the key sets match, German texts are non-blank and translated, and placeholders are kept. Reading `src/main/res` via a relative `File` follows the existing pattern of the other `*StringsTest` classes.
- Test data is fictitious; tests assert behavior through public composables and tags rather than internals; no existing tests were changed or removed.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Some views count the badge age against the wall clock instead of the screen state's today**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:351` (also InboxScreen.kt:421, `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt:447`, and the `LocalDate.now()` default of `LiveTaskRow` at `android/app/src/main/java/ch/sonensei/cockpit/gtd/lists/ListUi.kt:184`, which Someday and project detail (`ProjectTaskList.kt:343`) rely on)
    - Category: Quality
    - Problem: `InboxRow` and `CurrentItem` pass `LocalDate.now()` although `InboxUiState.today` (from the injected `Clock`, InboxViewModel.kt:437) is available and used elsewhere in the same file; task detail, Someday and project detail likewise use the wall clock, while Waiting, Scheduled, Tickler, Next and Today pass `state.today`. The final tests reflect the split: `HighPrioBadgeScreensTest` builds `highPrioSince` from `LocalDate.now()` for Inbox, Someday, project detail and task detail (its `clockToday`), so those assertions depend on the wall clock and could fail if a run crosses midnight between building the data and composing.
    - Why it matters: two sources for "today" in one feature; these views cannot be driven by a test clock, and the corresponding tests are not fully deterministic.
    - Suggested fix: pass the state's `today` (`InboxUiState.today`, `ProjectsUiState.today`, the task detail view model's today, the list state's today for Someday) into the badge and drop the `LocalDate.now()` default of `LiveTaskRow`; then build the tests on the fixed `stateToday`.

- [ ] **CR-2 | Spacer sized via padding instead of width**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/next/HighPrioBadge.kt:72`
    - Category: Quality
    - Problem: `Spacer(Modifier.padding(start = 4.dp))` relies on padding to give an empty spacer its size.
    - Why it matters: it works, but `Modifier.width(4.dp)` states the intent directly and is the usual Compose idiom.
    - Suggested fix: use `Spacer(Modifier.width(4.dp))`.

## Review conclusion

No material issues found. Production code is unchanged since the round-1 review, and the new tests cover criterion 3 (shown/hidden, label, age, English and German) in every view named by criterion 1. The two P3 items are optional cleanups. The parent still has to run `sh scripts/check.sh` and record its result for criterion 3.
