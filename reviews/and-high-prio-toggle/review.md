# Code Review

Date: 2026-12-17

Task: and-high-prio-toggle - Android high prio toggle and more-than-3 hint (round 2, final revision)

Scope: all task changes `git diff 32564acdf..7985d64f2` (task commits 318d14d41, b1535edb9, 6b0259178, fc588bd8e, e86d6e57e, d0a0fff4f, 7985d64f2 plus merges of main that bring no task-scoped code), Android only. Reviewed by reading code and tests; Gradle was not run (parent's instruction: a test-writer runs it in parallel).

Requirements:
- tasks/and-high-prio-toggle.md (acceptance criteria; recorded assumptions on counting via the dashboard summary, the create form waiting for the hint, and Inbox flag only with Next/Waiting/Schedule; owner note deferring CR-2 and CR-3)
- SPEC.md §5.2 (high prio rules, "more than 3" hint), §5.3 (display)
- AGENTS.md project notes (conventions, i18n EN+DE, lint)
- Round-1 review (this file, previous revision) and reviews/and-high-prio-toggle/tests.md
- Existing Android conventions in gtd/task and gtd/inbox

Git range:
- Branch: main
- HEAD: 7985d64f220b6a0c8b4c0cbb2c5d9d8ae43fb415
- Base/start: 32564acdf55208fe6c7a7b2389848a6aac942110
- Commits reviewed: 10 (7 task commits, 3 merges)
- Uncommitted changes: none

Summary: 0 P0, 0 P1, 0 P2, 2 P3 (both deferred by the owner as accepted)

## Changes since round 1

- Production code: only 7985d64f2 (TW-1), which adds `state.problems[TaskField.HIGH_PRIO]?.let { ProblemText(TaskField.HIGH_PRIO, it) }` under `HighPrioSwitch` (`TaskDetailScreen.kt:986`). This is correct and needed: round 1 added `HIGH_PRIO("highPrio")` to `TaskField`, so `refused()` (`TaskDetailViewModel.kt:779`) placed a server `highPrio` problem on the field and suppressed the `Failed` message, but nothing rendered it. Now it shows with the field's error test tag, like the other fields; `requiredMessage` is not reached because only `FieldProblem.Server` is ever set for this field. `changed()` (`TaskDetailViewModel.kt:1065`) clears the problem only when `savedHighPrio` changes, consistent with the other fields.
- Tests: `TaskDraftHighPrioTest`, `TaskDetailHighPrioViewModelTest`, `TaskDetailHighPrioScreenTest`, `InboxHighPrioRepositoryTest`, `InboxHighPrioHintTest`, `InboxHighPrioScreenTest`, `HighPrioCounterTest`, plus plural strings in `HighPrioAgeTest`.

## Round-1 findings status

- CR-1 (P1, task detail/create tests missing): resolved. `TaskDraftHighPrioTest` covers `createRequest` (sent only when allowed and on), the PATCH (sent only when allowed and changed, not on a move to SOMEDAY or into the tickler, sent after a move from SOMEDAY to Next) and server error mapping. `TaskDetailHighPrioViewModelTest` covers the edit hint above 3, none at exactly 3 or without a count, none when already flagged or cleared or refused, the move to Someday, clearing the hint message, and the create path (hint kept for the closing form, no message at 3 or without count, no count for an unflagged task, offline create). `TaskDetailHighPrioScreenTest` covers the switch on/off and PATCH, disabled on SOMEDAY, the TW-1 problem text, the create form showing the hint before closing and closing at once without a hint, and EN/DE plurals.
- CR-4 (P3, InboxRepository untested): resolved. `InboxHighPrioRepositoryTest` exercises the real repository with fakes for Next/Waiting/Schedule (flag patched with the cached version), Someday/Tickler/Done/Trash (no `highPrio` sent, other changes still sent), the `clarified` retry cache in both directions, and a reloaded item newer than the cache.
- CR-2, CR-3 (P3): unchanged in code, deferred by the owner as accepted (task note "unhold by Peter Gürtler"). Kept below for the record.

## What was checked and found correct

- Criterion 1: task form switch (`HighPrioSwitch`, toggleable row with `Role.Switch`, disabled and off on SOMEDAY or with a tickler), `TaskDraft.highPrio` loaded from the task, sent in `createRequest` and in the PATCH through `source.update(task, patch)` with the task version (If-Match unchanged). Inbox chip (`InboxTags.HIGH_PRIO`) edits `Clarification.highPrio`; `patchFrom` sends it only when changed; the repository keeps the saved value for actions that clear or ignore it.
- Criterion 2: hint only when the saved result newly has the flag and the count is above `HIGH_PRIO_HINT_THRESHOLD` (3); a failed count yields no hint and never turns a saved change into an error; cancellation is rethrown. EN text matches SPEC wording; DE plural present. Non-blocking: shown as a snackbar; the create form stays read-only while the hint shows (`readOnly` includes `created != null`), so no double create, and Back closes at once.
- Criterion 3: tests listed above are present and assert behavior through public state, request bodies and the Compose tree rather than internals; no existing test was weakened (the `HighPrioAgeTest` change only adds the new plurals to its known-strings check). Running Gradle and `scripts/check.sh` is the parent's evidence to record; it was not run in this review.
- No secrets, no logging of user content, no new dependencies; the Hilt `DashboardApi` provider is the only one in the app.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | Hint snackbar duration differs between task form and Inbox** (deferred by the owner, accepted)
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt:1284`
    - Category: Quality
    - Problem: `DetailMessage.HighPrioHint` uses the generic branch of `MessageEffect` (`SnackbarDuration.Short`, no dismiss action), while the Inbox shows the same two-sentence hint with `SnackbarDuration.Long` and `withDismissAction = true` (`InboxScreen.kt:265`).
    - Why it matters: The same hint behaves differently on two screens; a Short snackbar may be brief for the two-sentence text.
    - Suggested fix: Give `HighPrioHint` its own branch with the Inbox duration and dismiss action (the create-form screen test that advances past the short snackbar would need its wait adjusted).

- [ ] **CR-3 | Saving waits for the high-prio count request before finishing** (deferred by the owner, accepted)
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt:706` (also :754; `InboxViewModel.kt:412`)
    - Category: Correctness
    - Problem: After a successful PATCH/create/process, `highPrioHint(highPrioCount)` (a dashboard summary GET) is awaited before `busy = false` and the result are written to state; a slow summary request keeps the form or item busy until the HTTP timeout although the change is already saved.
    - Why it matters: Visible save result is delayed in the slow-network case; low impact in normal use.
    - Suggested fix: Apply the save result first, then fetch the count separately and set the hint when it arrives.

## Review conclusion

No material issues found.
