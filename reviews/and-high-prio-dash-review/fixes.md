# Fix Report

Date: 2026-12-17

Task: and-high-prio-dash-review - Android: High prio dashboard widget and weekly review block

Scope: findings CR-1, CR-4 and CR-5 of reviews/and-high-prio-dash-review/review.md, as assigned by the parent worker. CR-2 and CR-3 (missing tests) were not assigned to this fixer.

## Fixed findings

### CR-1 - Review "Unflag" sent every TaskPatchRequest field as null

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActions.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioActionsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewActionsTest.kt` (constructor wiring only)

Problem:
`ReviewActions.unflag` called the generated `TasksApi.updateTask` with `TaskPatchRequest(highPrio = false)`. The generated client serialises every field, so `title`, `position` and `contextIds` were sent as null and the server answered 400 (and a relaxed server would clear the other fields).

Fix:
`ReviewActions` now injects the existing `InboxTaskPatchApi` (the hand-built-body `PATCH /tasks/{id}` interface already provided by Hilt in `InboxModule`) and sends a `JsonObject` with only `highPrio: false`, with the task's version as `If-Match`. No new interface was added. The unflag test captures the body and asserts it serialises exactly to `{"highPrio":false}`, checks the `If-Match` value `"4"`, and confirms the generated `TasksApi` is no longer called. The refused/offline unflag test now stubs the patch API.

Validation:
- `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'` - Pass

### CR-4 - ReviewActions.nextActions() was production-dead

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActions.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewActionsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioActionsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioViewModelTest.kt`

Problem:
`nextActions()` only wrapped `nextActionsStep()` and was called by tests alone.

Fix:
Removed `nextActions()` and merged its description into the KDoc of `nextActionsStep()`. ReviewActionsTest now calls `nextActionsStep()` (using `.value.nextActions` for the mapping test). In ReviewHighPrioActionsTest the wrapper-only test was removed (its behaviour is covered by the step-load mapping test) and the offline case calls `nextActionsStep()`. The now meaningless `coVerify(exactly = 0) { actions.nextActions() }` line in ReviewHighPrioViewModelTest was removed.

Validation:
- `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'` - Pass

### CR-5 - Hard-to-read nested update in unflagHighPrio

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewViewModel.kt`

Problem:
The success branch nested `state.update`, `copy`, two `map` calls and a formatter-split `if`.

Fix:
Added a private helper `StepData<List<ReviewTask>>.replace(id, transform)` next to the existing `StepData.map` helper. `unflagHighPrio` now calls it in one line. Behaviour is unchanged.

Validation:
- `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'` - Pass

## Not fixed

### CR-2 - No tests for the step 6 High prio block

Status:
Out of scope

Reason:
The parent worker did not assign it to this fixer (it is test-writer work). The new unflag body assertion covers part of it.

### CR-3 - DashboardRepository High prio loading is untested

Status:
Out of scope

Reason:
The parent worker did not assign it to this fixer (it is test-writer work).

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintFormat ktlintCheck` - Pass (no further format changes)
- `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'` - Pass, 226 tests in 20 classes, 0 failures, 0 skipped. Hilt compilation of the new `ReviewActions` dependency succeeded.

Full test suite:
- Not run (the parent worker runs `.taskcheck`)

Lint/type-check/build:
- `./gradlew ktlintCheck` - Pass; compile of main and unit test sources - Pass

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
2 (CR-2 and CR-3, not assigned to this fixer)

## Final status

All validated findings fixed and validation passed.
