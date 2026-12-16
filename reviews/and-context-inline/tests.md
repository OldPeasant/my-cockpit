# Test Report

Date: 2026-12-16

Task: and-context-inline - Android: create a context inline from the context pickers

Scope: base `7c9db38e988fd03336c36785ee71e587818d66e8` (`git merge-base HEAD origin/main`); task commits
`git log origin/main..HEAD`: `e799dad8a` (code), `39411e8a1` (SPEC/PARITY), `c4c769e91` (review), `48ec1acb9` (tests +
first test report), `7b6f23fbd` (fixes for CR-2/CR-3), `6664599bd` (fixer report). Final reviewed code revision
`6664599bd822785d7705e6d1a09fff60c5f98490`. During this run the parent added `57625bcfa` (only
`reviews/and-context-inline/review.md`), so the production code measured is identical to `6664599bd`. Uncommitted inputs:
2 modified test files (below). This report replaces the earlier one, which described the pre-fix revision.

Requirements:
- `tasks/and-context-inline.md` acceptance criteria and the recorded assumption (names stored trimmed as typed, local
  duplicate check ignores case and a leading `@`, 409 resolved by reload, 5xx treated like offline)
- `reviews/and-context-inline/fixes.md` (CR-2: unreadable answer / cache failure is `Failed(null)`, not a crash; CR-3:
  a 4xx shows the Problem Details message)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`

## Test files changed

In this run (uncommitted):
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/ContextCreationRepositoryTest.kt` (1 test added)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxNewContextViewModelTest.kt` (1 test added)

Already committed for the task (reviewed, unchanged in this run):
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailNewContextViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/NewContextPickersScreenTest.kt`

## Tests added or updated

Count: 2 added in this run (task total 41: 13 repository, 11 task detail VM, 9 Inbox VM, 8 Compose screen)

