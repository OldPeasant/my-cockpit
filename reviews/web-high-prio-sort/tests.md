# Test Report

Date: 2026-12-16

Task: web-high-prio-sort - Web high prio list sorting

Scope: task commits 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285..cf12f847e2c296c6b2e7646b6938c858e20bf182 on branch main (`git diff 223469566..cf12f847e -- web`). Task-owned code commits: 6c9696d4d (implementation), 71432ce24 (first test-writer round), cf12f847e (fixer: CR-1 Inbox pin of the item being processed, CR-3 comment, CR-4 re-export removal); the other commits in the range only touch `tasks/` or `reviews/`. This is the second round, on the final revision cf12f847e, measured with the uncommitted test change listed below.

Requirements:
- tasks/web-high-prio-sort.md (acceptance criteria 1 and 2, assumptions on Scheduled/Today grouping and Inbox processing order)
- SPEC.md §5.3 "High prio display" (as summarised in the task and by the parent)
- reviews/web-high-prio-sort/review.md (CR-1) and fixes.md (the pin behavior of the fix)
- docs/ARCHITECTURE.md "Coverage"; parent instructions (edit test files only, no Gradle)

## Test files changed

This round:
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts` (uncommitted)

Earlier in this task (committed in 71432ce24 and cf12f847e, unchanged this round apart from the Inbox spec): `lists/list-pages.spec.ts`, `lists/tickler-page.spec.ts`, `today/today-view.spec.ts`, `inbox/inbox-page.spec.ts`, `next/next-view.spec.ts`, `projects/projects-pages.spec.ts`; the helper unit tests `data/task-order.spec.ts` came with the implementation.

## Tests added or updated

Count: 3 this round (all new, in the Inbox "high prio first (SPEC.md §5.3)" block; no existing test changed)

- `goes on with the first high-prio item when the item being processed leaves elsewhere`: the pinned item is completed by another client while a high-prio item arrives; processing continues with the high-prio item, the inline change of the item that left is not carried over and nothing is PATCHed.
- `keeps a high-prio item being processed when its flag is cleared elsewhere`: the current item loses its flag on refetch (new version); it stays current and is moved with the refetched version (If-Match "2"); then the next high-prio item follows.
- `brings a failed item back before a high-prio item that arrived meanwhile`: while an action on an item is pending, a high-prio item arrives; the item on screen stays; when the pending action fails, the failed item comes back as current (re-pin) ahead of the high-prio item, which comes next.

Already covered and not duplicated: high-prio item arriving mid-processing, another item flagged mid-processing, stop then start (fixer tests); failed move/conversion after the next item came up (existing tests).

Earlier rounds: 13 tests by the first test-writer round and 3 by the fixer (listed in fixes.md).

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: Inbox lists open high-prio first (oldest `highPrioSince` first), then Inbox order; processing follows it (assumption) | Inbox "high prio first" block: 2 ordering tests, 3 fixer tests, 3 new tests | `cd web && npm run coverage` (full suite) | Pass |
| CR-1 fix: the item being processed stays while high-prio items arrive, leaves, or lose their flag; a failed action brings it back; restart begins with the first high-prio item | the 3 fixer tests and the 3 new tests | same | Pass |
| AC1: Next Actions: high prio, then "New today", then the rest | Next: "lists open high-prio tasks first ...", existing "new today" tests | same | Pass |
| AC1: Next filters and presets still apply (context = server filter, area = client filter, preset) | Next: context filter, area filter, preset tests | same | Pass |
| AC1: Today, high prio first within each section, sections intact | Today: both high-prio tests | same | Pass |
| AC1: Waiting For high prio first, then longest waiting | Waiting For test | same | Pass |
| AC1: Scheduled high prio first within each date group | Scheduled test | same | Pass |
| AC1: Tickler high prio first, then soonest back | Tickler test | same | Pass |
| AC1: done high-prio tasks are not lifted | Next "does not lift a done high-prio task"; `task-order.spec.ts` | same | Pass |
| AC1: Project detail keeps its manual order | Project detail "keeps the manual order ..." | same | Pass |
| AC2: one shared pure helper with unit tests | `task-order.spec.ts` (10 tests) | same | Pass |
| AC2: `cd web && npm run check` passes | whole web check | `cd web && npm run check` | Pass |
| AC2: `sh scripts/check.sh` passes | .taskcheck | not run | Not run: it runs Gradle (server, android); the parent asked not to run Gradle |

## Focused test execution

Command:

`cd web && npx ng test --include src/app/features/gtd/inbox/inbox-page.spec.ts --watch=false`

Result:

Pass: 1 file, 110 tests (including the 3 new ones). `npx prettier --write` on the spec afterwards (formatting only).

## Full test execution

Command:

`cd web && npm run check` (api:check, lint, e2e:typecheck, test:ci, ng build, chained with `&&`), then `cd web && npm run coverage`

Result:

Pass. `npm run check` reached and completed `ng build` (so api:check, lint, e2e typecheck and the unit suite passed before it); the build printed only the existing budget warnings (initial bundle; `inbox-page.scss` over by 88 bytes, a file this task does not change; `calendar-view.scss`). The output was piped to `tail`, so the exit code was not captured separately. `npm run coverage`: 205 test files, 5329 tests passed.

## .taskcheck

Result:

Not run. `sh scripts/check.sh` runs Gradle (server and android), which the parent asked this helper not to run. The parent runs it.

## Bugs found

None. The three new tests pass on cf12f847e; the pin behaves as fixes.md describes.

## Coverage

Status: verified (whole-file, fresh run on the snapshot below).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured as counts. Method used instead: the provider's uncovered statement, branch and function locations in the scoped files were compared with the added/modified lines of the task diff; none is on an added or modified line. The fixer's new code in `inbox-page.ts` (the `currentId` linkedSignal and its computation, `current`, the explicit set in `startProcessing`, the `failed` flag and the re-pin after a failed action) has no uncovered statement or branch. `task-order.ts` is new and fully covered.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-sort; base 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285 and final revision cf12f847e2c296c6b2e7646b6938c858e20bf182 given by the parent; HEAD = cf12f847e2c296c6b2e7646b6938c858e20bf182; file scope from `git diff --stat 223469566..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD cf12f847e plus the uncommitted `web/src/app/features/gtd/inbox/inbox-page.spec.ts` (git blob 505e5958cf6207e1c07ccd9167ad96fdfc47ec9d, unchanged between the coverage run and this report). The working tree also shows `reviews/web-high-prio-sort/review.md` modified, not by this helper and not a coverage input. No production file is modified in the working tree.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/gtd/data/task-order.ts`, `inbox/inbox-page.ts`, `lists/scheduled-page.ts`, `lists/tickler-page.ts`, `lists/waiting-page.ts`, `next/next-view.ts`, `today/today-view.ts`. Unmeasured: `data/index.ts` (re-export barrel, v8 emits no entry; not counted as 100%). Excluded: `inbox-page.html`, `tickler-page.html` (templates, not instrumented by v8; exercised by the Inbox and Tickler tests), spec files, `tasks/` and `reviews/` files. No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with @vitest/coverage-v8; `npm run coverage` in `web/`; full suite (205 files).
- Run start/completion time and exit status: 2026-12-16T21:19:08+01:00 to 21:20:15+01:00; 205 files / 5329 tests passed (output piped to `tail`, so the exit code was not captured separately; all tests passed and the reports were written).
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256 11d4f49f4f9a342a1c0c97e64f78807dc05fecb298e70f00cc816652a233271d; `web/coverage/web/coverage-summary.json` sha256 e82400f3adf926842932e49001cfd640cccc4408c8e81615ed412db0b43cd92d. Per-file counters were read with a scratch script (`.tmp/hps-cov.mjs`, Git-ignored).
- Evidence outputs are fresh and inputs stayed unchanged: yes; the reports differ from the first round's (hashes above vs 26f73e8a... / db7c7d34...), and HEAD and the spec blob were unchanged afterwards.
- Final run after latest test additions and production fixes: yes (after the fixer commit cf12f847e and the 3 tests of this round).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/data/task-order.ts` | 9/9 (100%) | 14/14 (100%) | 8/8 (100%) | 9/9 (100%) |
| `web/src/app/features/gtd/inbox/inbox-page.ts` | 227/234 (97.0%) | 140/149 (94.0%) | 51/53 (96.2%) | 189/190 (99.5%) |
| `web/src/app/features/gtd/lists/scheduled-page.ts` | 10/10 (100%) | 10/11 (90.9%) | 4/4 (100%) | 6/6 (100%) |
| `web/src/app/features/gtd/lists/tickler-page.ts` | 10/10 (100%) | 10/11 (90.9%) | 4/4 (100%) | 6/6 (100%) |
| `web/src/app/features/gtd/lists/waiting-page.ts` | 32/32 (100%) | 19/21 (90.5%) | 12/12 (100%) | 25/25 (100%) |
| `web/src/app/features/gtd/next/next-view.ts` | 97/100 (97.0%) | 35/38 (92.1%) | 36/37 (97.3%) | 84/86 (97.7%) |
| `web/src/app/features/gtd/today/today-view.ts` | 48/51 (94.1%) | 19/21 (90.5%) | 18/19 (94.7%) | 40/42 (95.2%) |
| Aggregate (summed counters, 7 measured files; `data/index.ts` unmeasured, templates excluded) | 433/446 (97.1%) | 247/265 (93.2%) | 133/137 (97.1%) | 359/364 (98.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `inbox-page.ts`: statements 156, 161, 197, 275, 323, 422; branches 51, 156, 158, 161, 275, 323, 421 (plus one branch without a source location) | Pre-existing edge paths: project choice while projects are not loaded or with a created project, `viewChild` arrow, calendar dialog already open, `run` without a current item, default case of `apply` | Not changed by this task; left as is |
| `next-view.ts`: 246-247 (reopen a done task from Next), branches 74, 210, 245 | Pre-existing toggle-done path | Not changed by this task; left as is |
| `today-view.ts`: 118-119 (reopen a done task), branches 43, 117 | Pre-existing toggle-done path | Not changed by this task; left as is |
| `scheduled-page.ts` branch 14, `tickler-page.ts` branch 17, `waiting-page.ts` branch 34 | Branches v8 reports on the component decorator / class field initialisation | Non-material, not task behavior |
| `waiting-page.ts` branch 65 | Pre-existing draft-email path | Not changed by this task |

## Unable to test

- `sh scripts/check.sh` (.taskcheck): not run here (Gradle not allowed for this helper); the parent must run it for AC2.
- Next with a context filter: the context filter is applied by the server; the test uses a fake server that filters by context like the real one. The real server's filtering is outside this web task.
- No browser (Playwright) run: the criteria do not name e2e tests.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found. `.taskcheck` remains for the parent to run.
