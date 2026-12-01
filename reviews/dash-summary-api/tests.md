# Test Report

Date: 2026-12-01

Task: dash-summary-api - Dashboard summary endpoint for external clients (launcher)

Scope: round 2 on the final code. Base `cca18ee181b0a75b8f9a0722b4014c1b23e61934` (`git merge-base HEAD origin/main`),
measured HEAD `fcb92bd785de3acc31c8780e13dec8b428f4f102`, task commits f094af526, 5c26d4f88, 5343c60d1, 72c9c294c,
e42201b25, 2e7b950de, 78ea235c0, fcb92bd78 (`git log cca18ee18..HEAD`). Since round 1 the fixer changed
`DashboardSummaryService.kt` (CR-2: the overdue flag of a Today task comes from the query that returned it) and
`docs/LAUNCHER.md` (CR-1), see `reviews/dash-summary-api/fixes.md`. Production code in scope:
`server/src/main/kotlin/ch/sonensei/cockpit/dashboard/{domain/DashboardSummaryService.kt,api/DashboardSummaryController.kt,api/DashboardSummaryDtos.kt}`.
Uncommitted input: the new test file `DashboardSummaryServiceTests.kt` (this round).

Requirements:
- `tasks/dash-summary-api.md` acceptance criteria and its recorded assumption (partial failure = `available: false`,
  HTTP 200; sections not asked for are null; limit 0..50, default 5, out of range 400; unread mail = unseen cached
  messages in INBOX-role folders)
- `reviews/dash-summary-api/review.md` finding CR-2 and `reviews/dash-summary-api/fixes.md`
- `web/src/app/features/dashboard/dashboard-data.ts` (reference rules named by the criteria)
- `docs/ARCHITECTURE.md` "Coverage"; `AGENTS.md`; parent instructions for round 2

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryServiceTests.kt` (new this round, uncommitted)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryWebTests.kt` (round 1, committed, unchanged)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryPartialFailureWebTests.kt` (round 1, committed, unchanged)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryAuthWebTests.kt` (round 1, committed, unchanged)

## Tests added or updated

Count: 2 added this round (24 dashboard tests in total: 17 DashboardSummaryWebTests, 3
DashboardSummaryPartialFailureWebTests, 2 DashboardSummaryAuthWebTests, 2 DashboardSummaryServiceTests).

The new DashboardSummaryServiceTests is a plain JUnit + MockK unit test (no Spring context, so it adds about 3 s). It
constructs `DashboardSummaryService` with mocked `TaskService`, `CalendarEventService`, `HabitService` and
`SettingsService` and a fixed clock at 2026-03-04T22:59:59Z (23:59:59 in Europe/Zurich). The mocked OVERDUE query
returns a task due on 2026-03-04, which is what the real `TaskService` returns when its own clock read falls after
the owner's midnight. This reproduces the CR-2 race deterministically, which the integration tests cannot do because
the service and `TaskService` read the same test clock.

- `a task the overdue query returns is overdue even when it is due on the summary's date`: the task gets
  `overdue = true` and is listed before the TODAY-query task, which gets `overdue = false`. Before the fix the flag was
  `dueDate.isBefore(today)`, which is false for this task, so this test documents the regression (it was not run
  against the pre-fix revision, because production code must not be modified here; the expectation follows from the
  removed line in fcb92bd78).
