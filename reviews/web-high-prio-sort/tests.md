# Test Report

Date: 2026-12-16

Task: web-high-prio-sort - Web high prio list sorting

Scope: task commits 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285..6c9696d4d6cb7659c0380e1d8c920387bc84c727 on branch main (`git diff 223469566..HEAD -- web`; the implementation commit is 6c9696d4d "feat(web): list open high-prio tasks first in GTD list views", the parent named it 03c3e73b3 before a rebase; the other two commits in the range only touch `tasks/`). Measured with the uncommitted test changes listed below.

Requirements:
- tasks/web-high-prio-sort.md (acceptance criteria 1 and 2, assumptions on Scheduled/Today grouping and Inbox processing order)
- SPEC.md §5.3 "High prio display" (as summarised in the task and by the parent)
- docs/ARCHITECTURE.md "Coverage"; parent instructions (component-level tests, no Gradle)

## Test files changed

- `web/src/app/features/gtd/lists/list-pages.spec.ts`
- `web/src/app/features/gtd/lists/tickler-page.spec.ts`
- `web/src/app/features/gtd/today/today-view.spec.ts`
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`
- `web/src/app/features/gtd/next/next-view.spec.ts`
- `web/src/app/features/gtd/projects/projects-pages.spec.ts`

The existing unit tests of the helper (`web/src/app/features/gtd/data/task-order.spec.ts`, from the implementation commit) were reviewed and kept unchanged.

## Tests added or updated

Count: 13 (all new, no existing test changed)

- Waiting For: `lists open high-prio tasks first, oldest flag first, then longest waiting first`
- Scheduled: `lists open high-prio tasks first within their date group, keeping the dates`
- Tickler: `lists open high-prio tasks first, oldest flag first, then soonest back first`
- Today: `lists open high-prio tasks first within each section, then the ones new today`; `does not lift a high-prio task out of the first section it is in`
- Inbox: `lists open high-prio items first, oldest flag first, then in Inbox order`; `processes the high-prio items first, in the order the list shows`
- Next: `lists open high-prio tasks first (oldest flag first), then New today, then the rest`; `keeps the order with a context filter and shows no task the server filtered out`; `drops a high-prio task outside the chosen area (client-side filter)`; `keeps high prio first after applying a preset`; `does not lift a done high-prio task still in the answer`
- Project detail: `keeps the manual order: high-prio and new-today tasks are not lifted (SPEC.md §5.3)`

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: Inbox lists open high-prio first (oldest `highPrioSince` first), then Inbox order; processing follows it (assumption) | Inbox: both "high prio first" tests | `cd web && npm run coverage` (full suite) | Pass |
| AC1: Next Actions: high prio, then "New today" (badge kept), then the rest | Next: "lists open high-prio tasks first ...", existing "new today" tests | same | Pass |
| AC1: Next filters and presets still apply (context = server filter, area = client filter, preset) | Next: context filter, area filter, preset tests | same | Pass |
| AC1: Today, high prio first within each section, sections intact, de-duplication kept | Today: both new tests | same | Pass |
| AC1: Waiting For high prio first, then longest waiting | Waiting For test | same | Pass |
| AC1: Scheduled high prio first within each date group, dates kept | Scheduled test | same | Pass |
| AC1: Tickler high prio first, then soonest back | Tickler test | same | Pass |
| AC1: done high-prio tasks are not lifted | Next "does not lift a done high-prio task"; `task-order.spec.ts` | same | Pass |
| AC1: Project detail keeps its manual order | Project detail "keeps the manual order ..." | same | Pass |
| AC2: one shared pure helper with unit tests | `task-order.spec.ts` (10 tests, existing) | same | Pass |
| AC2: `cd web && npm run check` passes | whole web check | `cd web && npm run check` | Pass (exit 0) |
| AC2: `sh scripts/check.sh` passes | .taskcheck | not run | Not run: it runs Gradle for server and android; the parent asked not to run Gradle |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include src/app/features/gtd/lists/list-pages.spec.ts --include src/app/features/gtd/lists/tickler-page.spec.ts --include src/app/features/gtd/today/today-view.spec.ts --include src/app/features/gtd/inbox/inbox-page.spec.ts --include src/app/features/gtd/next/next-view.spec.ts --include src/app/features/gtd/projects/projects-pages.spec.ts --include src/app/features/gtd/data/task-order.spec.ts`

Result:

Pass after fixing one wrong expectation in a new Today test (it counted 3 rows where the fixture renders 4; a test mistake, not a production defect). First run: 1 failed / 317 passed; the fixed test passes in the full runs below.

## Full test execution

Command:

`cd web && npm run coverage` and `cd web && npm run check` (api:check, lint with `--max-warnings=0`, e2e typecheck, test:ci, ng build)

Result:

Pass. Both runs: 205 test files, 5323 tests passed. `npm run check` exit 0, "All files pass linting." The build prints pre-existing budget warnings (initial bundle, calendar-view.scss, inbox-page.scss); none comes from files this task changed (`inbox-page.scss` is not in the task diff). Prettier and ESLint on the six changed spec files: clean.

## .taskcheck

Result:

Not run. `sh scripts/check.sh` runs Gradle (server and android), which the parent asked this helper not to run. The parent runs it.

