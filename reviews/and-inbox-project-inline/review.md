# Code Review

Date: 2026-12-07

Task: and-inbox-project-inline - Android inbox: choose the project inline, default None

Scope: implementation commit f1968e905 (`git diff f1968e905~1 f1968e905`); HEAD 99cd8eead differs from it only in `tasks/and-inbox-project-inline.md` (assumptions). Committed code only; the uncommitted test changes of the parallel test-writer were not reviewed.

Requirements:
- tasks/and-inbox-project-inline.md (acceptance criteria and the two recorded assumptions)
- SPEC.md section 5.3 (Inbox processing mode)
- AGENTS.md project notes and conventions
- Server contract read for the PATCH and move semantics: server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/TaskService.kt (move keeps the project when `projectId` is omitted; PATCH `projectId: null` clears it)

Git range:
- Branch: main
- HEAD: 99cd8eead
- Base/start: f1968e905~1
- Commits reviewed: 1 (f1968e905)

Summary: 0 P0, 1 P1, 0 P2, 4 P3

Review method: code reading only. Per the parent's instruction Gradle was not run (a test-writer works on the inbox tests in parallel).

Criteria checked against the code:
- Project chip row (None, active projects, "+ New project…" with name field, single selection): implemented in `InboxScreen.kt` `ProjectRow`; the selection is modelled so that None, one project and New are mutually exclusive (`selectProject` clears `newProject`, `selectNewProject` clears `projectId`).
- Default None, captured active `#project` preselected, never the first project: `InboxViewModel.clarificationOf` keeps `task.projectId` only if it is among the active projects; the old `state.projects.firstOrNull()` fallback is gone.
- Next/Waiting/Schedule/Someday file under the selection, None clears via the task PATCH: `Clarification.patchFrom` emits `projectId` (JsonNull for None) and `InboxRepository.withProject` resolves the selection before `clarify`; the move requests no longer carry a `projectId`. Done/Tickler keep the current project and conversions/Trash save nothing, matching the recorded assumption.
- New project: actions that use the project are disabled while the name is blank (`InboxUiState.enabled`, also enforced in `choose`/`confirmPrompt`); the project is created on the action and reused on a retry with the same title via `createdProjects`; Next makes the item the next step of a stalled project.
- "To project" button, prompt branch and strings removed; Next is chip tap plus Next.
- Strings added in English and German.

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Committed unit tests still use the removed "To project" API; acceptance criterion 7 is not met at this revision**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxRepositoryTest.kt` (also `InboxViewModelTest.kt`, `InboxActionsTest.kt`, `InboxScreenTest.kt` in the same folder)
    - Category: Tests
    - Problem: The implementation commit removes `InboxAction.ToProject`, `ProjectChoice` and `InboxActionKind.PROJECT`, but the committed tests still reference them (`git grep` at HEAD: 18 matches in InboxRepositoryTest, 8 in InboxViewModelTest, 6 in InboxActionsTest, 2 in InboxScreenTest). The test source set therefore does not compile at f1968e905, so `testDebugUnitTest` and `sh scripts/check.sh` cannot pass, and none of the behaviour required by criterion 7 (default None, captured `#project`, Next/Waiting/Someday/Schedule with and without a project, clearing a captured project, new project with blank name disabled and retry reuse) is covered by committed tests.
    - Why it matters: Criterion 7 requires these tests and a passing check; `done` would fail the check.
    - Suggested fix: Complete the test rewrite now in progress (repository: PATCH body contains `projectId` / `projectId: null` before the move, created project reused on retry, next step only for a stalled project on Next, Done/Tickler keep the project; view model: default None, captured active project, non-active project starts as None, `enabled` false for Next/Waiting/Schedule/Someday with a blank new name; Compose: chip row tags and the name field). Then re-run `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh`, and re-review the final revision.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | Projects empty state still tells the user to use "To project"**
    - File: `android/app/src/main/res/values/strings_projects_lists.xml:54` and `android/app/src/main/res/values-de/strings_projects_lists.xml:54` (asserted in `android/app/src/test/java/ch/sonensei/cockpit/gtd/projects/ProjectsScreenTest.kt:261`)
    - Category: Quality
    - Problem: `projects_empty` reads "... turn an inbox item into one with “To project”" / "... mit „Zum Projekt“ eines", an action this task removes.
    - Why it matters: User-facing text points to a button that no longer exists.
    - Suggested fix: Reword to the new flow (for example "+ New project…" in the inbox Project row) in both languages and update the ProjectsScreenTest assertion. The file is outside the task's `touches`, so the parent may decide to do it here or in a follow-up task.

- [ ] **CR-3 | SPEC.md section 5.3 still lists "To project" as a processing action; no deviation recorded**
    - File: `SPEC.md:280`
    - Category: Quality
    - Problem: The task deliberately removes the "To project" action, but the spec still lists it and the recorded assumptions cover only the project semantics, not this deviation.
    - Why it matters: AGENTS.md requires a deviation from SPEC.md to be recorded; the spec is the source of truth for later tasks (the web counterpart `web-inbox-project-inline` makes the same change).
    - Suggested fix: Record the deviation with `tasks.py assume` (or coordinate a small SPEC.md wording change with the web task: project chosen inline, "+ New project…").

- [ ] **CR-4 | Misleading fallback in `confirmLabel`**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:708`
    - Category: Quality
    - Problem: The former `else -> R.string.inbox_confirm_project` became `else -> R.string.inbox_confirm_tickler`, duplicating the TICKLER branch. Only WAITING, SCHEDULE and TICKLER reach the prompt panel, so the branch is unreachable, but it suggests that other kinds confirm with "Hide until then".
    - Why it matters: A future prompt kind would silently get the tickler label.
    - Suggested fix: Make the unreachable case explicit (for example `else -> error("...")`, as `InboxPrompt.action` does) or list the kinds exhaustively.

- [ ] **CR-5 | Two parallel definitions of which actions use the project; a selected project that stops being active shows no selection**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxActions.kt:101`, `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModel.kt:111`, `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:477-481`
    - Category: Quality
    - Problem: `InboxAction.usesProject()` (repository: what is saved) and `InboxActionKind.usesProject()` (UI: what is disabled) are two hand-kept lists of the same four actions; if one changes without the other, an action could be enabled with a blank new-project name, or save a project the UI did not gate. Separately, once the user has chosen a project in the inline edit, `clarificationOf` keeps it even if that project later leaves the active list (completed or dropped elsewhere while processing); then no chip in the row is selected, contrary to "exactly one is selected", and Next would still PATCH that project id.
    - Why it matters: Small drift risk and an edge case where the screen does not show what will be saved.
    - Suggested fix: Derive one predicate from the other (for example map the kind to its action family in one place), and in `clarificationOf` treat an edited `projectId` that is no longer among the active projects as None, as is already done for the item's own project.

## Review conclusion

Material issues found; fix before completing the task. CR-1 (tests not updated, test sources do not compile at the reviewed commit) must be resolved and the final revision re-reviewed; the production code itself meets the acceptance criteria as read, with only low-priority findings.