- `a task both queries return is listed once, as overdue`: dedup by task id keeps the overdue entry; total 1.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| today: overdue first, then due today; open only; dedup; no undated, future, done or tickler tasks; items carry id, title, list, dueDate, overdue | `today lists open overdue tasks first, then tasks due today, without undated, future, done or tickler ones` | `cd server && ./gradlew ktlintCheck test --tests 'ch.sonensei.cockpit.dashboard.*' jacocoTestReport` | Pass |
| CR-2: the overdue flag follows the query that returned the task, also across the owner's midnight; dedup keeps the overdue entry | `a task the overdue query returns is overdue even when it is due on the summary's date`; `a task both queries return is listed once, as overdue` | same | Pass |
| today: event occurrences of the local day, all-day and recurring included, cancelled excluded, sorted by start, no description | `today's events are the occurrences of the local day, all-day and recurring included, cancelled left out, by start` | same | Pass |
| today: habits due today with done/total, archived and not-due excluded | `today counts the habits due today and how many are done, archived and not-due ones left out` | same | Pass |
| inbox: open Inbox task count; unread mail 0 and available with no accounts | `inbox counts open Inbox tasks, and 0 unread mail when no account exists` | same | Pass |
| inbox: unread = unseen messages in INBOX-role folders of all accounts | `unread mail counts unseen cached messages in the Inbox-role folders of all accounts` | same | Pass |
| upcoming: now to midnight 7 local days ahead, cancelled excluded | `upcoming lists occurrences from now to midnight seven local days ahead, cancelled left out`; `the upcoming window ends at midnight seven days ahead in the owner's time zone` | same | Pass |
| waitingOverdue: only open WAITING tasks due before today | `waitingOverdue lists only open Waiting For tasks due before today` | same | Pass |
| Time-zone boundary of today/overdue (22:59:59Z vs 23:00Z in Europe/Zurich, same instant with setting UTC); `date`, `timeZone`, `generatedAt` | `today and overdue switch at local midnight in the owner's time zone` | same | Pass |
| No note contents / mail bodies / event descriptions in items | `task items carry no note contents`; description check in the today-events test | same | Pass |
| limit: default 5, totals beyond limit, 0, 50, totals beyond one service page (205 tasks) | `limit caps the items of every part at 5 by default while the totals count all`; `totals count beyond one page of the task service` | same | Pass |
| limit out of range (51, -1, 1000, non-numeric) gives 400 Problem Details | `a limit out of range is a 400 Problem Details` | same | Pass |
| sections: default all; subset returns null for the others; trimming and duplicates | `without sections all four are returned`; `sections limits the response, the others are null` | same | Pass |
| sections: unknown name or empty value gives 400 Problem Details naming the field | `an unknown or empty sections value is a 400 Problem Details` | same | Pass |
| Unauthenticated gives 401; device bearer token works; invalid bearer gives 401 | `requires login`; `a device bearer token reads the summary`; `no credentials or an invalid bearer token is a 401` | same | Pass |
| Partial failure: failed source marks that part `available: false`, 0, no items; rest 200 and intact; failure message not leaked | `a failing mail source marks only the unread mail count unavailable`; `an account whose folders cannot be read marks the unread mail count unavailable`; `failing calendar and habit sources mark their parts unavailable, tasks still load` | same | Pass |
| `cd server && ./gradlew check` passes | whole server suite (5423 tests) plus lint | `cd server && ./gradlew check` | Pass |
| Module reads only through other modules' services | Structural; left to code review | - | Not testable |
| openapi.yaml / generated client regenerated; docs/LAUNCHER.md content | Generation and documentation, outside the test-writer's scope | - | Not testable |
| `sh scripts/check.sh` passes | - | - | Not run: left to the parent worker's `.taskcheck` run (covers web and android too) |

## Focused test execution

Command:

`cd server && ./gradlew ktlintCheck test --tests 'ch.sonensei.cockpit.dashboard.*' jacocoTestReport`

Result:

Pass. BUILD SUCCESSFUL in 30 s, 24 tests, 0 failures, 0 errors, 0 skipped (JUnit XML in
`server/build/test-results/test/TEST-ch.sonensei.cockpit.dashboard.*.xml`). ktlintCheck of main and test sources
passed. A first attempt of the same command failed 2 of the new tests with a test error (the test built `Task`
with a random v4 UUID, which `BaseEntity` rejects as not UUIDv7); the test was fixed to let the entity generate its
id, and the run above is after that fix.

## Full test execution

Command:

`cd server && ./gradlew check`

Result:

Pass. BUILD SUCCESSFUL in 3 min 39 s; 407 test suites, 5423 tests, 0 failures, 0 errors, 0 skipped (summed from
`server/build/test-results/test/TEST-*.xml`); ktlint up to date and passing.

## .taskcheck

Result:

Not run by the test-writer (`sh scripts/check.sh` also runs the web and android parts, which this task does not
touch); the parent worker runs it before `done`.

## Bugs found

None. All 24 dashboard tests and the full server suite pass on HEAD fcb92bd78 plus the new test file.

## Coverage

