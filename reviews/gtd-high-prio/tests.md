# Test Report

Date: 2026-12-16

Task: gtd-high-prio - Server: high prio flag on tasks (model, API, rules, !! capture, backup)

Scope: task base 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839; task commits 747879fc1 and 27d8fb211 as given by the parent,
since rebased (now 1ef2305d1 and b8d71bf85). The new tests are committed by the parent in d41b07446; current HEAD
882b9f7af470b19864731532d5b57a76635c4c81 adds only review and task-board files on top.
`git diff 27d8fb211 HEAD -- server/src/main` is empty, so the production code under test is the task's code unchanged.
The test writer changed test files only (no production change).

Requirements:
- tasks/gtd-high-prio.md acceptance criteria and recorded assumptions (highPrio null rejected, SOMEDAY/tickler set rejected with 400, done task may be flagged)
- SPEC.md §5.2 "High prio" (lines 278-283), §4.5 capture syntax `!!` (line 202), §10.2 backup format
- docs/ARCHITECTURE.md "Coverage"; existing test conventions (HighPrioWebTests, CaptureParserTests, GtdBackupContributorTests)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserHighPrioTests.kt` (new, sha256 01731de908f73a3b5387de27eadee95c2ea75e595029f38e30ce954d3e2b6a00)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/HighPrioEdgeCaseWebTests.kt` (new, sha256 5323988a33c4a411993b01162cb0eb816f4d368bd5402e056ceb62de23de5d54)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/backup/GtdBackupContributorTests.kt` (task helper gets an optional `highPrioSince`; two tests added; sha256 07bfa56e64f44ab98e761f262bdaa448635f1c64306914eb24ef507585c59f95)

The hashes are those of the files as written by the test writer; they are unchanged in the working tree and in commit d41b07446.

## Tests added or updated

Count: 33 (14 parser unit tests, 17 web tests, 2 backup tests)

## Requirement coverage

Execution note: the test writer's own tool permissions refused Gradle, so the commands below were run by the parent
TFP worker on the final test files and reported back; the results are the parent's.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC2 true sets now, true again keeps time, false clears | existing HighPrioWebTests; `false on a task that is not high prio keeps it unset...`; `a done task keeps the flag when uncompleted and may be flagged or unflagged while done` | focused command below | Pass |
| AC2 highPrioSince read-only, wrong type and null refused as Problem Details | `highPrioSince is read-only and a non-boolean highPrio is refused`; existing null test | focused command below | Pass |
| AC2 ETag/If-Match as for other fields | `setting the flag returns the new ETag and a stale one is refused afterwards`; existing 412 test | focused command below | Pass |
| AC3 Inbox processing to SOMEDAY clears, moving back does not restore | `processing an Inbox task to Someday clears the flag, moving it back does not restore it` | focused command below | Pass |
| AC3 setting a ticklerDate (move) clears | `processing an Inbox task to Next with a tickler date clears the flag`; `a refused move with a tickler date in the past keeps the flag` | focused command below | Pass |
| AC3 other moves keep the flag and its time | `moves to Next, Waiting and Scheduled without a tickler keep the flag and its time` | focused command below | Pass |
| Assumption: SOMEDAY/tickler set refused (create and PATCH) with field highPrio, nothing changed | `setting the flag on a Someday task...`; `setting the flag on a task in a tickler...`; `creating a Someday task with the flag...` | focused command below | Pass |
| AC3 completing keeps, uncomplete keeps; next occurrence unflagged (AFTER_COMPLETION and FIXED) | existing HighPrioWebTests; `a done task keeps the flag...`; `the next occurrence of a FIXED recurring high-prio task starts without the flag` | focused command below | Pass |
| AC4 standalone `!!` parsed; `!!!`, `a!!b`, `!!x`, `!!today`, `!!` + punctuation stay text; with `!today`/`!tomorrow`/`!yyyy-MM-dd` in any order; alone on the title line; notes line not parsed; plain capture | 14 tests in CaptureParserHighPrioTests | focused command below | Pass |
| AC4 preview always carries highPrio; capture with `!!` alone, only `!!` (400), parse=false, with `^name` | 5 capture tests in HighPrioEdgeCaseWebTests | focused command below | Pass |
| AC5 backup export/restore of high_prio_since (microseconds, done task, none) and old backups without the field | `the high prio time is exported with microseconds and restored...`; `a task line of a backup made before the high prio flag existed restores without it` | focused command below | Pass |
| AC5 round-trip covers a high-prio task | backup round-trip test with GtdBackupFixture (parent's change) | `./server/gradlew -p server check jacocoTestReport` | Pass (full suite exit 0) |
| AC7 `./gradlew check` passes | whole server suite | `./server/gradlew -p server check jacocoTestReport` | Pass (exit 0) |
| AC1 migration | applied by every Testcontainers Postgres test of the full suite | `./server/gradlew -p server check jacocoTestReport` | Pass (indirectly) |
| AC6 regenerated clients | generation check, not a test | n/a | Not testable here |

## Focused test execution

Command (run by the parent):

`./server/gradlew -p server ktlintCheck test --tests CaptureParserHighPrioTests --tests HighPrioEdgeCaseWebTests --tests HighPrioWebTests --tests GtdBackupContributorTests`

Result:

Pass: all selected tests passed, ktlint clean.

## Full test execution

Command (run by the parent):

`./server/gradlew -p server check jacocoTestReport` (full server suite, Testcontainers Postgres)

Result:

Pass (exit 0).

## .taskcheck

Result:

Not run by the test writer (Gradle refused by its permissions); the parent runs `sh scripts/check.sh` before `done`.

## Bugs found

None. All new tests pass against the task's production code.

Notes for the parent:
- The readable Markdown mirror does not show the flag ("High prio since" detail). The parent confirmed this was
  deliberately not implemented; neither the acceptance criteria nor SPEC §10.2 require it, so no test asserts it.
- `!!` followed by punctuation (`Call the bank !!.`) stays text, because the parser documents `!!` as "nothing but
  the two `!`", while other tokens split trailing punctuation off. SPEC §4.5 only says "a standalone token".
  `CaptureParserHighPrioTests` pins the documented behavior; change that test if this is decided otherwise.

## Coverage

Status: verified from the parent's run (exit 0); counters reported by the parent, not read by the test writer itself.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: gtd-high-prio; base 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839; production code identical to task commit 27d8fb211 (rebased as b8d71bf85); file scope from `git diff --name-only 5fdcb907f..27d8fb211 -- server/src/main`
- Source/test snapshot identifier (including uncommitted inputs): production as at 27d8fb211; tests with the three hashes listed under "Test files changed" (committed in d41b07446)
- Exact included files: `server/src/main/kotlin/ch/sonensei/cockpit/gtd/api/CaptureDtos.kt`, `.../gtd/api/TaskController.kt`, `.../gtd/api/TaskDtos.kt`, `.../gtd/backup/GtdBackupContributor.kt`, `.../gtd/backup/GtdBackupRecords.kt`, `.../gtd/domain/CaptureParser.kt`, `.../gtd/domain/CaptureService.kt`, `.../gtd/domain/Task.kt`, `.../gtd/domain/TaskCommands.kt`, `.../gtd/domain/TaskService.kt`; excluded: the SQL migration (not instrumented by JaCoCo), `api/openapi.yaml` and `web/src/app/api/generated/` (generated)
- Provider/version, command, working directory, and test selection: JaCoCo (Gradle `jacoco` plugin), `./server/gradlew -p server check jacocoTestReport` from the repository root, full server test suite
- Run start/completion time and exit status: exit 0; times not reported by the parent
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml` (Git-ignored; no hash reported)
- Evidence outputs are fresh and inputs stayed unchanged: the run was made by the parent after the new tests were added; test file hashes are unchanged since writing, production unchanged since 27d8fb211
- Final run after latest test additions and production fixes: yes (no production fixes were made)

