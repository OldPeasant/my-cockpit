# Test Report

Date: 2026-12-07

Task: web-inbox-project-inline - Web inbox: choose the project inline, default None

Scope: base 290491fec3ba2e0c948171f02ea44550c996d892, implementation 982dcda9c1926235eb3cd852675717cc2992d402 (`git diff 290491fec..982dcda9c`). Measured at HEAD d5fc30e913002a0bb2c83784da28f99a4feeccf6, which differs from 982dcda9c only in `tasks/web-inbox-project-inline.md` (no production change). Uncommitted inputs are only the two spec files listed below.

Requirements:
- `tasks/web-inbox-project-inline.md` acceptance criteria (focus on criterion 6, as the parent asked)
- Parent instructions (the list of cases that were not yet covered)
- `docs/ARCHITECTURE.md` "Coverage"

## Test files changed

- `web/src/app/features/gtd/inbox/inbox-actions.spec.ts`
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`

## Tests added or updated

Count: 31 test cases added (8 in `inbox-actions.spec.ts`, 23 in `inbox-page.spec.ts` in a new `describe('inline project')` block, `it.each` rows counted separately). No existing test was changed.

## Requirement coverage

All tests below ran with `cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox` (143 passed) and again in the full `npm run coverage` run (5278 passed).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC2: the default is None; an open `#project` capture is preselected (and kept without a PATCH); the next item starts at None again | `key %s with None sends no project at all`, `preselects the open project captured with the item and keeps it without a PATCH`, `does not carry a chosen project over to the next item` | focused + full | Pass |
| AC3: Waiting, Schedule and Someday with a chosen project send PATCH `projectId`, then a move without `projectId` | `key %s files the item under the chosen project: PATCH, then a move without it` (w, s, m) | focused + full | Pass |
| AC3: Next, Waiting, Schedule and Someday with None send no `projectId` patch | `key %s with None sends no project at all` (n, w, s, m) | focused + full | Pass |
| AC3: None for an item captured with a project clears it (PATCH `projectId: null` before the move) | `key %s with None clears the project captured with the item` (n, w, s, m) | focused + full | Pass |
| Done and Tickler keep the item's project (no `projectId` patch, whatever the choice) | `key %s keeps the project of the item, whatever the choice` (d, t), `Done and Tickler of an item without a project send no project` | focused + full | Pass |
| AC4: a blank new-project name disables the Waiting/Schedule confirm; the W/S keys do nothing | `a blank new project name disables the confirm of the open prompt of key %s` (w, s), `a blank new project name ignores the keys W and S` | focused + full | Pass |
| AC4: a blank name disables the Next/Waiting/Schedule/Someday buttons and the N/M keys | existing `needs a title for a new project and offers only active projects` | focused + full | Pass |
| AC4: the new project is created on Waiting/Schedule/Someday and the item is filed under it (trimmed name; only Next sets the next step) | `key %s creates the new project, then files the item under it` (w, s, m) | focused + full | Pass |
| AC4: a retry after a failed move reuses the created project (also when another item is queued) | `keeps the project a failed attempt created for the retry, with another item queued`, existing `when the server refuses` retry test | focused + full | Pass |
| `clarificationPatch` / `clarificationOf` projectId cases: set, change, clear with null, unchanged omitted, combined with other fields | `sets a project the task did not have`, `changes the project to another one`, `clears the project with null, as a move cannot`, `leaves out an unchanged project, set or not`, `combines a project change with other changes`, `copies the project of the task` | focused + full | Pass |
| `usesProject` covers exactly next/waiting/schedule/someday | `usesProject` describe (2 tests) | focused + full | Pass |
| AC6: `npm run check` and `sh scripts/check.sh` pass | none | none | Not run: the parent runs these; `scripts/check.sh` includes Gradle, which the parent said not to run |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox`

Result:

Pass (2 files, 143 tests). `npx prettier --check` and `npx eslint` on both spec files: clean (after `prettier --write` on `inbox-page.spec.ts`).

## Full test execution

Command:

`cd web && npm run coverage` (the full web Vitest suite with coverage)

Result:

Pass (203 files, 5278 tests).

## .taskcheck

Result:

Not run: `sh scripts/check.sh` runs Gradle for server and android, which the parent said not to run. The parent runs it.

## Bugs found

None. The required behavior matched the acceptance criteria in every new test.

Observation (not a defect): `inbox-page.ts:137` (the `createdProjects` branch in `projectChoice`) was never reached. After a failed move the item keeps the user's "New project…" choice and its name, because `projectChange`/`newProjectName` do not reset when the same item comes back. The retry still reuses the created project through `projectFor`, so the criterion is met. The branch looks unreachable in the current flows and could be dead code. That is up to the code reviewer.

## Coverage

Status: verified (fresh run after the last test additions; exit with all tests passing)

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured separately. Every line the task added or changed in `inbox-actions.ts` is covered. In `inbox-page.ts`, the only uncovered statements on task-changed lines are 134 and 137 (see below).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: `web-inbox-project-inline`, base 290491fec3ba2e0c948171f02ea44550c996d892, implementation commit 982dcda9c1926235eb3cd852675717cc2992d402 (from the parent), measured HEAD d5fc30e913002a0bb2c83784da28f99a4feeccf6 (only a task-file change since 982dcda9c).
- Source/test snapshot identifier (including uncommitted inputs): sha256 `inbox-actions.ts` 6278aed1ee74..., `inbox-page.ts` 487e00ea7e1c..., `inbox-page.html` 76f1794d8dfe..., `inbox-actions.spec.ts` 1cd5bef3ae22..., `inbox-page.spec.ts` c2fb448f7d31... (the same before and after the run).
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/gtd/inbox/inbox-actions.ts`, `inbox-page.ts`. Excluded: `inbox-page.html` and `inbox-page.scss` (a template and styles, which V8 does not instrument as separate files; the template's bindings run through the component tests), `web/src/locale/*.xlf` (translations), `web/e2e/phase1/demo.spec.ts` and `*.spec.ts` (tests).
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 + `@vitest/coverage-v8` 5.0.5; `npm run coverage` in `web/`; the full web suite.
- Run start/completion time and exit status: 2026-12-07T08:25:28+01:00 to 08:26:28+01:00; all 5278 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256 cde511f62390..., mtime 08:26:28), `web/coverage/web/lcov.info` (sha256 227a741c7b70...).
- Evidence outputs are fresh and inputs stayed unchanged: yes (the reports were rewritten by this run, and the source hashes were checked before and after).
- Final run after latest test additions and production fixes: yes (no production fixes happened).

