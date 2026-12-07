# Code Review

Date: 2026-12-07

Task: and-inbox-project-inline - Android inbox: choose the project inline, default None

Scope: round 2, final code of the task. Task diff `git diff e5cdd43db HEAD -- android` (the parent named it `f1968e905~1..c189d8cd1`; after the rebase those commits are ebb1d4ae2, a33b96206 and 8352fafe6, and `git diff c189d8cd1 HEAD -- android` is empty, so the reviewed Android tree is identical). Committed code only; an uncommitted change to `InboxActionsTest.kt` from the test-writer running in parallel was not reviewed.

Requirements:
- tasks/and-inbox-project-inline.md (acceptance criteria and the three recorded assumptions, including the SPEC.md section 5.3 deviation)
- SPEC.md section 5.3 (Inbox processing mode)
- AGENTS.md project notes and conventions
- Round-1 findings: reviews/and-inbox-project-inline/review.md (CR-1 to CR-5, earlier version), reviews/and-inbox-project-inline/tests.md (TW-1); fix report reviews/and-inbox-project-inline/fixes.md

Git range:
- Branch: main
- HEAD: 8352fafe6
- Base/start: e5cdd43db (merge base with origin/main)
- Commits reviewed: 3 (ebb1d4ae2 implementation, a33b96206 tests, 8352fafe6 fixes)

Summary: 0 P0, 0 P1, 0 P2, 1 P3

Review method: code reading only. Per the parent's instruction Gradle was not run (a test-writer runs Gradle in parallel). The fixer reports `ktlintFormat ktlintCheck testDebugUnitTest` for the inbox and projects packages as passing (434 tests); `lintDebug`, the full unit suite and `sh scripts/check.sh` remain for the parent to run and record.

Status of the round-1 findings:
- CR-1 (tests used the removed API, criterion 7 uncovered): resolved. `git grep` for `ToProject`, `ProjectChoice`, `InboxActionKind.PROJECT` and the removed string names finds nothing under `android/`; the only "To project" hit is the negative assertion in `InboxScreenTest.kt:363`. The rewritten tests in `InboxActionsTest`, `InboxRepositoryTest`, `InboxViewModelTest` and `InboxScreenTest` cover the default (None, captured active project, non-active project), Next/Waiting/Schedule/Someday with and without a project, clearing via `projectId: null`, Done/Tickler keeping the project, the blank new-project name disabling exactly the project actions (also through `choose`/`confirmPrompt`), creation on the action, retry reuse and the next-step only on Next. They assert request bodies and If-Match headers against a mock server rather than internals.
- CR-2 (Projects empty state named "To project"): resolved in EN and DE (`strings_projects_lists.xml:54`), labels match `inbox_project` / `inbox_project_new`; `ProjectsScreenTest.kt:261` updated to the new text.
- CR-3 (SPEC.md deviation unrecorded): resolved by the recorded assumption in the task file (third ASSUMPTION line).
- CR-4 (misleading `confirmLabel` fallback): resolved, `InboxScreen.kt:708` now `error("$this needs no prompt")`, consistent with `InboxPrompt.action`. Only WAITING, SCHEDULE and TICKLER reach `PromptPanel` (CALENDAR is rendered by `ToCalendarDialog`), so the branch cannot be hit.
- CR-5 (two definitions of the project actions; stale selection): first half resolved. `InboxAction.kind()` is an exhaustive `when` over the sealed interface and `InboxAction.usesProject()` delegates to the single `PROJECT_KINDS` set (`InboxViewModel.kt:110-113`). The second half was not addressed; see CR-1 below.
- TW-1 (Done/Tickler after a failed Next with None re-attached the cleared project): resolved. `InboxRepository.kt:131-133` now uses the saved version's `projectId` whenever a newer saved version exists, including null; the regression test `done after a failed next that cleared the project keeps it cleared` asserts that only the `{"projectId":null}` PATCH is sent and Done completes version 4.

New problems introduced by the fixes: none found. The `kind()` mapping has no `else`, so a new `InboxAction` subtype fails compilation instead of silently skipping the project; the TW-1 change does not alter the path without a saved version.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | An edited project that stops being active stays selected invisibly and is still saved (remaining part of round-1 CR-5)**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModel.kt:378-379`, `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:241-247`
    - Category: Correctness
    - Problem: `clarificationOf` filters `projectId` against the active projects only for the item's own clarification; an inline edit (`l.edit`) is returned unchanged. If the user picks project P and P is then completed or dropped elsewhere while the item is open (the projects flow updates), the Project row shows no chip selected (P is no longer in `state.projects`, and None is not selected because `projectId != null`), yet Next/Waiting/Schedule/Someday still PATCH `projectId` P and Next may try to make it the next step. fixes.md lists CR-5 as fixed and "Not fixed: None", but this part was not changed.
    - Why it matters: Criterion 1 says exactly one chip is selected; in this case none is, and the item is filed under a project the screen no longer shows. Rare (needs a concurrent project change during processing), hence low.
    - Suggested fix: In `clarificationOf`, apply the same active-project check to the edited clarification (treat an edited `projectId` not in `active` as None), and add a view-model test that removes the chosen project from the active list and asserts None is selected and Next sends no project. Alternatively record it as accepted, but then mark CR-5 as partially fixed in quality.json rather than fixed.

## Review conclusion

No material issues found. All round-1 P1 findings and TW-1 are resolved at HEAD and the fixes introduced no new problems; one low-priority edge case (CR-1, the unaddressed half of round-1 CR-5) remains for the parent to fix or accept. The parent still has to run and record `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` for criterion 7, and to review the test-writer's uncommitted `InboxActionsTest.kt` change if it is committed.