Values below use covered/total (percentage); metrics the parent did not report are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/domain/CaptureParser.kt` | N/A | 73/73 (100%) | N/A | 109/109 (100%) |
| `gtd/domain/TaskCommands.kt` | N/A | N/A | N/A | 48/49 (98.0%) |
| `gtd/domain/CaptureService.kt` | N/A | 35/36 (97.2%) | N/A | 50/50 (100%) |
| `gtd/domain/Task.kt` | N/A | 4/4 (100%) | N/A | 31/31 (100%) |
| `gtd/domain/TaskService.kt` | N/A | 288/291 (99.0%) | N/A | 279/279 (100%) |
| `gtd/api/TaskController.kt` | N/A | 44/46 (95.7%) | N/A | 94/95 (98.9%) |
| `gtd/api/CaptureDtos.kt` | N/A | 7/8 (87.5%) | N/A | 51/51 (100%) |
| `gtd/api/TaskDtos.kt` | N/A | 47/58 (81.0%) | N/A | 191/191 (100%) |
| `gtd/backup/GtdBackupContributor.kt` | N/A | 71/74 (95.9%) | N/A | 249/249 (100%) |
| `gtd/backup/GtdBackupRecords.kt` | N/A | 84/84 (100%) | N/A | 129/129 (100%) |
| Aggregate (summed counters, all 10 files) | N/A | 653/674 (96.9%, TaskCommands.kt branches not reported) | N/A | 1231/1233 (99.8%) |

No scoped file is missing from the measurement; only the migration and generated files are excluded (reasons above).

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TaskDtos.kt`: 11 branches (locations not reported) | DTO mapping; the high prio lines are `highPrio = highPrio?.let(::Change)` and `isHighPrio`/`highPrioSince` mapping, both exercised by create with and without `highPrio` | Justified gap: whole-file metric, all lines covered; the missed branches are most likely Kotlin data-class defaults and null-safe calls of pre-existing fields. No meaningful high prio behavior left |
| `TaskController.kt`: 1 line, 2 branches (locations not reported) | PATCH parsing of `highPrio` (absent, true, false, null, wrong type, read-only field) is tested | Justified gap: the high prio paths are all exercised by tests; the miss is in pre-existing code of the whole file |
| `TaskCommands.kt`: 1 line (location not reported) | data class of changes | Justified gap: generated data-class code, no behavior |
| `CaptureService.kt` 1, `CaptureDtos.kt` 1, `GtdBackupContributor.kt` 3, `TaskService.kt` 3 branches (locations not reported) | capture with and without `!!`, preview field, backup write/read with and without a value, move clear and validate arms are all tested | Justified gap: the new high prio branches are covered by named tests; remaining misses are pre-existing paths of these files |

The line-level locations of the misses were not part of the reported counters; the parent can read them from the HTML
report if a reviewer asks for them.

## Unable to test

- AC6 (regenerated OpenAPI and web client): a generation check, not a test; outside this report.
- The test writer could not execute Gradle itself; all execution results above are from the parent's runs.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found.
