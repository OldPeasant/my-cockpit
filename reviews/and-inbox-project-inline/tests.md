# Test Report

Date: 2026-12-07

Task: and-inbox-project-inline - Android inbox: choose the project inline, default None

Scope: round 2 on the final code. Base e5cdd43db; task commits ebb1d4ae2 (implementation), a33b96206 (tests), 8352fafe6 (fixes TW-1, CR-2, CR-4, CR-5), eddbadd0e (kind-mapping test in InboxActionsTest, review round 2). Measured HEAD = eddbadd0e. Working tree clean before and after the run (`git status --short` empty), so the measured state is exactly eddbadd0e. No tests added or changed in this round.

Requirements:
- `tasks/and-inbox-project-inline.md` acceptance criteria 1-7 and its recorded assumptions (project applies to Next/Waiting/Schedule/Someday only; a non-active project starts as None; Done/Tickler keep the item's current project)
- Parent instructions for round 2
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`

## Test files changed

None in round 2. Task test files (committed in a33b96206, 8352fafe6, eddbadd0e):

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxActionsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxRepositoryTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxScreenTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/projects/ProjectsScreenTest.kt` (label update)

## Tests added or updated

Count: 0 in round 2 (the suite from round 1 plus the fixer's and the parent's additions is considered complete; no material gap in an acceptance criterion was found).

Round-1 tests (see git history of this file at a33b96206) remain in place; TW-1 regression test `InboxRepositoryTest > done after a failed next that cleared the project keeps it cleared` now passes. InboxActionsTest grew to 17 tests with the kind-mapping test of eddbadd0e.

## Requirement coverage

Command for all rows: `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*' --tests 'ch.sonensei.cockpit.gtd.projects.*' createDebugUnitTestCoverageReport` (working directory `android/`, i.e. the same as `android/gradlew -p android ...` from the clone root) -> BUILD SUCCESSFUL, 435 tests, 0 failures, 0 errors, 0 skipped.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Project chip row: None, active projects, + New project… (name field); exactly one selected | InboxScreenTest: the project row offers none, the active projects and a new one..., choosing a project and next takes two taps, a captured project is shown selected and none clears it, a new project shows a name field..., an existing project can be picked after typing a new one, offline disables the project row; InboxViewModelTest: a named new project goes with the action..., without active projects the row offers none and a new project only | as above | Pass |
| AC2 Default None; captured active project preselected; first project never preselected; non-active project starts as None | InboxViewModelTest: the project starts as none..., an item captured with an active project starts with that project, an item whose project is not active starts with none; InboxScreenTest: ... none selected by default | as above | Pass |
| AC3 Next under the selected project; Waiting/Schedule/Someday keep it; None clears a captured project via PATCH projectId null; Done/Tickler keep the current project | InboxRepositoryTest: next under an existing project patches the project first..., waiting, schedule and someday keep the chosen project..., next, waiting, schedule and someday without a project send no project, a captured project kept as it is is not patched, choosing none for an item with a project clears it with projectId null, done and tickler keep the item's project even when none is shown, done after a failed next that cleared the project keeps it cleared (TW-1); InboxActionsTest: choosing a project sends its id, clearing it sends null, an unchanged project is not sent, kind mapping test; InboxViewModelTest: the chosen project goes with next, waiting, schedule and someday, choosing none for a captured project... | as above | Pass |
| AC4 New project: project-using actions disabled until named; created on the action; retry reuses it; item becomes next step (Next only) | InboxActionsTest: a new project is incomplete only while its name is blank, a nameless new project disables only the actions that use the project; InboxViewModelTest: a new project without a name disables..., a prompt opened before the new project was chosen cannot be confirmed without a name; InboxScreenTest: a new project shows a name field and disables..., a prompt of an action that uses the project waits for the new project's name; InboxRepositoryTest: next with a new project creates it once, also when the move is retried..., waiting with a new project creates it..., a retry with another new project title..., choosing an existing project forgets..., processing the item another way forgets..., a project that cannot be created leaves the item where it is | as above | Pass |
| AC5 "To project" removed; project + Next is two taps | InboxScreenTest: there is no to project action any more, choosing a project and next takes two taps, processing shows one item, how many are left, and every action | as above | Pass |
| AC6 New strings in English and German | Compose tests assert the English labels; German `values-de/strings_inbox.xml` checked by inspection in round 1 | as above | Pass (English); German: Not testable by the unit suite (Robolectric default locale), verified by inspection |
| AC7 `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass | inbox + projects selection | as above | Selection: Pass. `ktlintCheck`, `lintDebug`, full `testDebugUnitTest`, `scripts/check.sh`: Not run by the test-writer (parent instructed no other Gradle builds; the parent runs them) |

## Focused test execution

Command:

`./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*' --tests 'ch.sonensei.cockpit.gtd.projects.*' createDebugUnitTestCoverageReport` (in `android/`)

Result:

Pass. BUILD SUCCESSFUL in 47s; `testDebugUnitTest` executed (not up-to-date). 435 tests, 0 failures, 0 errors, 0 skipped: inbox package 197 (InboxActionsTest 17, InboxRepositoryTest 42, InboxScreenTest 39, InboxViewModelTest 50, InboxConversionRepositoryTest 10, InboxConvertScreenTest 8, InboxConvertViewModelTest 18, InboxGraphTest 2, InboxRouteTest 7, InboxUserLabelsTest 4), projects package 238. TW-1 regression test: PASS.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (parent instructed to run only the selection above and no other Gradle build).

## .taskcheck

Result:

Not run (left to the parent worker).

## Bugs found

None open.

- TW-1 (round 1, Low: Done/Tickler after a failed Next with None re-assigned the cleared project) is resolved by 8352fafe6: `InboxRepository.kt:131-132` now uses the saved newer version's projectId whenever one exists, and the regression test passes.
- Known accepted P3, deferred by the parent and not a test task: a captured project that becomes inactive while the item is open stays selected without a visible chip. No test was added for it.

## Coverage

Status: verified (fresh run on the final revision, exit 0).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured as a percentage; uncovered locations below were cross-checked by hand against the task diff `git diff -U0 e5cdd43db..eddbadd0e`.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-inbox-project-inline; base e5cdd43db; HEAD eddbadd0e; commits ebb1d4ae2, a33b96206, 8352fafe6, eddbadd0e supplied by the parent; `git diff --stat e5cdd43db..eddbadd0e` confirms the production paths.
- Source/test snapshot identifier (including uncommitted inputs): commit eddbadd0e, clean working tree. Test file sha256 prefixes: InboxActionsTest 791ff5a9bba9, InboxRepositoryTest 0f79ca809281, InboxScreenTest e7e4f5bfe13d, InboxViewModelTest d2148003e438.
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxActions.kt`, `InboxRepository.kt`, `InboxScreen.kt`, `InboxViewModel.kt`. Excluded: `res/values/strings_inbox.xml`, `res/values-de/strings_inbox.xml`, `res/values/strings_projects_lists.xml`, `res/values-de/strings_projects_lists.xml` (resources, not executable); `android/app/src/androidTest/.../smoke/Phase3Demo.kt` (instrumented test code). No renamed or deleted production files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); command above; working directory `android/`; selection = packages `ch.sonensei.cockpit.gtd.inbox` and `ch.sonensei.cockpit.gtd.projects`.
- Run start/completion time and exit status: 2026-12-07 test results stamped 06:45:14Z-06:45:51Z, report written 07:45:54 +0100; exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 091be04c70a204e2f6d6f8cd7a5bd87061f7dbffd770b7aa21b2f961909286b8 (HTML: `.../debug/index.html`).
- Evidence outputs are fresh and inputs stayed unchanged: yes; the test task executed in this run and the tree was clean throughout.
- Final run after latest test additions and production fixes: yes (eddbadd0e includes all fixes and tests).

Values below use covered/total (percentage). Statements = JaCoCo instructions.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `InboxActions.kt` | 423/426 (99.3%) | 50/50 (100.0%) | 26/27 (96.3%) | 43/43 (100.0%) |
| `InboxRepository.kt` | 1288/1296 (99.4%) | 96/98 (98.0%) | 18/19 (94.7%) | 91/93 (97.8%) |
| `InboxScreen.kt` | 5427/5529 (98.2%) | 165/186 (88.7%) | 112/134 (83.6%) | 453/454 (99.8%) |
| `InboxViewModel.kt` | 2074/2094 (99.0%) | 176/182 (96.7%) | 89/90 (98.9%) | 197/197 (100.0%) |
| Aggregate (summed counters, 4 files, none unmeasured or excluded) | 9212/9345 (98.6%) | 487/516 (94.4%) | 245/270 (90.7%) | 784/787 (99.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `InboxRepository.kt:131` (2 of 4 branches, 3 instructions) | `takeIf` false case: a saved clarification exists but is not newer than the cached task (cache already refreshed) | Non-material: line 132 is fully covered in both directions (saved newer, no saved), which is the TW-1 behavior; no test added |
| `InboxRepository.kt:205-206,217` | Pre-existing stalled-check catch clauses / companion | Not changed by this task |
| `InboxViewModel.kt:301` (1 branch) | Short-circuit of `justRan()` in `confirmPrompt`; the new `enabled(kind)` guard is covered | Non-material, pre-existing debounce |
| `InboxViewModel.kt:189` (1 branch), `65`, `137`, `279-292` | No current item; calendar-prompt paths; secondary constructor | Pre-existing, not changed by this task |
| `InboxScreen.kt:708` (`confirmLabel` else) | `error(...)` fallback for kinds without a prompt; unreachable by design | Non-material, no test |
| `InboxScreen.kt:586/598` (`else -> Unit` in PromptPanel) | Fallback for kinds without prompt content | Pre-existing/unreachable, no test |
| `InboxScreen.kt:103-137` and other UI branches | Pre-existing `InboxCallbacks.from(vm)` Hilt wiring (incl. the three new callback references) and unrelated UI branches | Wiring exercised only through the Hilt route; new callbacks are covered via the Compose tests with explicit callbacks; non-material |
| `InboxActions.kt:96` | Pre-existing `ProcessResult` member | Not changed by this task |

## Unable to test

- German strings are not asserted by a unit test (Robolectric default locale); verified by inspection in round 1. No follow-up needed.
- `ktlintCheck`, `lintDebug`, the full Android unit suite and `sh scripts/check.sh` (AC7) were not run by the test-writer per the parent's instruction; the parent must run them.
- The accepted, deferred P3 (inactive captured project stays selected invisibly) has no test by decision of the parent.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. TW-1 is resolved and its regression test passes; all 435 inbox and projects tests pass on eddbadd0e.
