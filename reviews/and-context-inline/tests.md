# Test Report

Date: 2026-12-16

Task: and-context-inline - Android: create a context inline from the context pickers

Scope: task base `6d19d6fbbe5a8139da1dce3ed499bdda3dc61ff5`; task commits as given by the parent (`a49640729` code,
`5d9e12b8b` SPEC/PARITY), rebased by the parent during this run to `411e30352` (code) and `4347b897f` (SPEC/PARITY).
`git diff a49640729 411e30352 -- android/app/src/main` is empty, so the production code is the same. Measured HEAD
`041b281314ee` (`041b28131`, adds only `reviews/and-context-inline/review.md`). Uncommitted inputs: only the 4 new test
files listed below.

Requirements:
- `tasks/and-context-inline.md` acceptance criteria and the recorded assumption (names stored trimmed as typed, local
  duplicate check ignores case and a leading `@`, 409 resolved by reload, 5xx treated like offline)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/ContextCreationRepositoryTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailNewContextViewModelTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxNewContextViewModelTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/NewContextPickersScreenTest.kt` (new, Robolectric Compose)

## Tests added or updated

Count: 35 (10 repository, 10 task detail VM, 8 Inbox VM, 7 Compose screen)

## Requirement coverage

Command for all rows: `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport`
(same as `cd android && ./gradlew ...`), exit 0, JUnit XML: 0 failures, 0 skipped in the 4 new suites.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Chip "New context…" after the contexts in task detail, also with none | `NewContextPickersScreenTest`: `task detail offers New context after the contexts`, `task detail offers New context when there are no contexts yet` | see above | Pass |
| Chip in Inbox processing, also with none; disabled offline | `NewContextPickersScreenTest`: `Inbox processing offers New context after the contexts`, `Inbox processing offers New context when there are no contexts yet and opens the dialog`, `the Inbox chip is disabled offline` | see above | Pass |
| Confirm disabled while trimmed name is blank / only `@` | `NewContextPickersScreenTest`: `the task detail dialog enables Create only for a name and confirms it`; `TaskDetailNewContextViewModelTest`/`InboxNewContextViewModelTest`: `confirm is disabled ... blank or only at`; repo: `a blank or only-at name sends nothing` | see above | Pass |
| Leading `@` handled consistently (stored trimmed as typed; compared without `@`, case-insensitive) | repo: `a new name is posted trimmed and as typed...`, `a name without at is stored as typed`, `context names compare trimmed, without a leading at and ignoring case` | see above | Pass |
| Success: `createContext` called, context selected in draft (task detail) / clarification (Inbox), shown in picker at once, cache refreshed | repo: `a new name is posted trimmed and as typed, and the cached contexts are reloaded` (POST then GET, Room cache contains it); task VM: `a created context is selected in the draft, shown in the picker and saved with the task`, `the picker shows the created context once after the cached list has it`; Inbox VM: `a created context is selected on the processed item and shown in the row`, `the selection goes with the item when it is processed` | see above | Pass |
| Local duplicate (case-insensitive, leading `@`) selects existing, no POST | repo: `a name a known context has, regardless of case and a leading at, selects it without a POST`; VMs: `an existing context is selected ...` | see above | Pass |
| Server 409 selects existing after reload | repo: `the server's 409 reloads the contexts and selects the existing one`; `a 409 whose context the reload does not show is a failure, not a selection` | see above | Pass |
| Offline / 5xx: error shown, typed name kept, nothing selected | repo: `a 5xx is offline and creates nothing`, `an unreachable server is offline`, `a refused name reports its status`; VMs: `offline keeps the typed name, shows an error and selects nothing`, `a refused name shows its status ...`; screen: `a failed create shows the error with the typed name kept` | see above | Pass |
| Busy guard, dismiss, dialog bound to item | task VM: `while the create runs confirm and dismiss are ignored`, `dismiss closes the dialog without creating anything`, `the dialog opens only while editing`; Inbox VM: `the dialog cannot open offline and closes on dismiss`, `the dialog belongs to the item it was opened on` | see above | Pass |
| No rename/delete/reorder/color UI on Android | none (absence of UI; reviewed in diff: only the chip and a name dialog were added) | n/a | Not testable as a unit test |
| SPEC.md §9.2 / PARITY.md wording | none (documentation) | n/a | Not testable |
| `sh scripts/check.sh` passes | not run by test-writer (parent runs `.taskcheck`) | n/a | Not run: left to the parent |

## Focused test execution

Command:

`android/gradlew -p android testDebugUnitTest --tests '*ContextCreationRepositoryTest' --tests '*TaskDetailNewContextViewModelTest' --tests '*InboxNewContextViewModelTest' --tests '*NewContextPickersScreenTest'`

Result:

First run: 35 tests, 3 failed, all test mistakes (exact JSON body with generated nulls `"color":null,"position":null`;
`position` of the returned context). Assertions changed to compare id/name and the posted `name` field. Rerun as part
of the full run below: Pass.