- `ContextCreationRepositoryTest`: `a refused name without field errors reports the problem detail` (Problem Details
  without `errors` falls back to `detail`; the fixer's tests only covered the field-message path)
- `InboxNewContextViewModelTest`: `the server's message and an unreadable answer reach the dialog with the name kept`
  (the fixer added this pass-through check only for the task detail VM; the Inbox VM maps the result too)

## Requirement coverage

Command for all rows: `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport`
(same as `cd android && ./gradlew ...`), exit 0; JUnit XML of the 4 suites: 41 tests, 0 failures, 0 errors, 0 skipped.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Chip "New context…" after the contexts in task detail, also with none | `NewContextPickersScreenTest`: `task detail offers New context after the contexts`, `task detail offers New context when there are no contexts yet` | see above | Pass |
| Chip in Inbox processing, also with none; disabled offline | `NewContextPickersScreenTest`: `Inbox processing offers New context after the contexts`, `Inbox processing offers New context when there are no contexts yet and opens the dialog`, `the Inbox chip is disabled offline` | see above | Pass |
| Confirm disabled while trimmed name is blank / only `@` | screen: `the task detail dialog enables Create only for a name and confirms it`; both VM tests: `confirm is disabled ... blank or only at`; repo: `a blank or only-at name sends nothing` | see above | Pass |
| Leading `@` handled consistently (stored trimmed as typed; compared without `@`, case-insensitive) | repo: `a new name is posted trimmed and as typed...`, `a name without at is stored as typed`, `context names compare trimmed, without a leading at and ignoring case` | see above | Pass |
| Success: `createContext` called, selected in draft / Inbox clarification, shown in picker at once, cache refreshed | repo: `a new name is posted trimmed and as typed, and the cached contexts are reloaded` (POST then GET, Room cache has it); task VM: `a created context is selected in the draft, shown in the picker and saved with the task`, `the picker shows the created context once after the cached list has it`; Inbox VM: `a created context is selected on the processed item and shown in the row`, `the selection goes with the item when it is processed` | see above | Pass |
| Local duplicate (case-insensitive, leading `@`) selects existing, no POST | repo: `a name a known context has, regardless of case and a leading at, selects it without a POST`; VMs: `an existing context is selected ...` | see above | Pass |
| Server 409 selects existing after reload | repo: `the server's 409 reloads the contexts and selects the existing one`, `a 409 whose context the reload does not show is a failure, not a selection` | see above | Pass |
| Offline / 5xx: error shown, typed name kept, nothing selected | repo: `a 5xx is offline and creates nothing`, `an unreachable server is offline`; VMs: `offline keeps the typed name, shows an error and selects nothing`; screen: `a failed create shows the error with the typed name kept` | see above | Pass |
| CR-3: 4xx shows the Problem Details message (field message, else `detail`; status only without a body) | repo: `a refused name reports its status`, `a refused name reports the server's validation message`, `a refused name without field errors reports the problem detail` (new); VMs: `the server's validation message and an unreadable answer reach the dialog with the name kept` (task detail), `the server's message and an unreadable answer reach the dialog with the name kept` (Inbox, new); screen: `a refused name shows the server's message, an unreadable answer a generic error` | see above | Pass |
| CR-2: an unreadable answer is `Failed(null)` (generic error, name kept), not a crash | repo: `an unreadable answer is a failure, not a crash` (truncated JSON, invalid UUID); VM + screen tests above | see above | Pass |
| Busy guard, dismiss, dialog bound to item | task VM: `while the create runs confirm and dismiss are ignored`, `dismiss closes the dialog without creating anything`, `the dialog opens only while editing`; Inbox VM: `the dialog cannot open offline and closes on dismiss`, `the dialog belongs to the item it was opened on` | see above | Pass |
| No rename/delete/reorder/color UI on Android | none (absence of UI; only the chip and a name dialog are in the diff) | n/a | Not testable as a unit test |
| SPEC.md §9.2 / PARITY.md wording | none (documentation) | n/a | Not testable |
| `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | whole android suite | see above | Pass |
| `sh scripts/check.sh` passes | not run by test-writer (parent runs `.taskcheck`) | n/a | Not run: left to the parent |

## Focused test execution

Command:

`android/gradlew -p android testDebugUnitTest --tests '*ContextCreationRepositoryTest' --tests '*TaskDetailNewContextViewModelTest' --tests '*InboxNewContextViewModelTest' --tests '*NewContextPickersScreenTest'`

Result:

Pass (exit 0). JUnit XML: ContextCreationRepositoryTest 13/0 failures, TaskDetailNewContextViewModelTest 11/0,
InboxNewContextViewModelTest 9/0, NewContextPickersScreenTest 8/0; 0 skipped.

## Full test execution

Command:

`android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport`

Result:

Pass (exit 0, 2026-12-16T12:49Z - 12:55Z).

## .taskcheck

Result:

Not run (parent runs `sh scripts/check.sh` before `done`).

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (JaCoCo missed lines of the two mostly-new files inspected manually; see gaps table).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: `and-context-inline`, base
  `7c9db38e988fd03336c36785ee71e587818d66e8`, measured HEAD `57625bcfaa50fc082f480654add9b10927a4d87a` (production code
  identical to the reviewed `6664599bd822785d7705e6d1a09fff60c5f98490`; `57625bcfa` touches only `reviews/`); file scope
  from `git diff --stat <base>..HEAD`
- Source/test snapshot identifier (including uncommitted inputs): HEAD above + modified tests (sha256):
  ContextCreationRepositoryTest `799f1237b2667a9bcfc5298d2f85f56a8610f81901289602f3ccfacc7728cd0b`,
  InboxNewContextViewModelTest `6cf8841d652206c32a5e6b6fdd766fa4e6e7703d21fd12ecd10c03705e63e659`; committed:
  TaskDetailNewContextViewModelTest `e72a4fb4...31c5df`, NewContextPickersScreenTest `77ddfe79...943290`
- Exact included files: the 6 Kotlin files below. Excluded: `res/values*/strings_new_context.xml` (resources, not
  instrumented), `SPEC.md`, `docs/PARITY.md` (docs). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport` from the repo
  root; full debug unit test suite
- Run start/completion time and exit status: 2026-12-16T12:49:15Z (start of this run's measurements) - report written
  12:55:10Z, exit 0
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 `e7fb2f86da07d51608d26469ba1876c5c1786db481467b5f9bc376cf6531d12a`, mtime 2026-12-16 13:55:10 +0100
- Evidence outputs are fresh and inputs stayed unchanged: yes (report written by this run; test file hashes identical
  before/after; the only HEAD change during the run was a `reviews/` commit)
- Final run after latest test additions and production fixes: yes (includes the CR-2/CR-3 fixes and the 2 new tests)

Values below use covered/total (percentage).

| Changed file | Instructions | Branches | Methods | Lines |
|---|---:|---:|---:|---:|
| `gtd/data/GtdRepositories.kt` | 1033/1064 (97.1%) | 25/27 (92.6%) | 46/46 (100.0%) | 134/137 (97.8%) |
| `gtd/task/NewContextDialog.kt` | 706/738 (95.7%) | 37/50 (74.0%) | 22/23 (95.7%) | 62/64 (96.9%) |
| `gtd/task/TaskDetailViewModel.kt` | 6656/6826 (97.5%) | 533/615 (86.7%) | 147/151 (97.4%) | 595/602 (98.8%) |
| `gtd/task/TaskDetailScreen.kt` | 10516/12379 (85.0%) | 333/445 (74.8%) | 230/316 (72.8%) | 822/910 (90.3%) |
| `gtd/inbox/InboxViewModel.kt` | 2544/2592 (98.1%) | 201/220 (91.4%) | 97/98 (99.0%) | 229/230 (99.6%) |
| `gtd/inbox/InboxScreen.kt` | 5576/5686 (98.1%) | 163/184 (88.6%) | 117/143 (81.8%) | 467/468 (99.8%) |
| **Total (summed counters, all 6 files measured, none missing)** | 27031/29285 (92.3%) | 1292/1541 (83.8%) | 659/777 (84.8%) | 2309/2411 (95.8%) |

(Paths under `android/app/src/main/java/ch/sonensei/cockpit/`. JaCoCo has no separate statement counter; instructions
are shown instead.)

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `GtdRepositories.kt:203-206` (`catch DateTimeException`, `catch SQLiteException`) | CR-2: a date-parse or Room cache failure during create is `Failed(null)` | Justified gap: the context response has no date fields to break, and forcing a SQLiteException needs a broken Room DB the harness cannot inject without production changes; the same `Failed(null)` mapping is covered via SerializationException / IllegalArgumentException |
| `GtdRepositories.kt:213` (partial `created != null`) | 2xx with an empty body | Justified gap: falls to `Failed(code)`; server always returns a body |
| `GtdRepositories.kt:226` (partial, `errorBody()` null) | 4xx without error body | Low risk; a 400 with an empty body is covered (`a refused name reports its status`) |
| `GtdRepositories.kt:41,45` | pre-existing cached-flow code, not changed by this task | Out of task scope |
| `NewContextDialog.kt:55-56` | `after()` with Created/Existing (`else -> null`) | Not reachable: VMs call `after` only when no context was selected |
| `NewContextDialog.kt:84,93,99,101-105,121` | dialog dismiss-request lambda, busy branches, Cancel button, blank-message fallback (`message.isNotBlank()` false) | Low-risk UI glue; busy/dismiss logic covered in both VM tests; message and generic texts covered by the screen test |
| `TaskDetailViewModel.kt`, `InboxViewModel.kt` partial branches in the new-context functions | defensive `draft == null` / `readOnly` / item processed while create runs | Not exercised; low risk; dialog-to-item binding covered |
| `TaskDetailScreen.kt`, `InboxScreen.kt` other lines | pre-existing code outside the task | Out of task scope; the new chip lines are covered |

## Unable to test

- "No rename/delete/reorder/color UI on Android" is an absence; checked in the diff, not by a test.
- SPEC.md §9.2 / PARITY.md wording: documentation, not testable.
- `SQLiteException` / `DateTimeException` branches of `ContextRepository.create` (see gaps); no follow-up needed.
- `sh scripts/check.sh`: left to the parent.

## Summary

Tests added and all validation passed. No production defects found.
