# Fix Report

Date: 2026-12-17

Task: and-high-prio-toggle - Android high prio toggle and more-than-3 hint

Scope: current task (base 32564acdf55208fe6c7a7b2389848a6aac942110, commits 32564acdf..HEAD)

## Fixed findings

### TW-1 - server problem at highPrio not shown in the task form

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt` (commit 7985d64f2, applied by the parent worker; verified here, no further change)

Problem:
When the server refused a save with a field error at `highPrio`, the ViewModel stored it in `state.problems[TaskField.HIGH_PRIO]`, but `EditFields` never rendered it. The form stayed open with no visible reason for the failed save.

Fix:
One line after `HighPrioSwitch(draft, callbacks, enabled)` in `EditFields`:
`state.problems[TaskField.HIGH_PRIO]?.let { ProblemText(TaskField.HIGH_PRIO, it) }`.

Verification by reading the code:
- The line follows the pattern used for the other fields. `ProblemText` shows `FieldProblem.Server.message`, or the generic invalid text when the message is blank. It uses error color and the `TaskDetailTags.error(field)` test tag, so the problem shows the same way as at title, estimate, waiting-for, and the other fields.
- `HighPrioSwitch` is a plain `Row` with no `supportingText` slot. Putting the text directly under it in the same `Column` is the correct placement, the same as `FormGroup`.
- No double rendering: no other path renders `TaskField.HIGH_PRIO`. `highPrio` maps to a known `TaskField` (`TaskField.ofApi`), so the ViewModel's `unplaced` fallback (`DetailMessage.Failed`) does not also fire for it.
- The problem is cleared correctly. `TaskDetailViewModel.kt` around line 1065 treats `HIGH_PRIO` as changed when `savedHighPrio` differs. This is covered by `TaskDetailHighPrioViewModelTest` `a server problem at highPrio stays until the flag itself is changed`.
- The regression test `TaskDetailHighPrioScreenTest` `a save the server refuses at highPrio shows its problem at the switch` returns `TaskResult.Invalid(mapOf("highPrio" to REFUSED_TEXT), ...)` from the fake source. It toggles the switch, saves, and then asserts that the switch is still on and that `REFUSED_TEXT` is displayed after a scroll. This fails without the line and passes with it. The test was not changed.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*'` - Pass (run by the parent worker after commit 7985d64f2, including the TW-1 test). The fixer did not run Gradle again because another helper uses the same build directory in parallel.

## Not fixed

### CR-2 - P3

Status:
Out of scope (deferred by the task owner)

Reason:
The parent worker decided to defer this low-severity finding. No change was made.

### CR-3 - P3

Status:
Out of scope (deferred by the task owner)

Reason:
The parent worker decided to defer this low-severity finding. No change was made.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*'` - Pass (parent worker run, after 7985d64f2)

Full test suite:
- Not run by the fixer: Gradle runs are left to the parent and the parallel helper to avoid a build directory clash.

Lint/type-check/build:
- ktlintCheck - Pass (part of the focused command above). lintDebug: not run by the fixer.

`.taskcheck`:
- Not run (left to the parent worker; it runs Gradle)

Remaining unresolved findings:
2 (CR-2 and CR-3, P3, deferred by the owner)

## Final status

All validated findings fixed and validation passed.
