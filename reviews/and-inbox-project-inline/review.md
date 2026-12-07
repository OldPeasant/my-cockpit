# Code Review

Date: 2026-12-07

Task: and-inbox-project-inline - Android inbox: choose the project inline, default None

Scope: round 3, final code of the task at eddbadd0e. Full task diff `git diff e5cdd43db eddbadd0e -- android`; the delta since the round-2 review (8352fafe6) is `git diff 8352fafe6 eddbadd0e`. Committed code only.

Requirements:
- tasks/and-inbox-project-inline.md (acceptance criteria and the recorded assumptions, including the SPEC.md section 5.3 deviation)
- SPEC.md section 5.3 (Inbox processing mode)
- AGENTS.md project notes and conventions
- Round-2 review of this task (previous version of this file) and its conclusions

Git range:
- Branch: main
- HEAD: eddbadd0e
- Base/start: e5cdd43db (merge base with origin/main)
- Commits reviewed: 5 (ebb1d4ae2 implementation, e864f22b5 review round 1, a33b96206 tests, 8352fafe6 fixes, eddbadd0e kind mapping test and review round 2); round 3 examined the delta 8352fafe6..eddbadd0e in detail

Summary: 0 P0, 0 P1, 0 P2, 1 P3

Review method: code reading only. Per the parent's instruction Gradle was not run (a test-writer runs Gradle in parallel). The parent still has to run and record `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` for criterion 7.

Delta since round 2:
- `git diff --stat 8352fafe6 eddbadd0e` lists only `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxActionsTest.kt` (+35) and `reviews/and-inbox-project-inline/review.md`. No production code, build file, resource, migration or API file changed, so the round-2 conclusions on the production code carry forward unchanged.

New test `every action belongs to its own button, and an action uses the project exactly when its button does` (`InboxActionsTest.kt:159-190`):
- Compiles against the current code as read: the `ConvertToEventRequest` named arguments (`allDay`, `calendarId`, `start`, `end`, `timeZone`) match the usage in `InboxConvertViewModelTest.kt:153-159`; `InboxAction.kind()` (`InboxActions.kt:101-112`), `InboxAction.usesProject()` (`InboxActions.kt:115`), `InboxActionKind.usesProject()` (`InboxViewModel.kt:111`) and `InboxPrompt.action()` (`InboxViewModel.kt:63-70`) are public; `today` and `id` are existing helpers of the class; the two new imports are used.
- Correct: every expected pair matches the exhaustive `when` in `InboxAction.kind()`, including both `Waiting("Alex")` and `Waiting(null)`. The map keys are distinct (data objects and data classes with different values), so no entry is silently overwritten.
- Meaningful: it pins the action-to-button mapping that `InboxRepository.kt:130` and `InboxUiState.enabled` rely on, checks that the mapped kinds cover all nine `InboxActionKind` entries (a new enum entry without an action fails here), asserts that To calendar does not use the project (the one action missing from the round-2 test at lines 145-157), and checks that the three prompt kinds round-trip through `InboxPrompt.action()` to the same kind. Together with the existing test at lines 145-157 (which asserts the exact project set by value), the project rule is now covered for all ten action shapes.
- Minor observation, not a finding: the assertion at line 185 (`it.kind().usesProject()` equals `it.usesProject()`) is tautological because `InboxAction.usesProject()` is defined as `kind().usesProject()`; it guards only against a future reimplementation that diverges. It is harmless and the rest of the test carries the value, so no change is required.

Carried forward from round 2:
- Round-1 CR-1 to CR-4 and TW-1: resolved (see round 2); unchanged at eddbadd0e.
- Round-1 CR-5: the single-definition half is resolved; the stale-selection half remains as CR-1 below.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | An edited project that stops being active stays selected invisibly and is still saved (remaining part of round-1 CR-5); deferred by the parent**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModel.kt:378-379`, `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:241-247`
    - Category: Correctness
    - Problem: `clarificationOf` filters `projectId` against the active projects only for the item's own clarification; an inline edit is returned unchanged. If the user picks project P and P is then completed or dropped elsewhere while the item is open, the Project row shows no chip selected, yet Next/Waiting/Schedule/Someday still PATCH `projectId` P and Next may try to make it the next step. Unchanged since round 2 (no production code changed).
    - Why it matters: Criterion 1 says exactly one chip is selected; in this case none is, and the item is filed under a project the screen no longer shows. Rare (needs a concurrent project change during processing), hence low.
    - Suggested fix: In `clarificationOf`, apply the same active-project check to the edited clarification (treat an edited `projectId` not in the active list as None), with a view-model test. Status: the parent has accepted and deferred this edge case outside this task; quality.json should record it as deferred/accepted and round-1 CR-5 as partially fixed, not fixed.

## Review conclusion

No material issues found. The only change since round 2 is a correct and meaningful test; no production code changed, so the round-2 assessment stands. The one remaining P3 (CR-1) is deferred by the parent. The parent still has to run and record the Android lint/unit/lintDebug commands and `sh scripts/check.sh` for criterion 7.
