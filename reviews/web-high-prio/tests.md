# Test Report

Date: 2026-12-16

Task: web-high-prio - Web: high prio badge, toggle, sorting and hint (integration of web-high-prio-badge, web-high-prio-sort, web-high-prio-toggle)

Scope: `git diff 1f09bfe18 HEAD -- web/src/app/features/gtd web/src/app/features/capture web/src/locale`, base 1f09bfe18a216e1845277f7977d63b228e3140ed (claim of the first subtask), implementation HEAD 75746d9b9a8cef617106e5e7422b07ee6a9f547c. During this run HEAD moved to c4e5e4c0afead311fac6787afc0ccbebe5cd8a7e, which only adds `reviews/web-high-prio/review.md` (`git diff 75746d9b9 HEAD -- web` is empty), so the tested code is unchanged. Other agents' commits in the range outside these paths are not in scope.

Requirements:
- `tasks/web-high-prio.md` acceptance criteria
- SPEC.md §4.5 (`!!`), §5.2 "High prio", §5.3 "High prio display"
- docs/ARCHITECTURE.md "Coverage"; AGENTS.md project notes

Focus of this run: gaps between the three subtasks against the parent criteria. The subtasks already brought 2000+ lines of tests; tests were added only where a parent criterion had no direct check.

## Test files changed

- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`
- `web/src/app/features/gtd/lists/tickler-page.spec.ts`
- `web/src/locale/messages-de.spec.ts`

## Tests added or updated

Count: 3 (all new, no existing test changed)

- `InboxPage > high prio first (SPEC.md §5.3) > shows the high prio badge with its age on the flagged rows only (web-high-prio)`: the Inbox list had sort tests but no badge check. Asserts "High prio · 12 days" plus the icon on the flagged row and no badge on the plain row.
- `Tickler page > shows the high prio badge with its age on a flagged row (web-high-prio)`: the Tickler had a sort test but no badge check. Asserts "High prio · 3 days" on the flagged row only.
- `German translations (messages.de.xlf) > has the high prio messages in English and German (web-high-prio, SPEC.md §5.2/§5.3)`: the badge spec checked only the three badge units. This checks the capture preview, Inbox processing and task detail labels ("High prio" / "Hohe Priorität"), the badge age texts, the hint (English wording of SPEC.md §5.2 and the count placeholder in German), the hint's OK button and the "not now" explanation.

Flag times use noon local time a fixed number of calendar days before the local today, so the age does not depend on the time zone or the time of the run.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 toggle in task edit form (create) | `task-detail-create.spec.ts` "High prio (SPEC.md §5.2)" (4 tests); `task-draft.spec.ts` "high prio in the form", `createRequest` | `npm run test:ci` (in `npm run check`) | Pass |
| AC1 toggle in task detail | `task-detail.spec.ts` "high prio checkbox" (8 tests), `high-prio-toggle-guards.spec.ts` | `npm run test:ci` | Pass |
| AC1 toggle in Inbox processing | `inbox-page.spec.ts` "high prio toggle": button with aria-pressed, P on current item, stale-version guards | `npm run test:ci` | Pass |
| AC1 `P` in list views, not in inputs | `task-row.spec.ts` "P key"; `high-prio-toggle.spec.ts` `isHighPrioKey`; per view: `list-pages.spec.ts` (Waiting For, Scheduled), `next-view.spec.ts`, `today-view.spec.ts`, `inbox-page.spec.ts` | `npm run test:ci` | Pass |
| AC1 no conflict with existing shortcuts | `inbox-page.spec.ts` "P on a focused row sets the flag and does not start processing", "P outside a row still starts processing", "P in processing toggles the current item instead of an action"; `list-pages.spec.ts` P from the checkbox does not complete; N (add) tests in `list-pages.spec.ts` still pass | `npm run test:ci` | Pass |
| AC2 badge: icon + "High prio" + age, not color only | `high-prio-badge.spec.ts`, `task-row.spec.ts` | `npm run test:ci` | Pass |
| AC2 badge in every task list | Inbox (new test), Tickler (new test), Next (`next-view.spec.ts`), Today (`today-view.spec.ts`), Waiting For and Scheduled (`list-pages.spec.ts` P tests check the badge), Logbook (`list-pages.spec.ts` "shows the high prio badge with its age on a done high prio task") | focused run + `npm run test:ci` | Pass |
| AC2 badge in project detail and task detail | `projects-pages.spec.ts` "shows the high prio badge with its age on a high prio task of the project"; `task-detail.spec.ts` "high prio badge" | `npm run test:ci` | Pass |
| AC2 German "Hohe Priorität" | `high-prio-badge.spec.ts` "in German" (rendered badge); `messages-de.spec.ts` new test | focused run + `npm run test:ci` | Pass |
| AC3 high prio first, oldest first, then New today, then the rest | `task-order.spec.ts` (10 tests); Inbox, Next, Today, Waiting For, Scheduled (per date group), Tickler view tests | `npm run test:ci` | Pass |
| AC3 filters and presets still apply | `next-view.spec.ts` context filter, client-side area filter, preset; `task-order.spec.ts` "only reorders" | `npm run test:ci` | Pass |
| AC3 project detail keeps manual order | `projects-pages.spec.ts` "keeps the manual order: high-prio and new-today tasks are not lifted" | `npm run test:ci` | Pass |
| AC4 hint above 3, non-blocking, flag set anyway | `high-prio-toggle.spec.ts` (3: none, 4: hint, real MatSnackBar), plus per entry point: lists, Next, Today, Inbox, task detail, create form | `npm run test:ci` | Pass |
| AC5 capture preview shows `!!` | `capture-dialog.spec.ts` "shows !! as a high prio token after the list, and none without the flag" | `npm run test:ci` | Pass |
| AC6 unit tests + `cd web && npm run check` | all of the above | `npm --prefix web run check` | Pass |
| AC6 `sh scripts/check.sh` | none | none | Not run: the parent asked not to run Gradle or scripts/check.sh; the parent runs it |
| AC6 frontend-design skill for the badge | none | none | Not testable (process criterion) |

## Focused test execution

Command:

`npm --prefix web run test:ci -- --include src/app/features/gtd/inbox/inbox-page.spec.ts --include src/app/features/gtd/lists/tickler-page.spec.ts --include src/locale/messages-de.spec.ts`

Result:

Pass (3 files, 159 tests)

Formatting of the changed specs: `npx --prefix web prettier --check` on the three files: all files use Prettier code style.

## Full test execution

Command:

`npm --prefix web run check` (api:check, lint with max-warnings 0, e2e typecheck, `ng test --watch=false`, `ng build`)

Result:

Pass: generated API up to date, "All files pass linting.", 207 test files / 5412 tests passed, build completed. Build warnings: initial bundle budget, `calendar-view.scss` and `inbox-page.scss` style budgets (4 kB). `inbox-page.scss` is not changed in the task diff (the task put its styles in `inbox-high-prio.scss`), so that warning is not from this task.

The coverage run (below) also ran the whole web suite: 207 files / 5412 tests passed.

## .taskcheck

Result:

Not run: the parent asked not to run `scripts/check.sh` (Gradle). The web part of it (`npm run check`) passed above.

## Bugs found

None. No test failed.

Observations for the parent (no failing test written, because no task criterion asks for them):

- Project detail renders `app-task-row` without a `togglePrio` handler, so `P` on a focused project-detail row does nothing (the row still calls `preventDefault`). SPEC.md §5.3 names the list views as Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler, so this is in line with the spec; the same holds for Someday and Logbook. Tickler rows have no handler either, but a task with a tickler date cannot be high prio (`canBeHighPrio`), so `P` there could only ever be refused.
- The German "not now" text (`taskDetail.highPrioNotNow`) says "im Tickler", while the earlier tickler tasks translate the tickler as "Wiedervorlage" everywhere (see the `web-gtd-tickler-chip` test in `messages-de.spec.ts`). Wording only, Low.

## Coverage

Status: verified (fresh run, exit status 0, all tests passed).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (the configured reporters give per-file counters; intersecting them with the diff was not done).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio; base 1f09bfe18a216e1845277f7977d63b228e3140ed; HEAD 75746d9b9a8cef617106e5e7422b07ee6a9f547c for the code (HEAD c4e5e4c0afead311fac6787afc0ccbebe5cd8a7e at the end of the run only adds the review report); file scope given by the parent as the path-limited diff above.
- Source/test snapshot identifier (including uncommitted inputs): committed code at the HEAD above plus the uncommitted test changes in the three spec files; `git diff` (working tree) SHA-256 337d9c18cabd730c46999650b03c42b2278e73135aa591292f728faf1802c26b, identical before the coverage run and after `npm run check`.
- Exact included files: `capture/capture-dialog.ts` (the task changed its template `capture-dialog.html`, which compiles into this component), `gtd/data/task-order.ts`, `gtd/inbox/inbox-page.ts`, `gtd/lists/list-page.ts`, `gtd/lists/scheduled-page.ts`, `gtd/lists/tickler-page.ts`, `gtd/lists/waiting-page.ts`, `gtd/next/next-view.ts`, `gtd/task-detail/task-detail.ts`, `gtd/task-detail/task-draft.ts`, `gtd/today/today-view.ts`, `gtd/ui/high-prio-badge.ts`, `gtd/ui/high-prio-toggle.ts`, `gtd/ui/task-row.ts` (all under `web/src/app/features/`). Excluded: `gtd/data/index.ts` and `gtd/ui/index.ts` (re-exports only, no executable statements; absent from the report); HTML templates (not instrumented separately by v8, measured through their components); `.scss` files (styles); `messages.xlf` / `messages.de.xlf` (data, checked by `messages-de.spec.ts`). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` 5.0.5; `npm --prefix web run coverage` (`ng test --watch=false --coverage` with text-summary, json-summary, json, lcov reporters); working directory `web/`; whole web suite.
- Run start/completion time and exit status: started 2026-12-16 21:59:51 local (20:59:51Z), about 54 s of tests; exit status 0; 207 files / 5412 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` SHA-256 94e30e99afc69d57b2636a002360bdf3e5237b5f6bf2ae0560f9e8123b90e34d; `web/coverage/web/coverage-summary.json` SHA-256 60339978c3bb1c6024fdaa506d189ff9e4e950a1a4335fa51f2403339cbb3240. Per-file values read with `.tmp/hp-cov.mjs` (statement, branch and function counters from `coverage-final.json`, cross-checked against `coverage-summary.json`; lines from `coverage-summary.json`).
- Evidence outputs are fresh and inputs stayed unchanged: Vitest rewrote `coverage/` in this run (timestamps of the run match); the working-tree diff hash is the same before and after; no production file changed during the run.
- Final run after latest test additions and production fixes: yes (all three new tests were in the run; no production fixes were made).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `capture/capture-dialog.ts` | 116/116 (100.00%) | 72/73 (98.63%) | 34/34 (100.00%) | 94/94 (100.00%) |
| `gtd/data/task-order.ts` | 9/9 (100.00%) | 14/14 (100.00%) | 8/8 (100.00%) | 9/9 (100.00%) |
| `gtd/inbox/inbox-page.ts` | 237/244 (97.13%) | 150/159 (94.34%) | 53/55 (96.36%) | 197/198 (99.49%) |
| `gtd/lists/list-page.ts` | 39/39 (100.00%) | 8/9 (88.89%) | 14/14 (100.00%) | 32/32 (100.00%) |
| `gtd/lists/scheduled-page.ts` | 10/10 (100.00%) | 10/11 (90.91%) | 4/4 (100.00%) | 6/6 (100.00%) |
| `gtd/lists/tickler-page.ts` | 10/10 (100.00%) | 10/11 (90.91%) | 4/4 (100.00%) | 6/6 (100.00%) |
| `gtd/lists/waiting-page.ts` | 32/32 (100.00%) | 19/21 (90.48%) | 12/12 (100.00%) | 25/25 (100.00%) |
| `gtd/next/next-view.ts` | 100/103 (97.09%) | 35/38 (92.11%) | 38/39 (97.44%) | 86/88 (97.73%) |
| `gtd/task-detail/task-detail.ts` | 408/413 (98.79%) | 254/272 (93.38%) | 78/78 (100.00%) | 338/338 (100.00%) |
| `gtd/task-detail/task-draft.ts` | 125/125 (100.00%) | 169/170 (99.41%) | 17/17 (100.00%) | 97/97 (100.00%) |
| `gtd/today/today-view.ts` | 51/54 (94.44%) | 19/21 (90.48%) | 20/21 (95.24%) | 42/44 (95.45%) |
| `gtd/ui/high-prio-badge.ts` | 26/26 (100.00%) | 19/19 (100.00%) | 4/4 (100.00%) | 20/20 (100.00%) |
| `gtd/ui/high-prio-toggle.ts` | 41/41 (100.00%) | 32/32 (100.00%) | 8/8 (100.00%) | 31/31 (100.00%) |
| `gtd/ui/task-row.ts` | 45/45 (100.00%) | 28/28 (100.00%) | 13/13 (100.00%) | 34/34 (100.00%) |
| Aggregate (14 measured files, summed counters) | 1249/1267 (98.58%) | 839/878 (95.56%) | 307/311 (98.71%) | 1022/1028 (99.42%) |

The aggregate excludes the two `index.ts` barrels (no executable code), the templates, styles and translation files listed above. No scoped file is missing instrumentation.

Uncovered locations (statement or branch start lines from `coverage-final.json`):

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `gtd/inbox/inbox-page.ts:258` (`togglePrio` returns while the item's action is running) | Defensive guard against a PATCH with a stale version; during processing the busy item is no longer current, and the moved item leaves the list optimistically | Left uncovered: no user path found that shows a busy item's row with focus; the stale-version guards that are reachable (`choose`/`run` while the flag is saved) are tested |
| `gtd/inbox/inbox-page.ts:166,168,171,207,294,336,428,448,60` (project choice without current item, calendar dialog re-entry, other branches) | Pre-existing Inbox processing code, not high prio behavior | Outside this task's behavior; no test added |
| `gtd/next/next-view.ts:247-249`, `gtd/today/today-view.ts:118-120` (reopening a done task from the row checkbox) | Pre-existing completion code in these views | Outside this task's behavior; no test added |
| `gtd/next/next-view.ts:75,212`, `gtd/lists/*-page.ts` single branches (`list-page.ts:13`, `scheduled-page.ts:14`, `tickler-page.ts:17`, `waiting-page.ts:34,65`) | Default parameter or decorator branches emitted by the compiler, and pre-existing waiting-time branches | Not material |
| `gtd/task-detail/task-detail.ts:400,455,549,564,628` and 12 other branches | Mostly pre-existing save/conflict paths; line 628 is `if (task.id !== this.shownId()) return false;` after create, which the high prio change sits next to but does not change | Not high prio behavior; no test added. The high prio lines (`hintAfterSet` after create and after save) are covered |
| `gtd/task-detail/task-draft.ts:293` (one branch) | Pre-existing `waitingSince` handling in `createRequest`; the high prio line 295 is fully covered | Not high prio behavior; not material |
| `capture/capture-dialog.ts:177` (one branch) | Pre-existing capture code | Not material |

## Unable to test

- `sh scripts/check.sh` (AC6): not run here by instruction of the parent (no Gradle). The parent must run it before `done`.
- "Use the frontend-design skill for the badge" (AC6): a process criterion, not testable by a test.
- Visual appearance of the badge (contrast, layout in a real browser): only the DOM (icon, text, age) is tested with jsdom; no browser run was requested by the criteria.

## Summary

Tests added and all validation passed. The three subtasks cover the parent criteria; the gaps found were the badge in the Inbox and Tickler lists and the German texts of the toggle labels and the hint, now tested. No production defects found; two low observations (no `P` handler in project detail, which the spec does not require; "Tickler" vs "Wiedervorlage" wording in one German text) are left to the parent.
