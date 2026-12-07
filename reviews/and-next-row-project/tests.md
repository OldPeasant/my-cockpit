# Test Report

Date: 2026-12-07

Task: and-next-row-project - Android Next/Today rows show the task's project

Scope: base c29c118a8577a882b24532c3fe588da9e342b658, implementation commit a75e0811023bff224b72a778d771733d963b578f (given by the parent). During testing the parent rebased it to 2fb9bd3b0 (HEAD 463699c2f6de32672418c2b157ed03116c5c9d17 adds only reviews/and-next-row-project/review.md); `git diff a75e0811 2fb9bd3b0 -- android` is empty, so the measured production code is the same as the implementation commit. Production files: the five android files listed under Coverage. No uncommitted production changes.

Requirements:
- tasks/and-next-row-project.md acceptance criteria 1-5
- AGENTS.md / docs/ARCHITECTURE.md "Coverage" (Android: JaCoCo via `createDebugUnitTestCoverageReport`)
- Existing conventions in NextScreenTest, TodayScreenTest, NextViewModelTest, TodayViewModelTest, MailboxPickerUnreadTest (text layout via `SemanticsActions.GetTextLayoutResult`)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/NextRowProjectTest.kt` (new, Compose, 8 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/NextViewModelProjectTitlesTest.kt` (new, unit, 5 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/today/TodayProjectTitlesTest.kt` (new, unit + Compose, 5 tests)

No existing test was changed.

## Tests added or updated

Count: 18

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: a Next row shows the project title before contexts and estimate; a task without a project shows none | NextRowProjectTest: `a task with a project shows its title before the contexts and the estimate` (text, project left of details, same line), `a task without a project shows no project`, `a task with only a project shows the project alone in its details line`, `a project shows next to the due date`, `the checkbox of a row with a project still completes the task` | `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` | Pass |
| AC2: Today shows the project the same way | TodayProjectTitlesTest: `a Today row shows its project, a row without or with an uncached project shows none`, `renaming a project in the cache updates the Today row through the view model`, plus the three Today view model tests | same | Pass |
| AC3: a long project title is ellipsized, contexts/estimate stay in view, details line stays one line | NextRowProjectTest: `a long project title is ellipsized on one line while contexts and estimate stay in view` (1 line, maxLines 1 with Ellipsis overflow, project box narrower than the title's intrinsic width, details text not cut and inside the row, project left of details on the same line); the short-title test asserts a short title is not cut | same | Pass (see note under Unable to test about the drawn ellipsis glyph) |
| AC4: renaming a project updates the rows | NextViewModelProjectTitlesTest `renaming a project updates its title`; NextRowProjectTest `a renamed project updates the row`; TodayProjectTitlesTest `every cached project has its title, also a completed one, and a rename updates it`, `renaming a project in the cache updates the Today row through the view model` | same | Pass |
| AC4: a project not in the cache shows no project and no placeholder id | NextRowProjectTest `a task whose project is not cached shows no project and no id`; NextViewModelProjectTitlesTest `a project gone from the cache loses its title`; TodayProjectTitlesTest row test (task with uncached project id) and view model flow test (project dropped from cache removes the label) | same | Pass |
| Titles for every cached project regardless of status (implementation choice, so tasks of on-hold/completed projects still show it) | NextViewModelProjectTitlesTest `every cached project has its title, whatever its status, while only active ones can be chosen`; TodayProjectTitlesTest completed-project case | same | Pass |
| Lists do not wait for projects; no projects source means no titles | `the tasks show before the projects are loaded, without titles`, `without a projects source there are no titles` (Next and Today) | same | Pass |
| AC5: tests cover row with project, without project, long title; android check and `sh scripts/check.sh` pass | all of the above | `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`; `sh scripts/check.sh` | Pass |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.next.NextRowProjectTest' --tests 'ch.sonensei.cockpit.gtd.next.NextViewModelProjectTitlesTest' --tests 'ch.sonensei.cockpit.gtd.today.TodayProjectTitlesTest'`

Result:

Pass (18 tests). Earlier iterations failed only because of test-side assumptions about Robolectric text measurement and ktlint formatting; those were test fixes, not production defects.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` (2026-12-07 07:01:47Z to 07:06:35Z)

Result:

Pass (BUILD SUCCESSFUL in 4m 48s).

## .taskcheck

Result:

Pass: `sh scripts/check.sh` printed "== all checks passed" (tfp gate tests 22 OK, server ktlint + tests, web eslint + 5248 vitest tests + build, android ktlint + unit tests + lint), run 2026-12-07 around 07:07-07:10Z with the new tests in the working tree.

## Bugs found

None. No production defect was found.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured. Method: added/modified lines from `git diff -U0 c29c118a 2fb9bd3b0 -- android/app/src/main`, intersected with JaCoCo `line` elements of report.xml (lines without a JaCoCo entry, such as comments, imports and declarations without bytecode, are not counted). Result: 25/25 executable changed lines covered (100%), branches on those lines 16/16 (100%).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-next-row-project; base c29c118a8577a882b24532c3fe588da9e342b658; measured HEAD 463699c2f6de32672418c2b157ed03116c5c9d17; task-owned code commit 2fb9bd3b0 (rebased a75e0811, identical android diff), as given by the parent and checked with git log/diff.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 463699c2f plus three untracked test files, sha256 NextRowProjectTest.kt 304cece6e938a77be48b1aa05756e78853f5c062f634907b404325060171dccd, NextViewModelProjectTitlesTest.kt a5c586e543e91260d43182f71c14849292276bf30a851655d4d8fb4ffe3b14b6, TodayProjectTitlesTest.kt 6bdc2a4e52710ae5c87be1daf493f87dc82f1d927e637b1ce097162889e01bed (same hashes before and after the measurement).
- Exact included files: android/app/src/main/java/ch/sonensei/cockpit/gtd/next/NextScreen.kt, .../gtd/next/NextViewModel.kt, .../gtd/next/TaskListUi.kt, .../gtd/today/TodayScreen.kt, .../gtd/today/TodayViewModel.kt. No renamed, deleted or excluded production files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `./gradlew createDebugUnitTestCoverageReport` in `android/`; full debug unit test suite. The test task was up to date from the full `ktlintCheck testDebugUnitTest lintDebug` run just before (same inputs, run 07:01:47Z-07:06:35Z), so the report was generated from that run's execution data.
- Run start/completion time and exit status: 2026-12-07 07:06:46Z to 07:06:50Z, BUILD SUCCESSFUL (exit 0).
- Generated report paths and report hashes/run identifier: android/app/build/reports/coverage/test/debug/report.xml, sha256 09e14b9d34cbe5789acb1b58229782346abf7905900c31abf2ce6abf83ea0d3f, written 07:06:50Z.
- Evidence outputs are fresh and inputs stayed unchanged: yes (report timestamp from this run; test file hashes unchanged; production files unchanged since the commit).
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage). JaCoCo instructions stand in for statements.

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/.../gtd/next/NextScreen.kt` | 3072/3130 (98.1%) | 73/81 (90.1%) | 82/102 (80.4%) | 278/278 (100%) |
| `android/.../gtd/next/NextViewModel.kt` | 1996/2012 (99.2%) | 136/140 (97.1%) | 105/106 (99.1%) | 218/220 (99.1%) |
| `android/.../gtd/next/TaskListUi.kt` | 1731/1743 (99.3%) | 87/97 (89.7%) | 25/25 (100%) | 136/136 (100%) |
| `android/.../gtd/today/TodayScreen.kt` | 1406/1460 (96.3%) | 78/95 (82.1%) | 22/29 (75.9%) | 113/114 (99.1%) |
| `android/.../gtd/today/TodayViewModel.kt` | 524/524 (100%) | 40/40 (100%) | 29/29 (100%) | 61/61 (100%) |
| Total (summed counters, all 5 scoped files, none missing) | 8729/8869 (98.4%) | 414/453 (91.4%) | 263/291 (90.4%) | 806/809 (99.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TaskListUi.kt:133` (partial branches on the TaskRow signature) | Compose-generated default-parameter/skip branches, not task behavior | Non-material; the new `projects` default is exercised by callers that omit it (other screens) and by Next/Today passing it |
| `TaskListUi.kt:71,90,91,106,107,207,238,261` | Pre-existing banner/opener code, untouched by the task | Outside task scope |
| `NextScreen.kt:77-105,180,398,407`, `NextViewModel.kt:130,137,153,296,305,328,419,420` | Pre-existing code (previews, preset edge cases), untouched by the task | Outside task scope |
| `TodayScreen.kt:53-136` partial/missed lines | Pre-existing Hilt route/preview/compose-generated branches, untouched by the task | Outside task scope |

## Unable to test

- The drawn ellipsis glyph: Robolectric (the project's Compose test runtime) does not shape text like a device, so `isLineEllipsized` reports false even for a cut line. The test instead checks the configuration (maxLines 1, `TextOverflow.Ellipsis`), that the long title's box is narrower than its intrinsic width (cut), that the contexts/estimate text keeps its full intrinsic width inside the row, and that both sit on the same line. A visual check on a device or an instrumented test would confirm the glyph itself; follow-up optional.
- The Hilt `@Inject` constructor wiring of `TodayViewModel` with `ProjectRepository` is executed by the existing suite (line 83 covered) but not asserted specifically by a new test.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found.