Values below use covered/total (percentage); statements from `coverage-final.json`, lines/branches/functions from the lcov `LH/LF`, `BRH/BRF`, `FNH/FNF` counters.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/inbox/inbox-actions.ts` | 24/24 (100%) | 24/24 (100%) | 8/8 (100%) | 19/19 (100%) |
| `web/src/app/features/gtd/inbox/inbox-page.ts` | 210/217 (96.77%) | 126/134 (94.03%) | 46/48 (95.83%) | 175/176 (99.43%) |
| Aggregate (summed, both files) | 234/241 (97.10%) | 150/158 (94.94%) | 54/56 (96.43%) | 194/195 (99.49%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `inbox-page.ts:137` (statement and branch: offer the project a failed attempt created) | AC4: a retry reuses the created project | Covered behaviorally through `projectFor` (tests listed above). This branch is not reached because the choice persists across the failure. See the observation under Bugs found. |
| `inbox-page.ts:134` (no current item, so None) | Defensive | Not reachable while the project choice is rendered; no test. |
| `inbox-page.ts:249, 285, 297, 390, 370`, `51`, `173` (viewChild arrow) | Older guards in `toCalendar`/`run`/`apply`/the key handler, not changed by this task | Outside the task's changed behavior; no test. |

## Unable to test

- `sh scripts/check.sh` and `npm run check`: left to the parent (Gradle excluded by instruction).
- E2E (`web/e2e/phase1/demo.spec.ts`): not run here. The parent should run it if a criterion needs it.

## Summary

Tests added and all validation passed. The new tests found no production defects. Task-scoped coverage: `inbox-actions.ts` is fully covered. `inbox-page.ts` has one uncovered task line (137), which looks unreachable and is not a gap in required behavior.

## Round 2 (after the fixer, revision 3edd061c4aedafaae5c3a1c5ba99b7c014c442c6)

Scope: `git diff 1148163fa..3edd061c4` (fixes for CR-1 and CR-3, see `fixes.md`). Production change: `inbox-page.ts` line 136, `projectChoice` returns the item's own project (or None) while `ProjectStore` has not loaded. The fixer added the test `keeps the captured project without a PATCH while the projects are not loaded` and rewrote the "Measure the shed" step of `web/e2e/phase1/demo.spec.ts`.

Tests added or updated in round 2: 0. The fixer's test covers the new branch (item with a project, projects pending, an action keeps it without a PATCH). The loaded path is covered by the round-1 tests. The switch from the pending to the loaded state is a recomputation of the same Angular `computed`, and its loaded result is already covered, so no further test was added. The one uncovered arm, the `?? NO_PROJECT` fallback for an item without a project while projects are pending, yields None, which is the same result as the loaded path; low risk, left uncovered.

Focused test execution: `cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox` -> Pass (2 files, 144 tests).

Full test execution (with coverage): `cd web && npm run coverage` -> Pass (203 files, 5279 tests).

E2E: `web/e2e/phase1/demo.spec.ts` not run here; the parent runs it if a criterion needs it.

### Round-2 coverage

Status: verified.

- Task id, base, measured HEAD: `web-inbox-project-inline`, base 290491fec3ba2e0c948171f02ea44550c996d892, measured HEAD 3edd061c4aedafaae5c3a1c5ba99b7c014c442c6 (working tree only changes `tasks/web-inbox-project-inline.md`).
- Snapshot (sha256, unchanged before and after the run): `inbox-actions.ts` 6278aed1ee74..., `inbox-page.ts` f48d217b9cee..., `inbox-page.html` 76f1794d8dfe..., `inbox-actions.spec.ts` 1cd5bef3ae22..., `inbox-page.spec.ts` 8eff438682b9...
- Included files: `web/src/app/features/gtd/inbox/inbox-actions.ts`, `inbox-page.ts`. Exclusions as in round 1.
- Provider, command: Vitest 5.0.5 + `@vitest/coverage-v8` 5.0.5, `npm run coverage` in `web/`, full web suite.
- Run: 2026-12-07T08:29:06+01:00 to 08:30:09+01:00, all tests passed.
- Reports: `web/coverage/web/coverage-final.json` (sha256 0969939a31c8...), `web/coverage/web/lcov.info` (sha256 baa438799720..., mtime 08:30:08), both rewritten by this run.
- Final run after the latest test additions and production fixes: yes.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/inbox/inbox-actions.ts` | 24/24 (100%) | 24/24 (100%) | 8/8 (100%) | 19/19 (100%) |
| `web/src/app/features/gtd/inbox/inbox-page.ts` | 212/219 (96.80%) | 129/138 (93.48%) | 46/48 (95.83%) | 176/177 (99.44%) |
| Aggregate (summed, both files) | 236/243 (97.12%) | 153/162 (94.44%) | 54/56 (96.43%) | 195/196 (99.49%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `inbox-page.ts:136` (`?? NO_PROJECT` arm while projects are pending) | CR-3: an unloaded store must not clear the project | Gives None for an item that has no project, the same as the loaded path; no test. |
| `inbox-page.ts:139` (was 137 in round 1: offer the project a failed attempt created) | AC4 retry | Unchanged from round 1; covered behaviorally through `projectFor`. |
| `inbox-page.ts:134` (no current item) | Defensive | Unchanged from round 1. |
| `inbox-page.ts:251, 287, 299, 372, 391-392, 51, 175` | Older guards not changed by this task | Line numbers shifted by 2 since round 1; outside the task's changed behavior. |

Round-2 summary: Tests and task-scoped coverage are sufficient; no production defects found.
