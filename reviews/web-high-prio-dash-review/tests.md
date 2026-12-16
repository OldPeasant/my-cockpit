# Test Report

Date: 2026-12-16

Task: web-high-prio-dash-review — Web: High prio dashboard widget and weekly review block

Scope: round 2 on the final code. Base 000018dde46cd1175efbb82dbf3d7258ef40a027; task code commits 3adcabf22 (feature), 91936baed (round-1 tests), 14dd16b84 (fix for CR-1/CR-2, see reviews/web-high-prio-dash-review/fixes.md). Measured HEAD 455657bfeb3ae1a4238fabffa23822a1210004f4, which is 14dd16b84 plus one commit touching only reviews/web-high-prio-dash-review/review.md (no code change). Ownership: base and commits supplied by the parent, cross-checked with `git log` and the task file's `touches` (web/src/app/features/dashboard, web/src/app/features/review). Uncommitted input: this round's edit of step-lists.spec.ts (sha256 9a96d8fd1a613d75...).

Requirements:
- tasks/web-high-prio-dash-review.md acceptance criteria and recorded assumptions (SPEC.md §8.6, §8.7)
- reviews/web-high-prio-dash-review/fixes.md (CR-1 sync of block and Next Actions part, CR-2 single load)
- Parent instructions for round 2 (DecisionList/StepList split, block inputs/outputs, sync, other steps unaffected)

## Test files changed

- `web/src/app/features/review/steps/step-lists.spec.ts` (this round, uncommitted)

Earlier task commits also changed `web/src/app/features/dashboard/dashboard-page.spec.ts`, `web/src/app/features/dashboard/dashboard-layout.spec.ts` and `step-lists.spec.ts` (round 1 and the fixer).

## Tests added or updated

Count: 2 added this round (step-lists.spec.ts, "High prio block (step 6)"):
- `the retry of the next actions part also loads the whole step once` — the Next Actions part's own "Try again" button was no longer clicked by any test after the fix (the shared retry test now clicks only the first button, which is the block's). It must still reload the single request and fill both parts.
- `unflagging a task of another list leaves the next actions as they are` — unflag of a high-prio task that is not a next action (WAITING list): If-Match of its own version, it leaves the block, the Next Actions part is untouched.

