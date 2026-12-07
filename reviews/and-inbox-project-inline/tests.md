# Test Report

Date: 2026-12-07

Task: and-inbox-project-inline - Android inbox: choose the project inline, default None

Scope: implementation commit f1968e9051ae06e9433d282129ff90deb3f8f5dd (base = its parent 0375b36e5). HEAD 99cd8eead differs from f1968e905 only in `tasks/and-inbox-project-inline.md`, so production code at HEAD is the reviewed implementation. Uncommitted inputs: the four test files below (no production change by the test-writer).

Requirements:
- `tasks/and-inbox-project-inline.md` acceptance criteria 1-7 and its two recorded assumptions (project applies to Next/Waiting/Schedule/Someday only; a non-active project starts as None)
- Parent instructions (removed/added APIs, repository behavior)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxActionsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxRepositoryTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxScreenTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModelTest.kt`

## Tests added or updated

Count: 38 new or rewritten tests (7 InboxActionsTest, 13 InboxRepositoryTest plus the stalled-check tests switched from "To project" to "Next", 10 InboxViewModelTest, 8 InboxScreenTest). The tests that used the removed `PROJECT` / `ToProject` / `ProjectChoice` / `InboxPrompt.projectId` APIs were replaced, not skipped; one existing assertion was updated to the new default.

- InboxActionsTest: replaced the "to project" prompt tests with: `choosing a project sends its id, clearing it sends null`, `an unchanged project is not sent`, `the typed new project name is never part of the patch`, `the clarification of a task carries its project`, `a new project is incomplete only while its name is blank`, `next, waiting, schedule and someday use the project, the others keep it`, `a nameless new project disables only the actions that use the project`.
- InboxRepositoryTest: rewrote the project tests to the PATCH-before-move flow: `next under an existing project patches the project first and makes the item the next step of a stalled project`, `waiting, schedule and someday keep the chosen project but never set the next step`, `next, waiting, schedule and someday without a project send no project`, `a captured project kept as it is is not patched`, `choosing none for an item with a project clears it with projectId null`, `done and tickler keep the item's project even when none is shown`, `done after a failed next that cleared the project keeps it cleared` (fails, TW-1), `next with a new project creates it once, also when the move is retried, and makes it the next step`, `waiting with a new project creates it and files the item under it without a next step`, `a retry with another new project title creates that project instead of reusing the first`, `choosing an existing project forgets the project created for the item`, `processing the item another way forgets the project created for it`, `a project that cannot be created leaves the item where it is` (now via Next + new project). The stalled-check robustness tests (failed/refused/malformed project answer, connection lost) now run "Next" for an item already in the project.
- InboxViewModelTest: removed the "to project" prompt tests; added `the project starts as none, the first project is never chosen for the user`, `an item captured with an active project starts with that project`, `an item whose project is not active starts with none`, `choosing none for a captured project passes none with the action`, `the chosen project goes with next, waiting, schedule and someday`, `a new project without a name disables the actions that use the project`, `a prompt opened before the new project was chosen cannot be confirmed without a name`, `a named new project goes with the action and choosing a project or none drops it`, `without active projects the row offers none and a new project only`. Updated `a processed item takes its inline changes with it, the next one shows its own` (the next item was captured under an active project, so its clarification now carries that project).
- InboxScreenTest (Robolectric Compose): removed the project prompt tests; added `the project row offers none, the active projects and a new one, none selected by default`, `choosing a project and next takes two taps`, `a captured project is shown selected and none clears it`, `a new project shows a name field and disables the actions that use it until named`, `a prompt of an action that uses the project waits for the new project's name`, `there is no to project action any more`, `offline disables the project row`; rewrote `an existing project can be picked after typing a new one`.

## Requirement coverage

