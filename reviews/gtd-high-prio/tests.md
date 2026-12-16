# Test Report

Date: 2026-12-16

Task: gtd-high-prio - Server: high prio flag on tasks (model, API, rules, !! capture, backup)

Scope: task base 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839; task commits 747879fc1 and 27d8fb211 as given by the parent,
since rebased to dbec41990 and b75170cd7 (HEAD 6305bb79065aa2179e6c5f3ac39f52e139a3cadb adds only the review report).
`git diff 27d8fb211 HEAD -- server/src/main` is empty, so the production code under test is unchanged by the rebase.
New, uncommitted test files only (no production change by the test writer).

Requirements:
- tasks/gtd-high-prio.md acceptance criteria and recorded assumptions (highPrio null rejected, SOMEDAY/tickler set rejected with 400, done task may be flagged)
- SPEC.md §5.2 "High prio" (lines 278-283), §4.5 capture syntax `!!` (line 202), §10.2 backup format
- docs/ARCHITECTURE.md "Coverage"; existing test conventions (HighPrioWebTests, CaptureParserTests, GtdBackupContributorTests)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserHighPrioTests.kt` (new, sha256 01731de908f73a3b5387de27eadee95c2ea75e595029f38e30ce954d3e2b6a00)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/HighPrioEdgeCaseWebTests.kt` (new, sha256 5323988a33c4a411993b01162cb0eb816f4d368bd5402e056ceb62de23de5d54)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/backup/GtdBackupContributorTests.kt` (task helper gets an optional `highPrioSince`; two tests added; sha256 07bfa56e64f44ab98e761f262bdaa448635f1c64306914eb24ef507585c59f95)

## Tests added or updated

Count: 33 (14 parser unit tests, 17 web tests, 2 backup tests)

## Requirement coverage

All new tests were written but could not be executed by the test writer: every Gradle invocation (`./server/gradlew -p server test ...`,
`ktlintTestSourceSetCheck`) was refused by the sub-agent's tool permissions. The parent must run them.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC2 true sets now, true again keeps time, false clears | existing HighPrioWebTests; `false on a task that is not high prio keeps it unset...`; `a done task keeps the flag when uncompleted and may be flagged or unflagged while done` | `./server/gradlew -p server test --tests 'ch.sonensei.cockpit.gtd.HighPrio*'` | Not run: Gradle refused by sub-agent permissions |
| AC2 highPrioSince read-only, wrong type and null refused as Problem Details | `highPrioSince is read-only and a non-boolean highPrio is refused`; existing null test | same | Not run: Gradle refused |
| AC2 ETag/If-Match as for other fields | `setting the flag returns the new ETag and a stale one is refused afterwards`; existing 412 test | same | Not run: Gradle refused |
| AC3 Inbox processing to SOMEDAY clears, moving back does not restore | `processing an Inbox task to Someday clears the flag, moving it back does not restore it` | same | Not run: Gradle refused |
| AC3 setting a ticklerDate (move) clears | `processing an Inbox task to Next with a tickler date clears the flag`; refused past tickler keeps flag | same | Not run: Gradle refused |
| AC3 other moves keep the flag and its time | `moves to Next, Waiting and Scheduled without a tickler keep the flag and its time` | same | Not run: Gradle refused |
| Assumption: SOMEDAY/tickler set refused (create and PATCH) with field highPrio, nothing changed | `setting the flag on a Someday task...`; `setting the flag on a task in a tickler...`; `creating a Someday task with the flag...` | same | Not run: Gradle refused |
| AC3 completing keeps, uncomplete keeps; recurrence next occurrence unflagged (FIXED mode) | `a done task keeps the flag...`; `the next occurrence of a FIXED recurring high-prio task starts without the flag` | same | Not run: Gradle refused |
| AC4 standalone `!!` parsed; `!!!`, `a!!b`, `!!x`, `!!today`, `!!` + punctuation stay text; with `!today`/`!tomorrow`/`!yyyy-MM-dd` in any order; alone on the title line; notes line not parsed; plain capture | 14 tests in CaptureParserHighPrioTests | `./server/gradlew -p server test --tests 'ch.sonensei.cockpit.gtd.CaptureParserHighPrioTests'` | Not run: Gradle refused |
| AC4 preview always carries highPrio; capture with `!!` alone, only `!!` (400), parse=false, with `^name` | 5 capture tests in HighPrioEdgeCaseWebTests | `./server/gradlew -p server test --tests 'ch.sonensei.cockpit.gtd.HighPrioEdgeCaseWebTests'` | Not run: Gradle refused |
| AC5 backup export/restore of high_prio_since (microseconds, done task, none) and old backups without the field | `the high prio time is exported with microseconds and restored...`; `a task line of a backup made before the high prio flag existed restores without it` | `./server/gradlew -p server test --tests 'ch.sonensei.cockpit.gtd.backup.GtdBackupContributorTests'` | Not run: Gradle refused |
| AC5 round-trip covers a high-prio task | GtdBackupFixture (parent's change) | backup round-trip test | Not run: Gradle refused |
| AC1 migration, AC6 regenerated clients | not unit-testable beyond the migration being applied by every Postgres test | n/a | Not testable here (indirectly exercised by any DB test) |

## Focused test execution

Command:

`./server/gradlew -p server test --tests 'ch.sonensei.cockpit.gtd.CaptureParserHighPrioTests' --tests 'ch.sonensei.cockpit.gtd.HighPrioEdgeCaseWebTests' --tests 'ch.sonensei.cockpit.gtd.HighPrioWebTests' --tests 'ch.sonensei.cockpit.gtd.backup.GtdBackupContributorTests'`

Result:

Not run: the sub-agent's Bash permission refused every Gradle command (also with absolute paths). The tests were checked
by reading the parser and service code only; they are unverified until the parent runs them.

## Full test execution

Command:

`./server/gradlew -p server check`

Result:

Not run (same permission refusal).

## .taskcheck

Result:

Not run (same permission refusal; `sh scripts/check.sh` runs Gradle).

## Bugs found

No production defect confirmed (no test could be executed).

Observation for the parent (not a requirement violation): the parent's hand-off says the backup writes a Markdown
"High prio since" detail, but neither the task commits nor HEAD change `TaskMarkdown.details` in
`server/src/main/kotlin/ch/sonensei/cockpit/gtd/backup/GtdBackupRecords.kt`; the readable mirrors do not show the flag.
The acceptance criteria and SPEC §10.2 do not require it, so no test asserts it.

Ambiguity for the parent: `!!` followed by punctuation (`Call the bank !!.`) stays text, because the parser documents
`!!` as "nothing but the two `!`", while other tokens split trailing punctuation off. SPEC §4.5 only says "a standalone
token". `CaptureParserHighPrioTests` pins the documented behavior; change that test if the parent decides otherwise.

## Coverage

Status: unavailable - the coverage command could not be run (Gradle refused by the sub-agent's tool permissions).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: gtd-high-prio; base 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839; HEAD 6305bb79065aa2179e6c5f3ac39f52e139a3cadb; commits given by the parent (747879fc1, 27d8fb211, rebased as dbec41990, b75170cd7)
- Source/test snapshot identifier (including uncommitted inputs): HEAD above plus the three test file hashes listed under "Test files changed"
- Exact included files: `server/src/main/kotlin/ch/sonensei/cockpit/gtd/api/CaptureDtos.kt`, `.../gtd/api/TaskController.kt`, `.../gtd/api/TaskDtos.kt`, `.../gtd/backup/GtdBackupContributor.kt`, `.../gtd/backup/GtdBackupRecords.kt`, `.../gtd/domain/CaptureParser.kt`, `.../gtd/domain/CaptureService.kt`, `.../gtd/domain/Task.kt`, `.../gtd/domain/TaskCommands.kt`, `.../gtd/domain/TaskService.kt`; excluded: the SQL migration (no JaCoCo instrumentation), `api/openapi.yaml` and `web/src/app/api/generated/` (generated)
- Provider/version, command, working directory, and test selection: intended `./server/gradlew -p server test jacocoTestReport` (JaCoCo) from the repository root; not executed
- Run start/completion time and exit status: none (command refused before start)
- Generated report paths and report hashes/run identifier: none; no previous report was used
- Evidence outputs are fresh and inputs stayed unchanged: not applicable, no run
- Final run after latest test additions and production fixes: no, coverage could not be run

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| all ten files above | N/A (not measured) | N/A | N/A | N/A |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| all scoped files | unknown | Follow-up: the parent runs `./server/gradlew -p server test jacocoTestReport` and reads the per-file counters from `server/build/reports/jacoco/test/jacocoTestReport.xml`, or re-invokes the test writer where Gradle is permitted |

Branches the new tests were written to reach (by reading the code): `CaptureParser.parse` `!!` branch and its non-matching
neighbors; `CaptureService.capture` `takeIf` both ways; `TaskService.move` clear condition (SOMEDAY, tickler, neither);
`TaskService.apply` highPrio true-new, true-keep, false; `TaskService.validate` SOMEDAY and tickler arms; `PatchBody`
null/wrong type/unknown field for highPrio; backup write/read with and without a value.

## Unable to test

- Running any of the tests, lint, the full suite, `.taskcheck` and coverage: Gradle is refused by this sub-agent's
  permissions. Follow-up required by the parent (run the focused command above, then `sh scripts/check.sh`, then coverage).
- AC6 (regenerated OpenAPI and web client): a generation check, not a test; outside this report.

## Summary

Testing is blocked by missing infrastructure or unresolved requirements: 33 tests were added but could not be run here
(Gradle refused by sub-agent permissions), so nothing is verified yet and coverage is unavailable; no production defect
is confirmed.