## Bugs found

None. No production defect was found.

## Coverage

Status: verified (whole-file, fresh run on the snapshot below).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured as counts. Method used instead: the provider's uncovered statement and branch locations in the scoped files were compared with the added lines of the task diff; none of the uncovered locations is on an added or modified line (all are pre-existing code, listed below). `task-order.ts` is new and fully covered.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-sort; base 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285 (given by the parent); HEAD 6c9696d4d6cb7659c0380e1d8c920387bc84c727; ownership from the parent's task commit and `git log 223469566..HEAD` (6c9696d4d plus two `tasks/` assume commits).
- Source/test snapshot identifier (including uncommitted inputs): HEAD 6c9696d4d plus modified spec files with git blob hashes inbox-page.spec.ts c0128a66, list-pages.spec.ts 9b4a12d1, tickler-page.spec.ts 8dc02dcb, next-view.spec.ts 2454fc3e, projects-pages.spec.ts 66bbc00f, today-view.spec.ts e1119668 (identical before and after the coverage and check runs). No production file is modified in the working tree.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/gtd/data/task-order.ts`, `inbox/inbox-page.ts`, `lists/scheduled-page.ts`, `lists/tickler-page.ts`, `lists/waiting-page.ts`, `next/next-view.ts`, `today/today-view.ts`. Not in the report: `data/index.ts` (a re-export barrel with no executable statements; v8 emits no entry for it, so it is unmeasured, not 100%). Excluded: `inbox-page.html`, `tickler-page.html` (templates, not instrumented by v8; their binding change is exercised by the Inbox and Tickler tests), `task-order.spec.ts`, `next-view.spec.ts` (tests), `tasks/web-high-prio-sort.md` (task file). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with @vitest/coverage-v8; `npm run coverage` in `web/`; full suite (205 files).
- Run start/completion time and exit status: 2026-12-16T21:10:09+01:00 to 21:11:10+01:00; all 205 files / 5323 tests passed (exit status was not captured separately for this run because its output was piped to `tail`; the identical suite in `npm run check` right after exited 0).
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256 26f73e8a38da7739e0d81231811c05b3eba6b87b702ebee3a2fb498dfd9d5364 (mtime 2026-12-16T20:11:10Z); `web/coverage/web/coverage-summary.json` sha256 db7c7d34b12541f24bcc4405a391727aea1eadbe375f05c429e029ac6a6b2ece.
- Evidence outputs are fresh and inputs stayed unchanged: yes, reports written at the end of this run; spec hashes and HEAD unchanged afterwards.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/data/task-order.ts` | 9/9 (100%) | 14/14 (100%) | 8/8 (100%) | 9/9 (100%) |
| `web/src/app/features/gtd/inbox/inbox-page.ts` | 214/221 (96.8%) | 129/138 (93.5%) | 47/49 (95.9%) | 177/178 (99.4%) |
| `web/src/app/features/gtd/lists/scheduled-page.ts` | 10/10 (100%) | 10/11 (90.9%) | 4/4 (100%) | 6/6 (100%) |
| `web/src/app/features/gtd/lists/tickler-page.ts` | 10/10 (100%) | 10/11 (90.9%) | 4/4 (100%) | 6/6 (100%) |
| `web/src/app/features/gtd/lists/waiting-page.ts` | 32/32 (100%) | 19/21 (90.5%) | 12/12 (100%) | 25/25 (100%) |
| `web/src/app/features/gtd/next/next-view.ts` | 97/100 (97.0%) | 35/38 (92.1%) | 36/37 (97.3%) | 84/86 (97.7%) |
| `web/src/app/features/gtd/today/today-view.ts` | 48/51 (94.1%) | 19/21 (90.5%) | 18/19 (94.7%) | 40/42 (95.2%) |
| Aggregate (summed counters, 7 measured files; `data/index.ts` unmeasured, templates excluded) | 420/433 (97.0%) | 236/254 (92.9%) | 129/133 (97.0%) | 347/352 (98.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `inbox-page.ts`: statements 136, 141, 177, 253, 301, 394; branches 51, 136, 138, 141, 253, 289, 301, 374 | Pre-existing processing/project-choice edge paths (no current item, projects not loaded, created-project retry) | Not changed by this task; left as is |
| `next-view.ts`: 249-250 (reopen a done task from Next), branches 76, 213, 248 | Pre-existing toggle-done path | Not changed by this task; left as is |
| `today-view.ts`: 118-119 (reopen a done task), branches 43, 117 | Pre-existing toggle-done path | Not changed by this task; left as is |
| `scheduled-page.ts` branch 14, `tickler-page.ts` branch 17, `waiting-page.ts` branch 34 | Branches v8 reports on the component decorator / class field initialisation | Non-material, not task behavior |
| `waiting-page.ts` branch 65 | Pre-existing draft-email path | Not changed by this task |

## Unable to test

- `sh scripts/check.sh` (.taskcheck): not run here (Gradle not allowed for this helper); the parent must run it for AC2.
- Next with a context filter: the context filter is applied by the server; the test uses a fake server that filters by context like the real one. The real server's filtering is not exercised here (out of this web task's scope).
- No browser (Playwright) run: the criteria do not name e2e tests.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found. `.taskcheck` remains for the parent to run.
