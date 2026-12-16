# Test Report

Date: 2026-12-16

Task: dash-review-high-prio-server - Server: high prio dashboard section and weekly review block

Scope: base 3b18c902a037634137bca0853fdf2cde3a392bce .. HEAD ebb2bc878c03e1a765fdeaf30e74b383dc351f54 (main). Task commits named by the parent: 5276a6fed, da0c0c26d, c972c7c7c (production), 3c5d78e23 (tests from an interrupted earlier test-writer run); ebb2bc878 adds only a review report. Plus uncommitted test-file edits from this run (listed below).

Requirements:
- tasks/dash-review-high-prio-server.md (acceptance criteria and the three recorded assumptions)
- reviews/dash-review-high-prio-server/review.md (CR-2 missing tests, CR-3 50-entry cap)
- docs/ARCHITECTURE.md "Coverage"

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/core/settings/DashboardWidgetsHighPrioTests.kt` (one test added)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardHighPrioWebTests.kt` (ktlint format only, `ktlintTestSourceSetFormat`)
- `server/src/test/kotlin/ch/sonensei/cockpit/review/WeeklyReviewHighPrioWebTests.kt` (ktlint format only)

The tests committed in 3c5d78e23 (DashboardSettingsWebTests, DashboardWidgetsHighPrioTests, DashboardHighPrioServiceTests, DashboardHighPrioWebTests, WeeklyReviewHighPrioWebTests) were run for the first time in this run: all passed. They had 13 ktlint `chain-method-continuation` violations (DashboardHighPrioWebTests.kt lines 205 and 209, WeeklyReviewHighPrioWebTests.kt line 119), which would have failed `./gradlew check`; fixed with ktlintFormat, no assertion changed.

## Tests added or updated

