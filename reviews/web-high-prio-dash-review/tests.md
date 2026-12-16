# Test Report

Date: 2026-12-16

Task: web-high-prio-dash-review — Web: High prio dashboard widget and weekly review block

Scope: base 000018dde46cd1175efbb82dbf3d7258ef40a027; implementation commit 29b682c1b as given by the parent, present at measurement time as 3adcabf22 (same 10 files and line counts, rebased onto task metadata commits); measured HEAD da8f90195531ab25470d6ecf80df9cce180c0ad7 (only adds reviews/.../review.md on top). Ownership: parent-supplied base and commit, cross-checked against the task file's `touches` (web/src/app/features/dashboard, web/src/app/features/review).

Requirements:
- tasks/web-high-prio-dash-review.md acceptance criteria (SPEC.md §8.6, §8.7 as referenced there)
- Parent instructions (spec updates and test list)

## Test files changed

- `web/src/app/features/dashboard/dashboard-page.spec.ts`
- `web/src/app/features/dashboard/dashboard-layout.spec.ts`
- `web/src/app/features/review/steps/step-lists.spec.ts`

## Tests added or updated

Count: 21 added (dashboard page 9 incl. 3 parameterized failure cases, layout 3, review block 8, plus the shared retry test reworked) and 11 existing tests updated to the new behaviour.

