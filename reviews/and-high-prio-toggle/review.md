# Code Review

Date: 2026-12-16

Task: and-high-prio-toggle - Android high prio toggle and more-than-3 hint

Scope: task commits 1f82bcd47, b712987f2, d0af0522d (`git diff 3e94b33ac..d0af0522d`), Android only. Reviewed by reading code; Gradle was not run (parent's instruction).

Requirements:
- tasks/and-high-prio-toggle.md (acceptance criteria, recorded assumption on counting via dashboard summary and the create form waiting for the hint)
- SPEC.md §5.2 (high prio rules, "more than 3" hint), §5.3 (display)
- AGENTS.md project notes (conventions, i18n EN+DE, lint)
- Existing Android conventions in gtd/task and gtd/inbox

Git range:
- Branch: main
- HEAD: d0af0522d
- Base/start: 3e94b33ac0684f3967070a58e8afd771cc80d35e
- Commits reviewed: 3
- Uncommitted changes: none

Summary: 0 P0, 1 P1, 0 P2, 3 P3

## What was checked and found correct

- Task form: `TaskDraft.highPrio` is loaded from the task, sent in `createRequest` only when allowed and true, and in the PATCH only when allowed and changed (`TaskField.HIGH_PRIO`), so a move to SOMEDAY or into the tickler lets the server clear the flag instead of sending a contradicting value (SPEC §5.2). The PATCH still goes through `source.update` with the task version (If-Match as before). The switch is disabled and shown off on SOMEDAY or with a tickler.
- Hint in the edit path fires only when the saved result is high prio and the task was not before; in the create path only when the created task is high prio. The create form stays read-only (`readOnly` includes `created != null`) while the hint shows, so no double create; it closes when the message is dismissed.
- Inbox: `Clarification.highPrio` is part of `patchFrom` and `of`; for Someday/Tickler/Done the repository replaces it with the last saved value (`savedHighPrio`, respecting the `clarified` retry cache), so nothing is sent for actions that clear or ignore it. Hint only for Next/Waiting/Schedule after `Processed`.
- `DashboardHighPrioCounter` rethrows cancellation and swallows other failures to `null` (no hint), matching the recorded assumption; the server `highPrio` section `total` counts all open high-prio tasks of any list (DashboardSummaryService.highPrioTasks). No other `DashboardApi` provider exists, so the new Hilt binding does not duplicate one.
- EN and DE plural strings added; English text matches SPEC wording.
- Existing tests constructing `InboxViewModel` positionally still compile against the new optional `highPrioCount` parameter (it sits before the trailing `uptimeMs` lambda, all callers use the trailing-lambda form or named args).

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Task detail / task create toggle and hint have no tests**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt:463` (also :454, :706, :754; `TaskDetailScreen.kt:332`, `:1354`)
    - Category: Tests
    - Problem: The only test added is `InboxHighPrioToggleTest` (Inbox). Nothing in `android/app/src/test` references `savedHighPrio`, `HIGH_PRIO_SWITCH`, `DetailMessage.HighPrioHint` or `tasks_high_prio_hint` (grep confirmed). Untested: `TaskDraft.patch` sending `highPrio` only when allowed and changed (and not on a move to SOMEDAY/tickler), `createRequest` carrying `highPrio`, the edit-save hint (above 3, not at 3, not when already flagged, not when the count fails), the create-path hint and the create form waiting for the hint before closing (`hintPending`), and the switch itself (enabled/disabled, toggling edits the draft). No Compose/Robolectric test covers the Inbox chip (`InboxTags.HIGH_PRIO`) or either snackbar text.
    - Why it matters: Acceptance criterion 3 requires "Unit/Robolectric tests for toggle and hint"; half of criterion 1 (task detail / task create) and of criterion 2 has no verification. The create-form close logic is regression-prone (a mistake would either close before the hint or never close).
    - Suggested fix: Add unit tests for `TaskDraft.patch`/`createRequest` high prio cases and `TaskDetailViewModel` save/create hint cases (inject `highPrioCount`), plus Robolectric Compose tests for the detail switch (including disabled on SOMEDAY), the Inbox chip, and the create form closing only after the hint is dismissed.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | Hint snackbar duration differs between task form and Inbox**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt:1305`
    - Category: Quality
    - Problem: `DetailMessage.HighPrioHint` falls into the generic branch and is shown with `SnackbarDuration.Short` and no dismiss action, while the Inbox shows the same two-sentence hint with `SnackbarDuration.Long` and `withDismissAction = true` (`InboxScreen.kt:196`).
    - Why it matters: The same hint behaves differently on two screens; a Short snackbar may be too brief to read the two-sentence text.
    - Suggested fix: Show `HighPrioHint` with the same duration and dismiss action as the Inbox (a dedicated branch in `MessageEffect`).

- [ ] **CR-3 | Saving waits for the high-prio count request before finishing**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt:706` (also :754; `InboxViewModel.kt:306`)
    - Category: Correctness
    - Problem: After a successful PATCH/create, `highPrioHint(highPrioCount)` (a GET of the dashboard summary, which loads all tasks server-side) is awaited before `busy = false`, the cleared draft and the result are written to state. A slow or hanging summary request keeps the form busy until the HTTP timeout even though the change is already saved.
    - Why it matters: The hint is specified as non-blocking; the count currently delays the visible save result. Low impact in normal use because the server is reachable right after the save.
    - Suggested fix: Apply the save result first, then fetch the count in a separate step and set the hint message when it arrives (for the create form, keep it open only while that fetch is in flight, or show the hint on the list it returns to).

- [ ] **CR-4 | InboxRepository high-prio handling is not tested**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxRepository.kt:107`, `:149`
    - Category: Tests
    - Problem: `InboxHighPrioToggleTest` mocks `InboxRepository`, so the repository logic that replaces the flag with the last saved value for Someday/Tickler/Done (including the `clarified` retry cache) and sends `highPrio` in the PATCH for Next/Waiting/Schedule is never exercised.
    - Why it matters: This is where the "do not send for actions that clear it" rule lives; a regression would not be caught.
    - Suggested fix: Add repository tests (MockWebServer or mocked APIs, as in the existing InboxRepository tests) asserting the PATCH body for Next with the flag set and the absence of `highPrio` for Someday/Tickler.

## Review conclusion

Material issues found; fix before completing the task.