Command for all rows: `android/gradlew -p android ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*'` (run from the clone root).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Project chip row: None, active projects, + New project… (name field); exactly one selected | InboxScreenTest: project row offers none..., choosing a project and next takes two taps, a captured project is shown selected..., a new project shows a name field..., an existing project can be picked after typing a new one, offline disables the project row; InboxViewModelTest: a named new project goes with the action..., without active projects the row offers none... | as above | Pass |
| AC2 Default None; captured active `#project` preselected; first project never preselected; non-active project starts as None | InboxViewModelTest: the project starts as none..., an item captured with an active project starts with that project, an item whose project is not active starts with none; InboxScreenTest: project row ... none selected by default | as above | Pass |
| AC3 Next under the selected project (none for None); Waiting/Schedule/Someday keep it; None clears a captured project via PATCH projectId null | InboxRepositoryTest: next under an existing project..., waiting, schedule and someday keep the chosen project..., next, waiting, schedule and someday without a project send no project, a captured project kept as it is is not patched, choosing none for an item with a project clears it with projectId null, done and tickler keep the item's project...; InboxActionsTest: choosing a project sends its id, clearing it sends null, an unchanged project is not sent; InboxViewModelTest: the chosen project goes with..., choosing none for a captured project... | as above | Pass, except the edge case in TW-1 (Fail) |
| AC4 New project: project-using actions disabled until the name is not blank (choose/confirm ignore them); created on the action; retry reuses it; stalled/new project gets the item as next step (Next only) | InboxActionsTest: a new project is incomplete only while its name is blank, a nameless new project disables only...; InboxViewModelTest: a new project without a name disables..., a prompt opened before the new project was chosen...; InboxScreenTest: a new project shows a name field and disables..., a prompt of an action that uses the project waits...; InboxRepositoryTest: next with a new project creates it once..., waiting with a new project..., a retry with another new project title..., choosing an existing project forgets..., processing the item another way forgets..., a project that cannot be created... | as above | Pass |
| AC5 "To project" button and prompt removed; project + Next is two taps | InboxScreenTest: there is no to project action any more, choosing a project and next takes two taps, processing shows one item, how many are left, and every action (iterates the remaining kinds) | as above | Pass |
| AC6 New strings in English and German | Compose tests assert the English labels ("Project", "None", "+ New project…"); German values not asserted by a test (checked by reading `values-de/strings_inbox.xml`: Projekt, Keines, + Neues Projekt…, Projektname) | as above | Pass (English); German: Not testable by the unit suite, verified by inspection |
| AC7 `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass | focused inbox suite + `android/gradlew -p android ktlintCheck` | as above | Inbox suite: Fail (1 test, TW-1); ktlintCheck: Pass; `lintDebug`, full `testDebugUnitTest` and `scripts/check.sh`: Not run (parent instructed not to run other Gradle builds; parent runs them) |

## Focused test execution

Command:

`android/gradlew -p android ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*'`

Result:

Fail: 196 tests, 195 passed, 1 failed (`InboxRepositoryTest > done after a failed next that cleared the project keeps it cleared`, TW-1). Before that test was added the same command passed (195 tests, BUILD SUCCESSFUL). `android/gradlew -p android ktlintCheck` alone: Pass (including `ktlintTestSourceSetCheck`).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (parent instructed to run only the inbox selection and no parallel Gradle builds).

## .taskcheck

Result:

Not run (left to the parent worker).

## Bugs found

### Done/Tickler after a failed Next with None puts the cleared project back

Finding ID:

`TW-1`

Test:

