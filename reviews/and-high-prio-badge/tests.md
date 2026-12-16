# Test Report

Date: 2026-12-16

Task: and-high-prio-badge - Android high prio badge

Scope: task base fc42e037e8c998d2e890409d7ea9ba06a0304575, implementation commit bf83e4aef (code-identical to HEAD 451f4bf1e2e61e4e981e0d9ac26a63e74948b8b0: `git diff bf83e4aef 451f4bf1e` touches only `tasks/and-high-prio-badge.md`). Diff `git diff fc42e037e..451f4bf1e -- android`. No uncommitted production changes; the only uncommitted inputs are the three new test files below (plus `reviews/and-high-prio-badge/`).

Requirements:
- `tasks/and-high-prio-badge.md` acceptance criteria and its recorded assumption (badge under the title, "today" for day 0, age = calendar days in the device zone)
- SPEC.md §5.3 "High prio display" (lines 301-302)
- docs/ARCHITECTURE.md "Coverage"; AGENTS.md conventions (ktlint, fictitious data)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/HighPrioBadgeTest.kt` (new, Robolectric/Compose)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/HighPrioAgeTest.kt` (new, plain JUnit)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/HighPrioBadgeScreensTest.kt` (new, Robolectric/Compose)

## Tests added or updated

Count: 34 (HighPrioBadgeTest 10, HighPrioAgeTest 10, HighPrioBadgeScreensTest 14)

## Requirement coverage

Focused command (F): `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.HighPrioBadgeScreensTest' --tests 'ch.sonensei.cockpit.gtd.next.HighPrioBadgeTest' --tests 'ch.sonensei.cockpit.gtd.next.HighPrioAgeTest' createDebugUnitTestCoverageReport` -> 34 tests, 0 failures. Full command (A): `cd android && ./gradlew createDebugUnitTestCoverageReport` -> 6169 tests, 0 failures.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Badge shown for a high-prio task, label plus age "High prio · 12 days" | HighPrioBadgeTest: `a high-prio task shows the label and its age in days` | F, A | Pass |
| Singular age "1 day" | HighPrioBadgeTest: `one day old reads 1 day, singular`; screens: `Scheduled counts against the list's today` | F, A | Pass |
| Day 0 reads "today" (task assumption) | HighPrioBadgeTest: `flagged today reads today`; screens: `Tickler counts against the list's today` | F, A | Pass |
| Badge hidden for a normal task | HighPrioBadgeTest: `a task that is not high prio shows no badge`, `a Next row of a normal task shows no badge`, `TaskHeadline shows only the title...`; every screens test asserts the plain task has no badge | F, A | Pass |
| German "Hohe Priorität · 12 Tage" / "1 Tag" / "heute" | HighPrioBadgeTest: `German label and plural` (`@Config(qualifiers = "de")`); screens: `German badge in a list row`, `German badge in the task detail` | F, A | Pass |
| Strings in English and German resources (criterion 2) | HighPrioAgeTest: `every badge string exists in English and German`, `the German texts are translated, apart from the shared separator`, `the badge text and the day counts keep their placeholders` | F, A | Pass |
| Age: future `highPrioSince` -> 0, never negative | HighPrioAgeTest: `a flag in the future counts as today, never negative`; HighPrioBadgeTest: `a flag dated in the future (clock behind) reads today...` | F, A | Pass |
| Age: `LocalDate.MIN` -> 0, `LocalDate.MAX` clamped to Int.MAX_VALUE | HighPrioAgeTest: `extreme dates are clamped instead of overflowing` | F, A | Pass |
| Age: calendar days in the zone (midnight boundary, zone boundary, DST, default zone) | HighPrioAgeTest: `whole calendar days...`, `days are calendar days, not 24-hour periods`, `the day boundary is the one of the given zone`, `across the daylight saving change a day still counts once`, `the zone defaults to the device zone` | F, A | Pass |
| Badge under the title in a row | HighPrioBadgeTest: `a Next row shows the badge under the title, counted from the row's today` (bounds check) | F, A | Pass |
| Badge in every list: Inbox, Next, Today, Waiting, Scheduled, Tickler (plus Someday) | HighPrioBadgeScreensTest: `Inbox list`, `Next actions`, `Today`, `Waiting For...`, `Scheduled...`, `Tickler...`, `Someday` | F, A | Pass |
| Badge in project detail | HighPrioBadgeScreensTest: `project detail` | F, A | Pass |
| Badge in task detail | HighPrioBadgeScreensTest: `task detail of a high-prio task`, `task detail of a normal task has no badge` | F, A | Pass |
| Inbox processing card | HighPrioBadgeScreensTest: `Inbox processing card of a high-prio item`, `...of a normal item has no badge` | F, A | Pass |
| Icon plus text, not color only | Text part: all label tests (the badge's accessible description carries the text). The icon itself is hidden from semantics by `clearAndSetSemantics`, so its presence is checked by code inspection only (`HighPrioBadge.kt:73`) | F, A | Pass (text); icon: Not testable through semantics |
| `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` pass (criterion 3) | ktlintCheck; full unit suite (A); lintDebug | `./gradlew ktlintCheck`, A, `./gradlew lintDebug` | Pass (all three, run separately) |
| `sh scripts/check.sh` passes (criterion 3) | - | - | Not run: left to the parent worker (whole-repo check across server/web/android; parent runs it before `done`) |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.HighPrioBadgeScreensTest' --tests 'ch.sonensei.cockpit.gtd.next.HighPrioBadgeTest' --tests 'ch.sonensei.cockpit.gtd.next.HighPrioAgeTest' createDebugUnitTestCoverageReport`

Result:

Pass (BUILD SUCCESSFUL; 3 suites, 34 tests, 0 failures, 0 errors, 0 skipped). `./gradlew ktlintCheck` -> BUILD SUCCESSFUL (after `./gradlew ktlintTestSourceSetFormat` formatted the three new test files only).

## Full test execution

Command:

`cd android && ./gradlew createDebugUnitTestCoverageReport` (runs the whole `testDebugUnitTest`), then `cd android && ./gradlew lintDebug`

Result:

Pass: 518 suites, 6169 tests, 0 failures, 0 errors, 0 skipped (2026-12-16 15:48:26 to 15:52:34 +01:00). lintDebug: BUILD SUCCESSFUL.

## .taskcheck

Result:

Not run (`sh scripts/check.sh` spans server, web and android; the parent worker runs it before `done`). Its Android part (ktlintCheck, testDebugUnitTest, lintDebug) passed above.

## Bugs found

None. No test failed against the implementation.

Observation (not a defect against the criteria, for the parent/reviewer to judge): `SomedayContent`, `ProjectTaskRow` (project detail), the Inbox row and processing card, and the task detail header count the age against `LocalDate.now()`, while Waiting/Scheduled/Tickler/Next/Today use the screen state's `today`. Both are the device's current day in real use, so the shown age is the same except around midnight before a state refresh; tests for those views therefore build `highPrioSince` relative to `LocalDate.now()`.

## Coverage

Status: verified (fresh full-suite run on the final test snapshot).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured from the same JaCoCo XML by intersecting executable `line` elements with the added/modified lines of `git diff fc42e037e..451f4bf1e` (new-file line numbers: HighPrioBadge.kt all lines; InboxScreen.kt 351, 421; ListUi.kt 184, 198; ScheduledScreen.kt 65; TicklerScreen.kt 62; WaitingScreen.kt 105; TaskListUi.kt 169; TaskDetailScreen.kt 447): 46/46 executable changed lines covered (100%). Changed-branch coverage: HighPrioBadge.kt holds all branches the task added, 8/8.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-badge; base fc42e037e8c998d2e890409d7ea9ba06a0304575 (given by the parent); HEAD 451f4bf1e2e61e4e981e0d9ac26a63e74948b8b0, the single task code commit (the parent named it bf83e4aef; same code, rebased); file list from `git diff --stat fc42e037e..bf83e4aef`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 451f4bf1e plus untracked tests, sha256 `HighPrioBadgeScreensTest.kt` a5b2b6fce029776e008474c1493de5880eea18e61028e7c3fdbf8e27669be6f7, `HighPrioAgeTest.kt` c6886b060b8b3c25a4682213dd8d6bd2ebb3e0995f3291552f803f2bbdb4db17, `HighPrioBadgeTest.kt` befafce8769c81909a4430a0354b8f52c924b83078aeb61c1a87534c6eb50b87 (identical before and after the run).
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/gtd/next/HighPrioBadge.kt`, `.../gtd/next/TaskListUi.kt`, `.../gtd/inbox/InboxScreen.kt`, `.../gtd/lists/ListUi.kt`, `.../gtd/lists/ScheduledScreen.kt`, `.../gtd/lists/TicklerScreen.kt`, `.../gtd/lists/WaitingScreen.kt`, `.../gtd/task/TaskDetailScreen.kt`. Excluded: `android/app/src/main/res/values/strings_high_prio.xml` and `values-de/strings_high_prio.xml` (resources, not instrumentable; covered by HighPrioAgeTest string checks and the English/German Compose tests); `tasks/and-high-prio-badge.md` (task metadata). No renames or deletions. All 8 included files were present in the report (none missing).
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); `./gradlew createDebugUnitTestCoverageReport` in `android/`; whole debug unit suite.
- Run start/completion time and exit status: 2026-12-16T15:48:26+01:00 to 15:52:34+01:00, exit 0, BUILD SUCCESSFUL; testDebugUnitTest and createDebugUnitTestCoverageReport both executed (not up-to-date).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 736577a168e744630d8e6fc3655612eb21ac80e8f1019ae70f83264cf89d21cd.
- Evidence outputs are fresh and inputs stayed unchanged: the report was regenerated by this run (task executed, new hash vs. the earlier focused-run report 4f9b7ea8...); test file hashes and `git status` unchanged before/after.
- Final run after latest test additions and production fixes: yes (no production fixes were made; no test edits after the run).

Values below use covered/total (percentage); counters from JaCoCo (statements = INSTRUCTION).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/next/HighPrioBadge.kt` | 335/335 (100.0%) | 8/8 (100.0%) | 6/6 (100.0%) | 36/36 (100.0%) |
| `gtd/next/TaskListUi.kt` | 1750/1762 (99.3%) | 86/97 (88.7%) | 26/26 (100.0%) | 136/136 (100.0%) |
| `gtd/inbox/InboxScreen.kt` | 5677/5791 (98.0%) | 175/208 (84.1%) | 118/144 (81.9%) | 468/469 (99.8%) |
| `gtd/lists/ListUi.kt` | 1675/1714 (97.7%) | 68/83 (81.9%) | 39/46 (84.8%) | 157/157 (100.0%) |
| `gtd/lists/ScheduledScreen.kt` | 394/413 (95.4%) | 17/26 (65.4%) | 10/10 (100.0%) | 39/39 (100.0%) |
| `gtd/lists/TicklerScreen.kt` | 246/352 (69.9%) | 7/20 (35.0%) | 6/8 (75.0%) | 27/35 (77.1%) |
| `gtd/lists/WaitingScreen.kt` | 1160/1186 (97.8%) | 65/74 (87.8%) | 23/24 (95.8%) | 96/97 (99.0%) |
| `gtd/task/TaskDetailScreen.kt` | 10592/12455 (85.0%) | 337/451 (74.7%) | 230/316 (72.8%) | 823/911 (90.3%) |
| Aggregate (summed counters, 8 files, none missing; 2 resource XML files excluded) | 21829/24008 (90.9%) | 763/967 (78.9%) | 458/580 (79.0%) | 1782/1880 (94.8%) |

The focused run alone (only the 34 new tests) gave HighPrioBadge.kt 335/335 statements, 8/8 branches, 36/36 lines and covered every changed wiring line in the other seven files.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TicklerScreen.kt`, `TaskDetailScreen.kt`, `ScheduledScreen.kt` and others: lines/branches outside the task's changed lines | Pre-existing behavior (route wiring, older UI branches) unrelated to the badge | Not in this task's scope; every line the task changed is covered (46/46) |
| `HighPrioBadge.kt:73` icon | "icon plus text, not color only" | Executed (line covered) but not assertable: `clearAndSetSemantics` hides the icon from the semantics tree; checked by code inspection |

## Unable to test

- Visible icon of the badge: not observable through Compose semantics (cleared on purpose so a screen reader reads one description); verified by reading `HighPrioBadge.kt`. No follow-up needed unless a screenshot test infrastructure exists later.
- The red error color is not asserted (the requirement is that color is not the only signal, which the text covers).
- `sh scripts/check.sh` not run by the test-writer; the parent worker runs it.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. 34 new tests pass, the full Android unit suite (6169 tests), ktlintCheck and lintDebug pass.
