# Fix Report

Date: 2026-12-07

Task: web-inbox-project-inline (inline project choice in inbox processing)

Scope: current task, findings of reviews/web-inbox-project-inline/review.md plus the test-writer note

## Fixed findings

### CR-1 (P1) — Phase-1 demo e2e still uses the removed "To project" flow

Files changed:
- `web/e2e/phase1/demo.spec.ts`

Problem:
The "Measure the shed" step pressed `p` in processing mode, used `form.prompt select`, the label
"New project title" and a "Move" button, all removed by this task. The e2e would fail against the
new UI.

Fix:
The step now selects `new` ("New project…") in `.project-choice select`, fills the field labelled
"New project name" with "Garden shed", blurs it (action keys are ignored while typing) and presses
`n`. The assertions on the created project and the item as its next step are unchanged; the comment
describes the inline flow. A grep of `web/e2e` for `form.prompt select`, "New project title" and
"To project" finds no other use.

Validation:
- `cd web && npm run e2e:typecheck` — Pass
- e2e run itself not executed (needs the full stack), as instructed by the parent worker

### CR-3 (P3) — Captured project cleared when acting before the project list loaded

Files changed:
- `web/src/app/features/gtd/inbox/inbox-page.ts`
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`

Problem:
`projectChoice` resolved the item's `projectId` only against the loaded open projects. Before
`ProjectStore` had loaded, the choice fell back to None, so an action sent `projectId: null` and
cleared the captured project.

Fix:
While `this.projects.loaded()` is false, `projectChoice` returns the item's own `projectId` (or None
when it has none), so no PATCH changes the project. Added the regression test "keeps the captured
project without a PATCH while the projects are not loaded" (project list request never answers;
pressing `n` sends no update and moves with `{ list: 'NEXT' }`). Without the fix the choice is None
and the PATCH `{ projectId: null }` would be sent, failing the test.

Validation:
- `cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox` — Pass (144 tests)

## Not fixed

### Test-writer note — createdProjects branch in projectChoice hard to reach in tests

Status:
Invalid (no change needed)

Reason:
The branch covers a retry after another item was current between the failed attempt and the retry;
it is intended behavior, and the parent worker asked to keep it.

## Validation summary

Focused tests:
- `cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox` — 2 files, 144 passed
- `cd web && npm run e2e:typecheck` — Pass

Full test suite:
- Not run (parent worker runs `.taskcheck`)

Lint/type-check/build:
- `npx prettier --check` on the three changed files — Pass
- `npx eslint` on the three changed files — Pass (no output)

`.taskcheck`:
- Not run (Gradle excluded by the parent worker; parent runs it)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