`InboxRepositoryTest > done after a failed next that cleared the project keeps it cleared`

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxRepository.kt:131` (`withProject`, non-project actions)

Requirement:

AC3 (choosing None clears the project) and the recorded assumption "Done/Tickler keep the item's current project".

Expected behavior:

An item captured under a project; the user picks None and taps Next; the PATCH `{"projectId":null}` succeeds (saved as version 4) but the move fails (offline). The user then taps Done. The item's current project is none (the saved version), so Done sends no further PATCH and completes version 4.

Actual behavior:

`clarified[task.id]?.takeIf { it.version > task.version }?.projectId ?: task.projectId` treats the saved `projectId = null` as missing and falls back to the stale cached `task.projectId`, so Done first sends a second PATCH `{"projectId":"...050"}` re-assigning the project the user cleared (in the test the unexpected PATCH gets 404 and the action reports Conflict). The same applies to Tickler. Suggested fix: use the saved version's projectId whenever a newer saved version exists, e.g. `val saved = clarified[task.id]?.takeIf { it.version > task.version }; val current = if (saved != null) saved.projectId else task.projectId`.

Severity:

Low (needs a failed move followed by a different action on the same item; it silently re-files the item under the cleared project).

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: verified for the passing suite before the TW-1 test was added (production code unchanged since); the final test snapshot (with the failing TW-1 test) was not re-measured because the test task now fails.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-inbox-project-inline; base 0375b36e5 (parent of f1968e905); measured HEAD 99cd8eead; task-owned commit f1968e9051ae06e9433d282129ff90deb3f8f5dd given by the parent; `git diff f1968e905 HEAD` touches only the task file.
- Source/test snapshot identifier (including uncommitted inputs): production = HEAD 99cd8eead; tests = working tree of the four test files listed above, at the state before the TW-1 test was appended. Final test file sha256: InboxActionsTest 52776e77f382, InboxRepositoryTest 0f79ca809281 (includes TW-1 test), InboxScreenTest e7e4f5bfe13d, InboxViewModelTest d2148003e438.
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxActions.kt`, `InboxRepository.kt`, `InboxScreen.kt`, `InboxViewModel.kt`. Excluded: `res/values/strings_inbox.xml`, `res/values-de/strings_inbox.xml` (resources, not executable), `android/app/src/androidTest/.../smoke/Phase3Demo.kt` (instrumented test code, not production).
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `android/gradlew -p android testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*' createDebugUnitTestCoverageReport`, clone root; selection = package `ch.sonensei.cockpit.gtd.inbox` (195 tests).
- Run start/completion time and exit status: 2026-12-07 about 07:36-07:37 +0100; exit 0. `testDebugUnitTest` was UP-TO-DATE from the immediately preceding identical-input passing run (same selection, coverage instrumentation on), so the execution data belongs to those inputs.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml` (mtime 07:37:09 +0100, sha256 ca2af1b522f371232609328a677ba1b62361e4a4007d4d519cd74d6c8ec06f10).
- Evidence outputs are fresh and inputs stayed unchanged: yes for that snapshot; afterwards only the TW-1 test was added.
- Final run after latest test additions and production fixes: no (TW-1 test fails; re-measure after the fix).

Values below use covered/total (percentage). Statements = JaCoCo instructions.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `InboxActions.kt` | 385/388 (99.2%) | 42/42 (100.0%) | 25/26 (96.2%) | 32/32 (100.0%) |
| `InboxRepository.kt` | 1285/1292 (99.5%) | 98/100 (98.0%) | 18/19 (94.7%) | 90/92 (97.8%) |
| `InboxScreen.kt` | 5427/5523 (98.3%) | 165/186 (88.7%) | 112/134 (83.6%) | 453/454 (99.8%) |
| `InboxViewModel.kt` | 2059/2083 (98.8%) | 184/190 (96.8%) | 88/89 (98.9%) | 196/196 (100.0%) |
| Aggregate (summed counters, 4 files, none unmeasured) | 9156/9286 (98.6%) | 489/518 (94.4%) | 243/268 (90.7%) | 771/774 (99.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `InboxRepository.kt:131` (branch: newer saved version with projectId null) | Done/Tickler after a failed Next that cleared the project | Test added; exposed TW-1 |
| `InboxRepository.kt:204-205,216` | Pre-existing stalled-check catch clauses / companion | Not changed by this task; left |
| `InboxScreen.kt:708` (`confirmLabel` else branch) | Unreachable fallback for kinds without a prompt | Non-material, no test |
| `InboxScreen.kt:103-137` and other lines | Pre-existing `InboxCallbacks.from(vm)` wiring and unrelated UI branches | Wiring of the new callbacks is exercised indirectly only (Hilt route); non-material for this task |
| `InboxViewModel.kt:278-300` partial branches | Pre-existing calendar-prompt and prompt guards | Not changed by this task beyond `enabled(kind)`, which is covered |
| `InboxActions.kt:96` | Pre-existing `ProcessResult` member | Not changed by this task |

## Unable to test

- German strings are not asserted by a test (Robolectric runs in the default English locale); checked by reading `values-de/strings_inbox.xml`. No follow-up needed unless the parent wants a locale-qualified Compose test.
- `lintDebug`, the full Android unit suite and `sh scripts/check.sh` (AC7) were not run by the test-writer, per the parent's instruction; the parent must run them.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion (TW-1, Low). All other inbox tests (195) pass and ktlintCheck passes.