Count: 1 added (`a layout of 49 entries still gets the widget and reaches exactly the limit`), 2 files reformatted. The earlier run's 38 tests in the five files are reviewed and kept.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| C1 highPrio section: open flagged tasks of any list, oldest flag first (ties by id) | DashboardHighPrioWebTests: `highPrio lists the open flagged tasks of any list, oldest flag first`, `tasks flagged at the same instant are ordered by id`; DashboardHighPrioServiceTests: `only flagged tasks of any list, oldest flag first, ties by id`, `reads every page of the task service` | F1 | Pass |
| C1 limit/total, empty, available/failure handling | `limit caps the items while total counts all`, `no flagged task is an empty available part` (web); `limit caps the items, total counts all, limit 0 gives no items`, `no flagged task gives an empty available part`, `a failing task service marks only the high prio part unavailable`, `the section is null and not read when it is not asked for` (service) | F1 | Pass |
| C1 `highPrio` is a valid `sections` value | `sections=highPrio is accepted and returns only that section`, `without sections all five are returned`, `highPrio is a known section key` | F1 | Pass |
| C1 `highPrioSince` on every dashboard task item | `today and waitingOverdue items carry highPrioSince, null when not flagged` | F1 | Pass |
| C2 layout default (empty = clients' default) | `the empty default stays empty`, `dashboard widgets are empty by default and keep the saved order` | F1 | Pass |
| C2 migration: inserted shown after Today, order kept; hidden Today; no Today; already listed shown/hidden | DashboardWidgetsHighPrioTests (insert after today / hidden today / appended / unchanged / look-alike ids / parse trims); DashboardSettingsWebTests: `a stored layout from before the high prio widget gets it shown right after today`, `a stored layout without today gets the high prio widget appended, a stored hidden one stays hidden`, `a saved layout without the widget gets it after today on write, and it survives the next read` | F1 | Pass |
| C2 / CR-3 50-entry cap | `a full layout of 50 entries is not pushed over the limit`, `a layout of 49 entries still gets the widget and reaches exactly the limit` (new), `invalid layouts are still rejected before normalization` (51 rejected), `a saved layout of the maximum 50 entries is kept on the next read` (web) | F1 | Pass |
| C3 review NEXT_ACTIONS highPrio: any list, oldest flag first, full tasks | WeeklyReviewHighPrioWebTests: `the step lists open flagged tasks of any list, oldest flag first, as full tasks`, `tasks flagged at the same instant are ordered by id` | F1 | Pass |
| C3 completed and deleted excluded; empty case | `completed and deleted flagged tasks are left out`, `without flagged tasks the block is an empty array` (review and dashboard) | F1 | Pass |
| C3 separate from stale/next list | `the high prio block is separate from the stale and next list` | F1 | Pass |
| C3 unflag through the normal task update | `unflagging through the normal task PATCH removes the task from the block`; dashboard `unflagging through PATCH highPrio false removes the task from the section` | F1 | Pass |
| C4 openapi/generated regenerated | none (generation check is outside the test suite) | - | Not run: parent verifies via `npm run api:gen` diff |
| C5 `./gradlew check` and `sh scripts/check.sh` | - | `./gradlew ktlintCheck` | ktlint Pass after format; full check and check.sh Not run (time budget; parent runs them) |

Commands:
- F1: `cd server && ./gradlew test --tests '*HighPrio*' --tests '*DashboardSettingsWebTests*' --console=plain -q` (final run after the new test and formatting).

## Focused test execution

Command:

`cd server && ./gradlew test --tests '*HighPrio*' --tests '*DashboardSettingsWebTests*'`

Result:

Pass. Final run (after edits and formatting): DashboardSettingsWebTests 6, DashboardWidgetsHighPrioTests 10, DashboardHighPrioServiceTests 7, DashboardHighPrioWebTests 9, WeeklyReviewHighPrioWebTests 6, plus gtd CaptureParserHighPrioTests 14, HighPrioEdgeCaseWebTests 17, HighPrioWebTests 6 matched by the filter; 0 failures, 0 errors, 0 skipped.

## Full test execution

Command:

`cd server && ./gradlew test --tests '*HighPrio*' --tests '*DashboardSettingsWebTests*' --tests '*DashboardSummary*' --tests '*WeeklyReview*' --tests '*Settings*' jacocoTestReport` (broader affected-module run, before formatting)

Result:

Pass: 21 suites, 210 tests, 0 failures, 0 errors. Full `./gradlew check` not run here (time budget); `./gradlew ktlintCheck` passes.

## .taskcheck

Result:

Not run (time budget of about 15 minutes; parent runs `sh scripts/check.sh` before done).

## Bugs found

None. CR-1 (highPrio not mapped in the response) and CR-3 (cap) are fixed in c972c7c7c; the tests above pass against that code.

## Coverage

Status: verified (scoped to the broader affected-module test selection, not the full suite).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: dash-review-high-prio-server; base 3b18c902a037634137bca0853fdf2cde3a392bce; HEAD ebb2bc878c03e1a765fdeaf30e74b383dc351f54; commits and scope from the parent and `git diff --stat 3b18c902a..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD ebb2bc878 plus uncommitted DashboardWidgetsHighPrioTests.kt sha256 87325d48...1cde65 (coverage run had the new test; formatting of the two other files happened after the coverage run and changes no logic).
- Exact included files: server/src/main/kotlin/ch/sonensei/cockpit/ core/settings/domain/SettingDefinition.kt, core/settings/infra/DashboardSettings.kt, dashboard/api/DashboardSummaryController.kt, dashboard/api/DashboardSummaryDtos.kt, dashboard/domain/DashboardSummaryService.kt, review/api/WeeklyReviewController.kt, review/api/WeeklyReviewDtos.kt, review/domain/ReviewDataService.kt. Excluded: api/openapi.yaml, web/src/app/api/generated (generated), docs/LAUNCHER.md, reviews/ (not code). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo (Gradle jacoco plugin); `./gradlew test --tests '*HighPrio*' --tests '*DashboardSettingsWebTests*' --tests '*DashboardSummary*' --tests '*WeeklyReview*' --tests '*Settings*' jacocoTestReport` in server/.
- Run start/completion time and exit status: completed 2026-12-16 14:43:36 +01:00, exit 0, 210 tests passed.
- Generated report paths and report hashes/run identifier: server/build/reports/jacoco/test/jacocoTestReport.xml, sha256 c0aee7cb45cef33dac1261096ec084e231c1341162ca8672ab813eb1d892b4ad.
- Evidence outputs are fresh and inputs stayed unchanged: report regenerated by this run (timestamp after the test edit); production code unchanged during the run.
- Final run after latest test additions and production fixes: yes for production code and the new test; the later ktlint formatting is whitespace-only and its tests were rerun (pass) without coverage.

Values below use covered/total (percentage).

| Changed file | Instructions | Branches | Methods | Lines |
|---|---:|---:|---:|---:|
| `core/settings/domain/SettingDefinition.kt` | 749/913 (82.0%) | 62/102 (60.8%) | 35/43 (81.4%) | 84/94 (89.4%) |
| `core/settings/infra/DashboardSettings.kt` | 89/89 (100%) | 16/16 (100%) | 5/5 (100%) | 11/11 (100%) |
| `dashboard/api/DashboardSummaryController.kt` | 163/163 (100%) | 20/20 (100%) | 4/4 (100%) | 16/16 (100%) |
| `dashboard/api/DashboardSummaryDtos.kt` | 666/681 (97.8%) | 12/12 (100%) | 65/66 (98.5%) | 146/147 (99.3%) |
| `dashboard/domain/DashboardSummaryService.kt` | 900/907 (99.2%) | 26/28 (92.9%) | 59/60 (98.3%) | 114/114 (100%) |
| `review/api/WeeklyReviewController.kt` | 269/269 (100%) | 12/12 (100%) | 16/16 (100%) | 33/33 (100%) |
| `review/api/WeeklyReviewDtos.kt` | 275/303 (90.8%) | 2/4 (50.0%) | 37/38 (97.4%) | 59/60 (98.3%) |
| `review/domain/ReviewDataService.kt` | 415/440 (94.3%) | 9/12 (75.0%) | 31/33 (93.9%) | 48/49 (98.0%) |
| Aggregate (summed counters, all 8 files, none unmeasured) | 3526/3765 (93.7%) | 159/206 (77.2%) | 252/265 (95.1%) | 511/524 (97.5%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `SettingDefinition.kt`: 19-68, 92, 100-101, 144 and their partial branches | Other setting types (pre-existing, not changed by the task) | Not task behavior; the changed TextList normalize path is fully hit |
| `SettingDefinition.kt`: 111-112 | Synthetic default-argument constructor of TextList (a TextList without normalize) | Non-material: generated default path |
| `DashboardSummaryDtos.kt`: 100, 112-113 | Synthetic default-argument constructor (`highPrioSince = null` default) | Non-material |
| `WeeklyReviewDtos.kt`: 35-36, 77, 84-85 | Pre-existing review DTO null checks and the `highPrio = emptyList()` default constructor | Non-material; the highPrio array is asserted in web tests |
| `DashboardSummaryService.kt`: 193 | Pre-existing calendar occurrence sort branch (all-day start) | Outside task |
| `ReviewDataService.kt`: 59, 61, 108 | Default `staleAfterDays` argument and pre-existing events sort branch | Outside task's high-prio behavior |

## Unable to test

- C4 regeneration of openapi.yaml and web generated files: not a test-suite concern; parent should verify with the documented generation command and an empty diff.
- Full `./gradlew check` and `sh scripts/check.sh`: not run within the time budget; parent must run them.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The parent must commit the three changed test files (one new test, ktlint formatting that `./gradlew check` would otherwise fail on) and run the full check.
