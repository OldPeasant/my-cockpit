# Test Report

Date: 2026-12-01

Task: dash-summary-api - Dashboard summary endpoint for external clients (launcher)

Scope: `git diff 737470af126b3e49ad665e630bb3d92edd5ffcfc..HEAD` (task commits 95d23c766, 5f0da2a74, 1a551ee80,
a1bb93fc7; HEAD at writing f577ff0ea adds only `reviews/`). Production code in scope:
`server/src/main/kotlin/ch/sonensei/cockpit/dashboard/{domain/DashboardSummaryService.kt,api/DashboardSummaryController.kt,api/DashboardSummaryDtos.kt}`.
Generated `api/openapi.yaml`, `web/src/app/api/generated/**` and `docs/LAUNCHER.md` are out of the coverage scope
(generated code and documentation).

Requirements:
- `tasks/dash-summary-api.md` acceptance criteria and the recorded assumption (partial failure = `available: false`,
  HTTP 200; sections not asked for are null; limit 0..50, default 5, out of range 400; unread mail = unseen cached
  messages in INBOX-role folders)
- `web/src/app/features/dashboard/dashboard-data.ts` (reference rules named by the criteria)
- `docs/ARCHITECTURE.md` "Coverage"; `AGENTS.md`
- Parent instructions (test folder, style of `WeeklyReviewWebTests`)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryWebTests.kt` (new)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryPartialFailureWebTests.kt` (new)
- `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/DashboardSummaryAuthWebTests.kt` (new)

## Tests added or updated

Count: 22 (17 in DashboardSummaryWebTests, 3 in DashboardSummaryPartialFailureWebTests, 2 in DashboardSummaryAuthWebTests)

All are SpringBootTest + MockMvc against Postgres (PostgresTestBase). DashboardSummaryWebTests uses the MutableClock
(Wednesday 2026-03-04 09:00 Europe/Zurich) and the real GTD, calendar, habit, settings and mail services; the mail
unread count is fed through the mail repositories as in `MailFolderUnreadCountWebTests`. The partial-failure class
replaces `MailAccountService`, `HabitService` and `CalendarEventService` with relaxed `@MockkBean`s. All data is
fictitious (example.test / example.com addresses, invented titles).

## Requirement coverage

None of the tests below could be executed by the test-writer: Gradle invocations were denied by the sandbox
permission policy for this sub-agent (see "Unable to test"). The Result column therefore says "Not run"; the parent
worker must run the command and record the actual result.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| today: overdue first, then due today; open only; dedup; no undated, future, done or tickler tasks; items carry id, title, list, dueDate, overdue | `today lists open overdue tasks first, then tasks due today, without undated, future, done or tickler ones` | `cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*'` | Not run: Gradle denied for the sub-agent |
| today: event occurrences of the local day, all-day and recurring included, cancelled excluded, sorted by start, no description | `today's events are the occurrences of the local day, all-day and recurring included, cancelled left out, by start` | same | Not run: Gradle denied |
| today: habits due today with done/total, archived and not-due excluded | `today counts the habits due today and how many are done, archived and not-due ones left out` | same | Not run: Gradle denied |
| inbox: open Inbox task count; unread mail 0 and available with no accounts | `inbox counts open Inbox tasks, and 0 unread mail when no account exists` | same | Not run: Gradle denied |
| inbox: unread = unseen messages in INBOX-role folders of all accounts | `unread mail counts unseen cached messages in the Inbox-role folders of all accounts` | same | Not run: Gradle denied |
| upcoming: now to midnight 7 local days ahead, cancelled excluded | `upcoming lists occurrences from now to midnight seven local days ahead, cancelled left out`; `the upcoming window ends at midnight seven days ahead in the owner's time zone` | same | Not run: Gradle denied |
| waitingOverdue: only open WAITING tasks due before today | `waitingOverdue lists only open Waiting For tasks due before today` | same | Not run: Gradle denied |
| Time-zone boundary of today/overdue (22:59:59Z vs 23:00Z in Europe/Zurich, same instant with setting UTC); `date`, `timeZone`, `generatedAt` | `today and overdue switch at local midnight in the owner's time zone` | same | Not run: Gradle denied |
| No note contents / mail bodies / event descriptions in items | `task items carry no note contents`; description check in the today-events test | same | Not run: Gradle denied |
| limit: default 5, totals beyond limit, 0, 50, totals beyond one service page (205 tasks) | `limit caps the items of every part at 5 by default while the totals count all`; `totals count beyond one page of the task service` | same | Not run: Gradle denied |
| limit out of range (51, -1, 1000, non-numeric) -> 400 Problem Details | `a limit out of range is a 400 Problem Details` | same | Not run: Gradle denied |
| sections: default all; subset returns null for the others; trimming and duplicates | `without sections all four are returned`; `sections limits the response, the others are null` | same | Not run: Gradle denied |
| sections: unknown name or empty value -> 400 Problem Details naming the field | `an unknown or empty sections value is a 400 Problem Details` | same | Not run: Gradle denied |
| Unauthenticated -> 401; device bearer token works; invalid bearer -> 401 | `requires login`; `a device bearer token reads the summary`; `no credentials or an invalid bearer token is a 401` | same | Not run: Gradle denied |
| Partial failure: failed source -> that part `available: false`, 0, no items; rest 200 and intact; failure message not leaked | `a failing mail source marks only the unread mail count unavailable`; `an account whose folders cannot be read marks the unread mail count unavailable`; `failing calendar and habit sources mark their parts unavailable, tasks still load` | same | Not run: Gradle denied |
| Module reads only through other modules' services | Not testable by an integration test (structural); left to code review | - | Not testable |
| openapi.yaml / generated client regenerated; docs/LAUNCHER.md | Out of test-writer scope (generation and documentation) | - | Not testable |