## Full test execution

Command:

`android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport`

Result:

Pass (exit 0, BUILD SUCCESSFUL in 8m 48s, 2026-12-16T12:30:05Z - 12:38:54Z). A previous run failed only on ktlint
formatting of the new test files; fixed with `ktlintTestSourceSetFormat` (touched only the new files).

## .taskcheck

Result:

Not run (parent runs `sh scripts/check.sh` before `done`).

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (JaCoCo line list inspected manually for the new code; see gaps table).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: `and-context-inline`, base
  `6d19d6fbbe5a8139da1dce3ed499bdda3dc61ff5`, HEAD `041b28131`; ownership from the parent's commit list
  (`a49640729`, `5d9e12b8b`, rebased to `411e30352`, `4347b897f`, identical production diff)
- Source/test snapshot identifier (including uncommitted inputs): HEAD `041b28131` + untracked tests (sha256):
  ContextCreationRepositoryTest `9088d0b4...dbab47`, TaskDetailNewContextViewModelTest `c115c1c1...3b7c`,
  InboxNewContextViewModelTest `511df065...f6d6`, NewContextPickersScreenTest `5248db9c...5215`; unchanged after the run
- Exact included files: the 6 Kotlin files below. Excluded: `res/values*/strings_new_context.xml` (resources, not
  instrumented), `SPEC.md`, `docs/PARITY.md` (docs). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `android/gradlew -p android ... createDebugUnitTestCoverageReport` from the repo root; full debug unit test suite
- Run start/completion time and exit status: 2026-12-16T12:30:05Z - 12:38:54Z, exit 0
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 `5489ebcf04a80502d51ee01a5cbe84d29458e8de448a7a4d183d70be37e6c8cc`, mtime 2026-12-16 13:38:53 +0100
- Evidence outputs are fresh and inputs stayed unchanged: yes (report written at the end of this run; test file hashes
  identical before/after; production diff unchanged by the parent's rebase)
- Final run after latest test additions and production fixes: yes (no production fixes)

Values below use covered/total (percentage).

| Changed file | Instructions | Branches | Methods | Lines |
|---|---:|---:|---:|---:|
| `gtd/data/GtdRepositories.kt` | 969/977 (99.2%) | 20/21 (95.2%) | 43/43 (100.0%) | 124/124 (100.0%) |
| `gtd/task/NewContextDialog.kt` | 597/626 (95.4%) | 27/38 (71.1%) | 20/21 (95.2%) | 57/59 (96.6%) |
| `gtd/task/TaskDetailViewModel.kt` | 6656/6826 (97.5%) | 533/615 (86.7%) | 147/151 (97.4%) | 595/602 (98.8%) |
| `gtd/task/TaskDetailScreen.kt` | 10516/12379 (85.0%) | 333/445 (74.8%) | 230/316 (72.8%) | 822/910 (90.3%) |
| `gtd/inbox/InboxViewModel.kt` | 2544/2592 (98.1%) | 201/220 (91.4%) | 97/98 (99.0%) | 229/230 (99.6%) |
| `gtd/inbox/InboxScreen.kt` | 5576/5686 (98.1%) | 163/184 (88.6%) | 117/143 (81.8%) | 467/468 (99.8%) |
| **Total (summed counters, all 6 files measured, none missing)** | 26858/29086 (92.3%) | 1277/1523 (83.8%) | 654/772 (84.7%) | 2294/2393 (95.9%) |

(Paths under `android/app/src/main/java/ch/sonensei/cockpit/`.)

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `GtdRepositories.kt:197` (partial branch `created != null`) | 2xx with an empty body | Justified gap: the generated API always returns a body; falls to `Failed(code)` |
| `NewContextDialog.kt:53-54` | `after()` with Created/Existing (`else -> null`) | Not reachable: VMs call `after` only when `selected()` is null |
| `NewContextDialog.kt:82,91,97,99-100,116` | dialog dismiss-request lambda, busy branches, Cancel button | Low risk UI glue; busy/dismiss logic is covered in both VM tests |
| `TaskDetailViewModel.kt:602-634` (partial branches) | defensive `draft == null` / `readOnly` / `newContext == null` paths | `readOnly`-while-editing and draft cleared mid-create not exercised; low risk |
| `InboxViewModel.kt:224-257` (partial branches) | no current item; item processed while create runs (`task == null`) | Not exercised; the dialog-to-item binding is covered by `the dialog belongs to the item it was opened on` |
| `TaskDetailScreen.kt`, `InboxScreen.kt` other lines | pre-existing code outside the task | Not in task scope; the new chip lines are covered |

## Unable to test

- "No rename/delete/reorder/color UI on Android" is an absence; checked by reading the diff, not by a test.
- SPEC.md §9.2 / PARITY.md wording: documentation, not testable.
- `sh scripts/check.sh`: left to the parent.

## Summary

Tests added and all validation passed. No production defects found.