Updates to existing tests (expected behaviour changes, not weakened):
- dashboard-page.spec: default widget list now 9 with `highPrio` after `today`; summary request asserted (`sections=highPrio`, `limit=50`); default answer for `/api/v1/dashboard/summary`; stored layout length 9; "move today down" now swaps with `highPrio`; all-hidden layout includes `highPrio:hidden`; settings-failure default has 9 widgets.
- dashboard-layout.spec: move/order expectations follow the new default order (`today, highPrio, inbox, ...`); the "new order" test moves `highPrio` instead of `inbox` (same intent).
- step-lists.spec: `status()` reads the last `[role=status]` (the step's own list; step 6 also has the block's status); mock returns `highPrio` from getReviewNextActions and handles `updateTask`; the shared load-error test clicks every "Try again" (block and list) and expects twice the initial loads.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Widget lists open high-prio tasks (title, list, age), server order (oldest flag first), each opens the task | `High prio widget > lists open high-prio tasks with title link, list name and age badge, in server order`; `shows five tasks and how many more there are` | focused ng test (below) | Pass |
| Widget empty state "No high-prio tasks" | `High prio widget > says so when there are no high-prio tasks` | focused ng test | Pass |
| Widget failure (HTTP error, part `available:false`, part missing) with retry | `High prio widget > shows a failure with a retry when %s` (3 cases) | focused ng test | Pass |
| Shown by default after Today | `has High prio right after Today by default` (layout); `High prio widget > is shown right after Today by default`; `shows every widget by default...` | focused ng test | Pass |
| Can be hidden and moved like other widgets | `High prio widget > can be hidden and is then not loaded`; `keeps High prio hidden when the stored layout hides it`; updated move tests (`moves a widget down...`, `saves a new order...`) | focused ng test | Pass |
| Stored layouts without it get it added (shown) | `adds High prio, shown, to a layout stored before it existed, keeping the stored order` (layout); `High prio widget > adds the widget, shown, to a stored layout saved before it existed` (page) | focused ng test | Pass |
| Review step 6 starts with High prio block: each task with age, "Still high prio?" | `High prio block (step 6) > comes first in step 6 and lists each high-prio task with its age and the question` | focused ng test | Pass |
| Keep | `keep removes the task from the block without calling the server` | focused ng test | Pass |
| Unflag with If-Match and `{highPrio:false}` (and failure keeps it) | `unflag sets highPrio false with If-Match and removes it from the block only`; `keeps the task in the block when unflagging fails` | focused ng test | Pass |
| Done with If-Match removes from block and Next Actions part (failure keeps both) | `done completes with If-Match and removes the task from the block and the next actions`; `keeps the task in both parts when completing it fails` | focused ng test | Pass |
| Block empty state / load failure with retry | `says so when there are no high-prio tasks`; `shows a load error in the block with a retry that loads its tasks` | focused ng test | Pass |
| Existing Next Actions part unchanged | all existing `Next actions (step 6)` and shared-behaviour tests (status scoped to the list) | focused ng test | Pass |
| Reuses the badge from web-high-prio | widget and block tests assert `app-high-prio-badge` text `High prio · N days` | focused ng test | Pass |
| `npm run check` and `sh scripts/check.sh` pass | not run here (parent runs .taskcheck); `npm run lint` and full web unit suite (via coverage) ran | see below | Not run: left to the parent worker |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include='src/app/features/dashboard/**/*.spec.ts' --include='src/app/features/review/**/*.spec.ts' --include='src/locale/*.spec.ts'`

Result:

Pass — 11 files, 235 tests passed (review subset rerun after the lint fix: 7 files, 122 passed).

`cd web && npm run lint` — Pass ("All files pass linting.").

## Full test execution

Command:

`cd web && npm run coverage` (the whole web Vitest suite with coverage)

Result:

Pass — 207 test files, 5432 tests passed (started 22:32:15). Server and Android suites not run (no changes there; Gradle not to be run by this helper).

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`).

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (every changed file has 100% statements and lines, so all changed executable lines are covered).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-dash-review; base 000018dde46cd1175efbb82dbf3d7258ef40a027; HEAD da8f90195531ab25470d6ecf80df9cce180c0ad7; task commit 3adcabf22 (parent-supplied as 29b682c1b, same diff); scope from `git diff --stat` of the task commit.
- Source/test snapshot identifier (including uncommitted inputs): HEAD above plus uncommitted spec files, sha256 dashboard-page.spec.ts d3bc047ef25a4b65..., dashboard-layout.spec.ts 68931bc2b1f4b9f3..., step-lists.spec.ts a6154ef0fe094a10...
- Exact included files: dashboard-data.ts, dashboard-layout.ts, dashboard-page.ts, review/steps/high-prio-block.ts, review/steps/next-actions-step.ts, review/steps/step-list.ts (all under web/src/app/features). Excluded: dashboard-page.html (template, measured through dashboard-page.ts component tests, not instrumented separately), dashboard-page.scss (styles), src/locale/messages*.xlf (translations, no executable code). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: Vitest + @vitest/coverage-v8 via `npm run coverage` in web/, whole web unit suite.
- Run start/completion time and exit status: start 22:32:15, report written 22:33:10 (2026-12-16), exit 0.
- Generated report paths and report hashes/run identifier: web/coverage/web/coverage-final.json (sha256 prefix 14c6729044f7aa2f), web/coverage/web/coverage-summary.json.
- Evidence outputs are fresh and inputs stayed unchanged: report mtime is after the run start; no spec or source file changed after the run.
- Final run after latest test additions and production fixes: yes (no production fixes made).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/dashboard/dashboard-data.ts` | 88/88 (100%) | 45/45 (100%) | 27/27 (100%) | 73/73 (100%) |
| `web/src/app/features/dashboard/dashboard-layout.ts` | 82/82 (100%) | 32/32 (100%) | 33/33 (100%) | 60/60 (100%) |
| `web/src/app/features/dashboard/dashboard-page.ts` | 39/39 (100%) | 16/17 (94.1%) | 17/17 (100%) | 31/31 (100%) |
| `web/src/app/features/review/steps/high-prio-block.ts` | 75/75 (100%) | 15/17 (88.2%) | 11/11 (100%) | 47/47 (100%) |
| `web/src/app/features/review/steps/next-actions-step.ts` | 82/82 (100%) | 14/15 (93.3%) | 16/16 (100%) | 51/51 (100%) |
| `web/src/app/features/review/steps/step-list.ts` | 41/41 (100%) | 11/12 (91.7%) | 13/13 (100%) | 30/30 (100%) |
| Aggregate (summed counters, 6 files; html/scss/xlf excluded as above) | 407/407 (100%) | 133/138 (96.4%) | 117/117 (100%) | 292/292 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `high-prio-block.ts:103` (`highPrio ?? []` fallback) | response without a `highPrio` field shows an empty block | Not added: low risk defensive fallback; the API always returns the field. Small gap. |
| `high-prio-block.ts:97`, `dashboard-page.ts:62`, `next-actions-step.ts:99`, `step-list.ts:10` (branch index 0 at class declaration lines) | none: compiler-generated branches at the class/decorator declaration | Non-material, not reachable by tests. |

## Unable to test

- `npm run check` / `sh scripts/check.sh` as a whole: left to the parent worker (runs it as .taskcheck).
- Visual layout of the widget and block (styles): not covered by unit tests; no requirement beyond the rendered content.

## Summary

Tests added and all validation passed.