## Focused test execution

Command:

`cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*'`

Result:

Not run. Every Gradle invocation from this sub-agent (`./gradlew ...`, `server/gradlew -p server ...`, absolute
path with `--project-dir`) was rejected by the permission policy. The tests were checked statically against the
production APIs they call (constructors, service signatures, the habit module's own `Change` class, Jackson 3
`JsonNode` methods used elsewhere in the test sources), but they have not been compiled.

## Full test execution

Command:

`cd server && ./gradlew check`

Result:

Not run (same reason).

## .taskcheck

Result:

Not run (same reason; `sh scripts/check.sh` runs Gradle).

## Bugs found

No production defects were confirmed, because no test could be executed. Static reading of the three production
files against the criteria and `dashboard-data.ts` found no deviation. Points the parent should watch for when the
tests run:

- `a limit out of range is a 400 Problem Details` also sends `limit=many`; if the global advice answers a
  type-mismatch with something other than 400, that assertion fails and would be a (low severity) input-handling
  finding rather than a test error.
- `upcoming` and `today` event windows assume the calendar's occurrence query excludes an event starting exactly at
  the window end (`Too far`, `Tomorrow`), which matches the existing `WeeklyReviewWebTests` behavior.

## Coverage

Status: unavailable - the coverage command could not be run (Gradle denied for this sub-agent). No previous or
repository-wide numbers are substituted.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: dash-summary-api; base
  737470af126b3e49ad665e630bb3d92edd5ffcfc; HEAD a1bb93fc7070791d283d1096e7e5c9a495bb09b9 for the code (f577ff0ea
  adds only the review report); commits and file scope given by the parent and confirmed with `git log`/`git diff --stat`.
- Source/test snapshot identifier (including uncommitted inputs): untracked test files, sha256
  DashboardSummaryWebTests.kt f3bc5904...eebda, DashboardSummaryPartialFailureWebTests.kt 590c3e6d...e8e99,
  DashboardSummaryAuthWebTests.kt f768b6fc...aec8 (before any ktlintFormat by the parent).
- Exact included files; renamed/deleted/excluded files and reasons: included the three dashboard production files
  above; excluded `api/openapi.yaml`, `web/src/app/api/generated/**` (generated) and `docs/LAUNCHER.md` (documentation).
- Provider/version, command, working directory, and test selection: JaCoCo via `cd server && ./gradlew test
  jacocoTestReport` (filter `--tests 'ch.sonensei.cockpit.dashboard.*'` is enough for these files) - not executed.
- Run start/completion time and exit status: not executed.
- Generated report paths and report hashes/run identifier: none (expected
  `server/build/reports/jacoco/test/jacocoTestReport.xml`, package `ch/sonensei/cockpit/dashboard/{api,domain}`).
- Evidence outputs are fresh and inputs stayed unchanged: not applicable, no run.
- Final run after latest test additions and production fixes: no - no run was possible.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt` | N/A (not measured) | N/A | N/A | N/A |
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryController.kt` | N/A (not measured) | N/A | N/A | N/A |
| `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryDtos.kt` | N/A (not measured) | N/A | N/A | N/A |

Expected reach by design (not a measurement): every branch of the controller (default and explicit limit, out-of-range
limit, null/empty/unknown/valid sections), every section and part of the service including the catch paths of
`part`, `count` and the habit block (partial-failure class), and every DTO mapping (all-day and timed events,
null and non-null sections). The `collect` paging loop is exercised past the first page by the 205-task test.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| all three files | measurement unavailable | Parent to run `cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*' jacocoTestReport` and read the `dashboard` package counters |
| `DashboardSummaryService.kt` failure of the task source (inbox tasks, today tasks, waitingOverdue unavailable) | partial failure of the GTD source | Not tested: it would need a mocked `TaskService`, which leaves nothing real to compare against; the same `part`/`count` code paths are covered by the mail, habit and calendar failure tests |

## Unable to test

- Execution of all 22 tests, `./gradlew check`, `.taskcheck` and JaCoCo coverage: Gradle is denied for this
  sub-agent by the permission policy. Follow-up required: the parent worker runs
  `cd server && ./gradlew ktlintFormat`, then
  `cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*' jacocoTestReport`, fixes any compile or
  lint issue in these test files (test-only), and records the results and per-file JaCoCo counters.
- ktlintFormat on the new files was not run for the same reason; the files follow the server's tab/ktlint_official
  style by hand (alias import last, lines under 140 characters).
- "Reads only through other modules' services" is structural and is left to the code review.

## Summary

Testing is blocked by missing infrastructure access: tests were written for every testable acceptance criterion, but
the sub-agent could not run Gradle, so neither the tests nor coverage were executed, and no production defect is
confirmed. The parent must run the focused tests and coverage before relying on this report.
