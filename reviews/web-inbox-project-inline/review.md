# Code Review

Date: 2026-12-07

Task: web-inbox-project-inline - Web inbox: choose the project inline, default None

Scope: implementation commit 982dcda9c on top of base 290491fec (`git diff 290491fec..982dcda9c`)

Requirements:
- tasks/web-inbox-project-inline.md (acceptance criteria and notes)
- Android reference implementation and-inbox-project-inline (commit 5694e0343), for parity
- AGENTS.md project notes (i18n, e2e selector hygiene), SPEC.md section 5.3

Git range:
- Branch: main
- HEAD: 982dcda9c
- Base/start: 290491fec3ba2e0c948171f02ea44550c996d892
- Commits reviewed: 1

Summary: 0 P0, 1 P1, 0 P2, 2 P3

Verified as correct:
- Default None; the captured open project is preselected; the first project is never preselected (`projectChoice`, inbox-page.ts:130-139).
- Clearing works through the task PATCH: `clarificationPatch` sends `projectId: null` when the chosen project differs from the item's (inbox-actions.ts:160). The move request no longer carries `projectId`.
- `usesProject` covers next, waiting, schedule and someday. Done and tickler keep `task.projectId`. Reference, calendar and trash do not save attributes.
- A blank "New project…" name blocks the project actions everywhere: buttons (`[disabled]`), keys (`choose` checks `enabled`), and the prompt confirm (`promptValid` checks `enabled`, and `confirmPrompt` checks `promptValid`).
- A new project is created only when an action runs. A failed move keeps it in `createdProjects`, and the retry preselects it, or reuses it when the same name is typed again. The entry is dropped after success.
- A stalled target project gets the item as its next step after Next, as before.
- "To project" is gone from the actions, the keys (`p` maps to nothing in processing mode), the en/de xlf files and the unit tests. Inbox help texts under web/src no longer mention it.

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Phase 1 e2e still drives the removed To project flow**
    - File: `web/e2e/phase1/demo.spec.ts:144`
    - Category: Tests
    - Problem: Lines 144-152 still press `p` in processing mode to open the "To project" prompt. They then use `form.prompt select`, the label `New project title` (now `New project name`) and the `Move` button. The `p` key does nothing now, so the `form.prompt select` locator never appears and the test fails. The comment at 144 still describes "the New project path of To project". The commit only updated the earlier part of test 2 (lines 109-115).
    - Why it matters: Acceptance criterion 5 requires removing To project everywhere. The Phase 1 demo e2e (also run by the phase demos) is broken. `.taskcheck` does not run e2e, so the failure would only show up later.
    - Suggested fix: Rewrite the step to use the inline flow. Select `New project…` in `.project-choice select`, fill `New project name` with `Garden shed`, then press `n`. Update the comment. Run the phase1 e2e against the real stack.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | SPEC.md still lists a "To project" action**
    - File: `SPEC.md:280`
    - Category: Quality
    - Problem: The Inbox processing actions in SPEC.md section 5.3 still include `To project`. The web and Android apps no longer have this action.
    - Why it matters: SPEC.md is the source of truth and now contradicts both clients. This is outside the task's `touches`, so record it as an assumption or a follow-up rather than editing SPEC.md here.
    - Suggested fix: Record an assumption with `tasks.py assume`, or file a small task to update section 5.3 to describe the inline project choice (default None).

- [ ] **CR-3 | A captured project is cleared when the project list is not loaded**
    - File: `web/src/app/features/gtd/inbox/inbox-page.ts:138`
    - Category: Correctness
    - Problem: `projectChoice` falls back to None whenever the item's `projectId` is not in `openProjects()`. That includes the case where `ProjectStore` has not loaded yet or failed to load. Next, Waiting, Schedule or Someday then send `projectId: null` and silently remove a project captured with `#project`. The Android reference does the same, so this keeps parity, but it conflicts with the owner's "no dangerous defaults" note.
    - Why it matters: A slow or failed project load during processing can drop project links the user entered on capture.
    - Suggested fix: Optionally, until projects have loaded, keep the item's own `projectId` (or disable the project actions). Do the same on Android, or record it as a known limitation.

## Review conclusion

Material issues found; fix before completing the task.

## Round 2

Date: 2026-12-07

Reviewed revision: 3edd061c4aedafaae5c3a1c5ba99b7c014c442c6 (delta `git diff 982dcda9c..3edd061c4 -- web`: test-writer tests, CR-1 and CR-3 fixes). The branch was since rebased to 3e0dad7ce; `git diff 3edd061c4..3e0dad7ce -- web` is empty (only `tasks/web-inbox-project-inline.md` differs), so this review applies to it unchanged.

Summary: 0 P0, 0 P1, 0 P2, 0 P3 (new)

Round-1 findings:
- CR-1 (P1): fixed. `web/e2e/phase1/demo.spec.ts:144-153` now selects `new` in `.project-choice select` (the option value is `NEW_PROJECT = 'new'`, inbox-page.ts:40), fills the field labelled `New project name` (matches `@@inbox.project.name` in inbox-page.html:141), blurs it so the `n` key is not swallowed by the text input, and presses `n`. The following assertions on the created "Garden shed" project are unchanged. No uses of `form.prompt select`, `New project title` or `To project` remain under `web/e2e`. The phase1 e2e itself was only type-checked, not run against the stack; the parent worker must record that criterion's evidence accordingly.
- CR-2 (P3): unchanged in code, as suggested (outside the task's touches); the parent records the SPEC.md drift as an assumption or follow-up.
- CR-3 (P3): fixed. `projectChoice` returns the item's own `projectId` while `ProjectStore.loaded()` is false (inbox-page.ts:135-136). `ListStore.load` sets `loaded` only on success, so a failed project load also keeps the captured project instead of sending `projectId: null`. The regression test "keeps the captured project without a PATCH while the projects are not loaded" covers it.

New tests (inbox-page.spec.ts, inbox-actions.spec.ts) assert observable behavior: requests sent (PATCH presence and body, move body), disabled state of the submit button, ignored W and S keys with a blank new project name, no carry-over of a chosen project to the next item, and the retry reuse of a project created by a failed attempt. No existing tests were weakened.

Observation, not a finding: while projects are still loading and the item has a captured project, the select has no matching option and briefly shows no selection. This is transient and harmless (the save keeps the project).

## Round 2 conclusion

No material issues found.