Review of the fixer's tests: the fix is covered by `loads the block and the next actions with one request`, `shows a load error in the block with a retry that loads the whole step once`, `shows the loading state in the block until the step is loaded`, `after unflag, the next actions act on the new version`, `after unflag, the next action keeps its stale mark`, `%s in the next actions removes the task from the block too` (Done, Someday, Delete), `keep in the next actions leaves the task in the block`, `a failed done in the next actions leaves the task in both parts`. The other steps (Waiting For, Projects, Someday/Maybe) still use `StepList` and pass their unchanged tests plus the shared loading/empty/retry tests, which exercise `StepList.load` and `DecisionList.show`.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Widget lists open high-prio tasks (title, list, age), oldest flag first, each opens the task | `High prio widget > lists open high-prio tasks with title link, list name and age badge, in server order`; `shows five tasks and how many more there are` | focused ng test (below) | Pass |
| Widget empty state "No high-prio tasks" | `High prio widget > says so when there are no high-prio tasks` | focused ng test | Pass |
| Widget failure with retry (HTTP error, part unavailable, part missing) | `High prio widget > shows a failure with a retry when %s` (3 cases) | focused ng test | Pass |
| Shown by default after Today | `has High prio right after Today by default`; `High prio widget > is shown right after Today by default` | focused ng test | Pass |
| Hidden and moved like other widgets | `High prio widget > can be hidden and is then not loaded`; `keeps High prio hidden when the stored layout hides it`; move/order tests | focused ng test | Pass |
| Stored layouts without it get it added | `adds High prio, shown, to a layout stored before it existed, keeping the stored order`; `High prio widget > adds the widget, shown, to a stored layout saved before it existed` | focused ng test | Pass |
| Step 6 starts with the High prio block, age and "Still high prio?" | `comes first in step 6 and lists each high-prio task with its age and the question` | focused ng test | Pass |
| Keep / unflag / done in the block (If-Match, failures keep the task) | `keep removes the task from the block without calling the server`; `unflag sets highPrio false with If-Match and removes it from the block only`; `keeps the task in the block when unflagging fails`; `done completes with If-Match and removes the task from the block and the next actions`; `keeps the task in both parts when completing it fails`; `unflagging a task of another list leaves the next actions as they are` (new) | focused ng test | Pass |
| Block fed by the step's single load (CR-2): loading, empty, failure, retry | `loads the block and the next actions with one request`; `shows the loading state in the block until the step is loaded`; `says so when there are no high-prio tasks`; `shows a load error in the block with a retry that loads the whole step once`; `the retry of the next actions part also loads the whole step once` (new) | focused ng test | Pass |
| Block and Next Actions stay in sync (CR-1) | `after unflag, the next actions act on the new version`; `after unflag, the next action keeps its stale mark`; `%s in the next actions removes the task from the block too` (3); `keep in the next actions leaves the task in the block`; `a failed done in the next actions leaves the task in both parts` | focused ng test | Pass |
| Existing Next Actions part unchanged; other steps unaffected by the DecisionList/StepList split | all `Next actions (step 6)`, `Waiting For (step 4)`, `Projects (step 5)`, `Someday/Maybe (step 7)` and `%s shared behavior` tests | focused ng test | Pass |
| Reuses the badge from web-high-prio | widget and block tests assert `app-high-prio-badge` text `High prio · N days` | focused ng test | Pass |
| `npm run check` and `sh scripts/check.sh` pass | not run by this helper (Gradle excluded by the parent; the parent runs .taskcheck); `npm run lint` and the whole web unit suite ran here | see below | Not run: left to the parent worker |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include='src/app/features/dashboard/**/*.spec.ts' --include='src/app/features/review/**/*.spec.ts' --include='src/locale/*.spec.ts'`

Result:

Pass — 11 files, 246 tests (244 before this round's 2 additions, also all passing).

`cd web && npm run lint` — Pass ("All files pass linting."). `npx prettier --check` on step-lists.spec.ts — Pass.

## Full test execution

Command:

`cd web && npm run coverage` (whole web Vitest suite with coverage)

Result:

Pass — 207 files, 5443 tests. Server and Android suites not run (no changes there; Gradle not run by this helper as instructed).

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`).

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured separately; every changed file has 100% lines, so all changed executable lines are covered.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-dash-review; base 000018dde46cd1175efbb82dbf3d7258ef40a027; HEAD 455657bfeb3ae1a4238fabffa23822a1210004f4; code commits 3adcabf22, 91936baed, 14dd16b84; scope from `git diff --stat` base..HEAD under web/.
- Source/test snapshot identifier (including uncommitted inputs): HEAD above plus uncommitted step-lists.spec.ts sha256 9a96d8fd1a613d757aae1af3586f732b6d0970f3e59172900d44fa2ff793771a (same hash before and after the run). The commit added to HEAD during the run (455657bfe) only changes review.md.
- Exact included files (under web/src/app/features): dashboard/dashboard-data.ts, dashboard/dashboard-layout.ts, dashboard/dashboard-page.ts, review/steps/high-prio-block.ts, review/steps/next-actions-step.ts, review/steps/step-list.ts. Excluded: dashboard-page.html (template, exercised through dashboard-page.ts component tests), dashboard-page.scss (styles), src/locale/messages*.xlf (translations). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with V8 coverage via `npm run coverage` in web/, whole web unit suite.
- Run start/completion time and exit status: started 22:42:12, finished by 22:43:08 (2026-12-16), exit 0.
- Generated report paths and report hashes/run identifier: web/coverage/web/coverage-final.json (sha256 prefix 861d04e8969f7311), web/coverage/web/coverage-summary.json.
- Evidence outputs are fresh and inputs stayed unchanged: report mtime after the run start and its hash differs from the previous run of this round (6dd29a99f3944b38); spec hash unchanged; no production file changed.
- Final run after latest test additions and production fixes: yes (after the fix commit 14dd16b84 and this round's 2 tests).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/dashboard/dashboard-data.ts` | 88/88 (100%) | 45/45 (100%) | 27/27 (100%) | 73/73 (100%) |
| `web/src/app/features/dashboard/dashboard-layout.ts` | 82/82 (100%) | 32/32 (100%) | 33/33 (100%) | 60/60 (100%) |
| `web/src/app/features/dashboard/dashboard-page.ts` | 39/39 (100%) | 16/17 (94.1%) | 17/17 (100%) | 31/31 (100%) |
| `web/src/app/features/review/steps/high-prio-block.ts` | 84/84 (100%) | 17/18 (94.4%) | 12/12 (100%) | 54/54 (100%) |
| `web/src/app/features/review/steps/next-actions-step.ts` | 99/100 (99.0%) | 21/22 (95.5%) | 22/23 (95.7%) | 64/64 (100%) |
| `web/src/app/features/review/steps/step-list.ts` | 45/46 (97.8%) | 14/17 (82.4%) | 14/14 (100%) | 33/33 (100%) |
| Aggregate (summed counters, 6 files; html/scss/xlf excluded as above) | 437/439 (99.5%) | 145/151 (96.0%) | 125/126 (99.2%) | 315/315 (100%) |

Before this round's 2 tests the same files measured 435/439 statements, 144/151 branches, 124/126 functions, 315/315 lines (report hash 6dd29a99f3944b38).

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `next-actions-step.ts:96` (Next Actions part's own "Try again" listener) | retry of the existing Next Actions part after a failed load | Test added: `the retry of the next actions part also loads the whole step once` (now covered) |
| `next-actions-step.ts:119` (`if (current)` false: unflagged task is not a next action) | unflag of a high-prio task from another list must not touch the Next Actions part | Test added: `unflagging a task of another list leaves the next actions as they are` (now covered) |
| `next-actions-step.ts:112` (`highPrio ?? []` fallback) | response without a `highPrio` field shows an empty block | Not added: defensive fallback, the API always returns the field; low risk |
| `next-actions-step.ts:108` (anonymous function of `viewChild.required`) | none: compiler-generated query function | Non-material |
| `step-list.ts:10`, `step-list.ts:73`, `high-prio-block.ts:93`, `dashboard-page.ts:62` (branches/statement at `@Directive`/`@Component` class declarations) | none: compiler-generated decorator code | Non-material, not reachable by tests |

## Unable to test

- `npm run check` / `sh scripts/check.sh` as a whole: left to the parent worker (includes Gradle, which this helper was told not to run).
- Visual layout of the widget and block (styles): no unit-testable requirement beyond the rendered content.

## Summary

Tests added and all validation passed. Two small tests close gaps left by the fix (Next Actions part's own retry, unflag of a task outside the Next Actions part); the uncommitted spec change makes the parallel code review need a quick delta look at step-lists.spec.ts only. No production defects found.