Status: verified (JaCoCo, focused run on the final revision).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (the files are entirely new in this task, so whole-file coverage equals
coverage of the task's added lines here).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: dash-summary-api; base
  cca18ee181b0a75b8f9a0722b4014c1b23e61934; HEAD fcb92bd785de3acc31c8780e13dec8b428f4f102; commits from
  `git log cca18ee18..HEAD`, file scope from `git diff --stat cca18ee18..HEAD`, matching the task's `touches`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD fcb92bd78 (clean apart from the new test) plus
  sha256 of the inputs, identical before and after both runs: DashboardSummaryService.kt c9e6205a...b3e469,
  DashboardSummaryController.kt 96982d97...ae3308, DashboardSummaryDtos.kt efac679e...ef83,
  DashboardSummaryServiceTests.kt a1d6a995...db4 (final, after the id fix), DashboardSummaryWebTests.kt
  cfc8fbac...c8c, DashboardSummaryPartialFailureWebTests.kt 5c2a5d04...bcd, DashboardSummaryAuthWebTests.kt
  f768b6fc...aec8.
- Exact included files; renamed/deleted/excluded files and reasons: included the three dashboard production files
  above (all measured, none missing from the report); excluded `api/openapi.yaml` and `web/src/app/api/generated/**`
  (generated), `docs/LAUNCHER.md` and `reviews/**` (documentation). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via the project's `jacocoTestReport`
  task (Gradle 9.8.1); `./gradlew ktlintCheck test --tests 'ch.sonensei.cockpit.dashboard.*' jacocoTestReport` in
  `server/`; selection = the four dashboard test classes.
- Run start/completion time and exit status: 2026-12-01 about 17:07:00 to 17:07:32 +01:00 (test suites started
  16:07:04Z, `build/jacoco/test.exec` written 17:07:30.37, XML report 17:07:32.05); BUILD SUCCESSFUL, exit 0.
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml`,
  sha256 7cc1672f40da1329d790f288eb9faec7aa96b773c4273e5ab27022428391137e; counters read from the `package` and
  `sourcefile` elements for `ch/sonensei/cockpit/dashboard/{api,domain}`.
- Evidence outputs are fresh and inputs stayed unchanged: the test task re-executed (its input, the test sources,
  changed), the exec file and report timestamps are from this run, and the input hashes were unchanged afterwards.
  The later `./gradlew check` did not re-run `jacocoTestReport`.
- Final run after latest test additions and production fixes: yes (after fcb92bd78 and the final new test file).

Values below use covered/total (percentage). JaCoCo has no separate statement counter; instructions are shown in
its place.

| Changed file | Instructions | Branches | Methods | Lines |
|---|---:|---:|---:|---:|
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt` | 824/831 (99.2%) | 24/26 (92.3%) | 54/55 (98.2%) | 110/110 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryController.kt` | 163/163 (100%) | 20/20 (100%) | 4/4 (100%) | 16/16 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryDtos.kt` | 606/606 (100%) | 8/8 (100%) | 61/61 (100%) | 132/132 (100%) |
| Aggregate (summed counters, all 3 files, none excluded or unmeasured) | 1593/1600 (99.6%) | 52/54 (96.3%) | 119/120 (99.2%) | 258/258 (100%) |

Per package: `dashboard/api` 769/769 instructions, 28/28 branches, 148/148 lines; `dashboard/domain` 824/831
instructions, 24/26 branches, 110/110 lines. Compared with the parent's pre-fix run (domain 25/28 branches), the
CR-2 fix removed the `checkNotNull(dueDate)` branch pair, and the remaining gap is the one below.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `DashboardSummaryService.kt:186` - 2 of 6 branches, 7 instructions, 1 synthetic lambda method: the `?.` null paths of `it.startDate?.atStartOfDay(zone)?.toInstant()` in the occurrence sort key | Sorting an occurrence that has neither `start` nor `startDate`; the calendar module always sets one of them (timed or all-day), so this is a defensive null path with no reachable behavior | Justified gap, no test added: reaching it needs a hand-made `Occurrence` that the calendar service never produces |
| `DashboardSummaryService.kt` failure of the task source (inbox tasks, today tasks, waitingOverdue unavailable) | Partial failure of the GTD source | Lines and branches are covered (the shared `part`/`count`/`limited` paths run through the mail, habit and calendar failure tests); no separate GTD-failure test, as in round 1 |

## Unable to test

- "Reads only through other modules' services" is structural; left to the code review.
- The CR-2 test was not executed against the pre-fix code (that would need a production-code change); its regression
  value is shown by reading the removed expression in fcb92bd78.
- `sh scripts/check.sh` was not run by the test-writer; the parent runs it.

## Summary

Tests added and all validation passed. Two unit tests for the CR-2 behavior were added (24 dashboard tests, all
passing); the full server `./gradlew check` passes (5423 tests); task-scoped JaCoCo coverage on the final revision is
100% lines in all three files and 52/54 branches overall, the remaining gap being an unreachable null path. No
production defects found.
