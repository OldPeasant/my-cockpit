# Test Report

Date: 2026-12-16

Task: web-high-prio-toggle (Web high prio toggle, P key and hint)

Scope: base `d832c1044f1ccf9aae4be33a6d1dfffa24fa93d8` (given by the parent worker) to HEAD
`4d076fc55bab59686ab10f81bef422e93134317c`, web part only (`git diff d832c1044 HEAD -- web`).
The parent's original range ended at `4b1c2a983`. During this run the branch was rebased to
`6a8bc5f69`, and the fixer commit `4d076fc55` was added ("guard concurrent high prio toggles, one
rule for done tasks"). The final measurement covers HEAD `4d076fc55` plus the uncommitted test
files listed below.

Requirements:
- `tasks/web-high-prio-toggle.md` acceptance criteria 1-3
- SPEC.md §5.2 "High prio" (any open task, not on Someday/tickler, hint over 3, flag set anyway)
- SPEC.md §5.3 "High prio display" (toggle in the edit form, task detail and Inbox processing;
  web `P` key on a focused/selected task, not in an input)
- docs/ARCHITECTURE.md "Coverage"; existing spec conventions in `web/src/app/features/gtd`

## Test files changed

- `web/src/app/features/gtd/ui/high-prio-toggle.spec.ts` (new)
- `web/src/app/features/gtd/ui/task-row.spec.ts`
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`
- `web/src/app/features/gtd/lists/list-pages.spec.ts` (the shared fake server now also answers
  `updateTask` and `getDashboardSummary`; before, these calls threw "unexpected call")
- `web/src/app/features/gtd/next/next-view.spec.ts`
- `web/src/app/features/gtd/today/today-view.spec.ts`
- `web/src/app/features/gtd/task-detail/task-draft.spec.ts`
- `web/src/app/features/gtd/task-detail/task-detail.spec.ts`
- `web/src/app/features/gtd/task-detail/task-detail-create.spec.ts`

The fixer added `web/src/app/features/gtd/ui/high-prio-toggle-guards.spec.ts` (committed in
`4d076fc55`). I did not change it. It runs as part of the suites below.

## Tests added or updated

Count: 75 new test cases. No existing test was changed, weakened or skipped.

- high-prio-toggle.spec.ts: 23 (highPrioHint, canBeHighPrio, isHighPrioKey, HighPrioToggle.toggle
  and hintAfterSet with a fake snack bar, one test with the real MatSnackBar)
- task-row.spec.ts: 4 (P key)
- inbox-page.spec.ts: 11
- list-pages.spec.ts: 9 (Waiting For and Scheduled)
- next-view.spec.ts: 4
- today-view.spec.ts: 3
- task-draft.spec.ts: 9
- task-detail.spec.ts: 8 (edit form checkbox)
- task-detail-create.spec.ts: 4 (create form checkbox)

## Requirement coverage

All commands ran from `web/`. For the focused runs, "Command" names the spec passed to
`npx ng test --watch=false --include`. All of these specs also ran in `npm run coverage` and in
`npm run check`.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Toggle sends PATCH `highPrio` (set `true`, clear `false`), resolves to the saved task | HighPrioToggle "sets the flag with PATCH {highPrio: true}...", "clears the flag with PATCH {highPrio: false}...", "still clears a leftover flag on a done task" | `--include src/app/features/gtd/ui/high-prio-toggle.spec.ts` | Pass |
| Not settable on Someday, tickler or done tasks (SPEC §5.2) | "leaves %s alone: no PATCH, no hint" (3 cases), canBeHighPrio tests, task-draft "never sets the flag on a task going to Someday or into a tickler", "does not newly flag a done task", task-detail "is disabled with an explanation for a Someday task and after choosing Someday", "does not offer to newly flag a done task", create "cannot be set for a new Someday task" | high-prio-toggle, task-draft, task-detail, task-detail-create specs | Pass |
| Toggle in the task edit form (task detail) | task-detail "high prio checkbox" block (8 tests: shows the flag, check+save PATCH, uncheck PATCH false, flagged task saved without recount, refused PATCH) | `--include src/app/features/gtd/task-detail/task-detail.spec.ts` | Pass |
| Toggle in the task form in create mode | task-detail-create "High prio" block (4 tests: createTask body `highPrio: true`, absent when unchecked or on Someday) | `--include src/app/features/gtd/task-detail/task-detail-create.spec.ts` | Pass |
| Draft and patch logic of the form | task-draft "high prio in the form" block (9 tests) | `--include src/app/features/gtd/task-detail/task-draft.spec.ts` | Pass |
| Toggle in Inbox processing (button with aria-pressed, P key on the current item) | inbox "processing offers a High prio button (aria-pressed)...", "P in processing toggles the current item instead of an action" | `--include src/app/features/gtd/inbox/inbox-page.spec.ts` | Pass |
| `P` on a focused row in list views toggles the flag (Inbox list, Waiting For, Scheduled, Next, Today) | task-row "emits togglePrio with the task on P from the focused title or checkbox...", inbox "P on a focused row sets the flag and does not start processing", "P on a focused flagged row clears the flag", list-pages "Waiting For/Scheduled: P sets the flag..." and "...clears it", next-view "sets the flag with PATCH...", "clears the flag...", today-view "sets the flag of the task in its section..." | task-row, inbox-page, list-pages, next-view, today-view specs | Pass |
| `P` ignored in inputs/textareas (and with modifiers, repeats, other keys) | isHighPrioKey "ignores P typed into inputs, textareas, selects and editable content", "ignores modifiers, repeats, composition...", task-row "ignores P typed into an input or a textarea inside the row", "ignores P with a modifier, a repeat, and other keys", inbox "P in processing is ignored in a text field and while a prompt is open", list-pages "P from the row checkbox works too; with a modifier or in an input it does nothing", next-view "ignores P with a modifier and P typed in the preset name field", today-view "clears a flag and ignores P with a modifier" | same specs | Pass |
| No conflict with existing shortcuts (Inbox `P` = process, action letters) | task-row checks that `defaultPrevented` is set, inbox "P on a focused row ... does not start processing", "P outside a row still starts processing", plus the existing Inbox keyboard tests (all pass) | `--include src/app/features/gtd/inbox/inbox-page.spec.ts` | Pass |
| Hint when the flag makes more than 3 open high-prio tasks: 3 means no hint, 4 means hint, flag set anyway | HighPrioToggle "shows no hint with 3 open high-prio tasks; the flag is set", "shows the non-blocking hint with 4 open high-prio tasks; the flag is set anyway", "counts only after the update answered", real MatSnackBar test; the 3-vs-4 check repeated in inbox, list-pages, next-view, today-view, task-detail and task-detail-create | all specs above | Pass |
| Hint does not block, and a failed count or failed PATCH shows nothing | "shows nothing when the count fails", "shows nothing when the summary has no high prio section", "the flag stays set when the count fails after setting it", "resolves undefined without a hint when the update fails", inbox/list-pages/task-detail "refused PATCH" tests | same specs | Pass |
| Overlapping writes: an action or a second P while the flag is being saved (fixer change CR-2) | inbox "an action while the flag is being saved does not write a stale version", "a prompt confirmed while the flag is being saved does not write a stale version", list-pages "sends one PATCH when P is pressed again while the first is running" (also the fixer's high-prio-toggle-guards.spec.ts) | inbox-page, list-pages specs | Pass |
| `cd web && npm run check` passes | whole web check (api:check, lint, e2e typecheck, unit tests, build) | `npm run check` | Pass (exit 0, 207 files / 5409 tests) |
| `sh scripts/check.sh` passes | none | not run | Not run: it runs Gradle (server, android); the parent said not to run Gradle here. The parent must run it. |

## Focused test execution

Command (once per spec, from `web/`):

`npx ng test --watch=false --include src/app/features/gtd/ui/high-prio-toggle.spec.ts` (23 passed),
`... ui/task-row.spec.ts` (15 passed), `... inbox/inbox-page.spec.ts` (121 passed),
`... lists/list-pages.spec.ts` (76 passed), `... next/next-view.spec.ts` (67 passed),
`... today/today-view.spec.ts` (30 passed), `... task-detail/task-draft.spec.ts` (53 passed),
`... task-detail/task-detail.spec.ts` (182 passed), `... task-detail/task-detail-create.spec.ts` (30 passed)

Result:

Pass

Lint: `npx eslint --max-warnings=0` and `npx prettier --check` on all changed spec files pass.

## Full test execution

Command:

`cd web && npm run check` (2026-12-16T21:48:53+01:00 to 21:49:57, exit 0) and
`cd web && npm run coverage` (final run 21:50:02 to 21:51:09, exit 0)

Result:

Pass. 207 test files, 5409 tests passed, lint clean, build OK.

## .taskcheck

Result:

Not run. `scripts/check.sh` also runs Gradle for server and android, and the parent said not to
run Gradle. The web part of it (`npm run check`) passed, see above.

## Bugs found

None open. Two defects in the reviewed revision were fixed by `4d076fc55`, and tests now cover
them:
- Overlapping writes. Before the fix, an Inbox action, or a second `P` while the flag PATCH was
  still pending, could send a stale `If-Match`. Covered by the inbox tests "an action while the
  flag is being saved..." and "a prompt confirmed while the flag is being saved...", and by the
  list-pages test "sends one PATCH...". I did not run these tests on the pre-fix revision.
- A done task could be newly flagged from the edit form. Before the fix, `highPrioAllowed`
  ignored `completedAt`. Covered by task-draft "does not newly flag a done task" and task-detail
  "does not offer to newly flag a done task". Both fail if the done-task rule is removed: the
  first passed only once the fixer's working-tree change was in place.

Observation (not a failing test, not required by the criteria, Low): in
`web/src/app/features/gtd/task-detail/task-detail.html:202-205`, the `aria-describedby` and the
hint paragraph still call `highPrioAllowed(d)` without the task. For a done, unflagged task the
checkbox is disabled, but no text says why. The hint text names only Someday and tickler. The
parent can decide whether this needs a change.

## Coverage

Status: verified (fresh run, exit 0, stable snapshot)

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 62/62 changed executable lines (100%). Method: lcov `DA` records
(source-mapped executable lines) intersected with the added and modified lines of
`git diff -U0 d832c1044 HEAD` for the files below. Removed and non-executable lines are not
counted. Changed-branch coverage is not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-toggle;
  base `d832c1044f1ccf9aae4be33a6d1dfffa24fa93d8` from the parent; HEAD
  `4d076fc55bab59686ab10f81bef422e93134317c`; task commits `e76f09474`, `bde56b56c`, `935ad66ca`,
  `b0d84047a`, `6a8bc5f69`, `4d076fc55` (after the rebase, `git log d832c1044..HEAD`; the other
  commits in that range only touch `tasks/`). Production file scope:
  `git diff --name-only d832c1044 HEAD -- web/src`, excluding specs, `.html`, `.scss` and `.xlf`.
- Source/test snapshot identifier (including uncommitted inputs): production is clean at HEAD
  `4d076fc55`. Uncommitted test files, sha256: inbox-page.spec.ts `876dd2ae...a8ea2f`,
  list-pages.spec.ts `fd15789e...078f5f`, next-view.spec.ts `ba9068d2...a8e7`,
  task-detail-create.spec.ts `4978edc3...58971`, task-detail.spec.ts `0baf1a5d...bb331`,
  task-draft.spec.ts `d8a30141...3f2009`, today-view.spec.ts `144a3413...ef2f`,
  task-row.spec.ts `7c6fef50...0c86`, high-prio-toggle.spec.ts (new) `8c797192...d850d81`.
  The hashes were identical before and after the final run.
- Exact included files; renamed/deleted/excluded files and reasons: included (`web/` prefix)
  `src/app/features/gtd/ui/high-prio-toggle.ts`, `ui/task-row.ts`, `inbox/inbox-page.ts`,
  `lists/list-page.ts`, `next/next-view.ts`, `today/today-view.ts`, `task-detail/task-detail.ts`,
  `task-detail/task-draft.ts`. Excluded: `ui/index.ts` (re-exports only, so v8 reports no
  executable code and the file is absent from the report). Also excluded: the `.html` templates
  (compiled into the component, with no separate counters), `.scss` and the locale `.xlf` files
  (no executable code). No files were renamed or deleted.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with
  `@vitest/coverage-v8` via `npm run coverage` (`ng test --watch=false --coverage ...`), working
  directory `web/`, full web suite (207 files).
- Run start/completion time and exit status: 2026-12-16T21:50:02+01:00 to 21:51:09+01:00, exit 0
  (5409 tests passed).
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json`
  sha256 `0c44aea6d1e5584c5eab12249a5960f21517b42ee6d6604c328be901ee1dd0d2`,
  `web/coverage/web/coverage-summary.json` sha256
  `686fc384843ea01907e73150d46909eb630a018afad53cd42e654ea46c632430`, `web/coverage/web/lcov.info`
  sha256 `c6432c9aade9cf1bf818e1f44a9599fbccf6d4a5d70fcb14eedffee8d68c622a`. All three are
  timestamped 21:51:09, the end of this run.
- Evidence outputs are fresh and inputs stayed unchanged: yes. Vitest rewrote `coverage/` during
  this run. HEAD and the test hashes were identical before and after.
- Final run after latest test additions and production fixes: yes. It includes the fixer commit
  `4d076fc55` and all tests added here. An earlier run at 21:47 used the same production files but
  one test fewer and is superseded.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/ui/high-prio-toggle.ts` | 41/41 (100%) | 32/32 (100%) | 8/8 (100%) | 31/31 (100%) |
| `web/src/app/features/gtd/ui/task-row.ts` | 45/45 (100%) | 28/28 (100%) | 13/13 (100%) | 34/34 (100%) |
| `web/src/app/features/gtd/inbox/inbox-page.ts` | 237/244 (97.13%) | 150/159 (94.33%) | 53/55 (96.36%) | 197/198 (99.49%) |
| `web/src/app/features/gtd/lists/list-page.ts` | 39/39 (100%) | 8/9 (88.88%) | 14/14 (100%) | 32/32 (100%) |
| `web/src/app/features/gtd/next/next-view.ts` | 100/103 (97.08%) | 35/38 (92.1%) | 38/39 (97.43%) | 86/88 (97.72%) |
| `web/src/app/features/gtd/today/today-view.ts` | 51/54 (94.44%) | 19/21 (90.47%) | 20/21 (95.23%) | 42/44 (95.45%) |
| `web/src/app/features/gtd/task-detail/task-detail.ts` | 408/413 (98.78%) | 254/272 (93.38%) | 78/78 (100%) | 338/338 (100%) |
| `web/src/app/features/gtd/task-detail/task-draft.ts` | 125/125 (100%) | 169/170 (99.41%) | 17/17 (100%) | 97/97 (100%) |
| Aggregate (summed counters, 8 files) | 1046/1064 (98.31%) | 695/729 (95.34%) | 241/245 (98.37%) | 857/862 (99.42%) |

The aggregate excludes `ui/index.ts` (no executable code, absent from the report) and the
templates, styles and locale files named above. No scoped file is missing instrumentation.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `web/src/app/features/gtd/inbox/inbox-page.ts:258` (`togglePrio` returns when the item is `busy`) | Ignores a toggle on an item whose Inbox action is still running | Left uncovered as defensive code. A busy item leaves the list and the processing queue at once, so neither the row nor the High prio button can reach it. The overlapping case that can happen (an action while the flag saves) is covered by the two new stale-version tests. |
| `inbox-page.ts:166, 171, 207, 294, 448`; branches at 60, 168, 447 | Pre-existing Inbox logic (projects, calendar, switch default) | Outside this task's changed lines; no test added. |
| `next/next-view.ts:247-249`, branches 75, 212 | Pre-existing undo/filter code | Outside this task; no test added. |
| `today/today-view.ts:118-120`, branch 43 | Pre-existing undo code | Outside this task; no test added. |
| `task-detail/task-detail.ts:400, 455, 549, 564, 628` and 17 branches | Pre-existing save, move and editor-switch paths (628 is the "editor switched during create" guard next to the new line 627) | Outside the changed lines. The new lines 627 and 675-676 (hint after create or save) are covered. |
| `lists/list-page.ts` branch at 13; `task-draft.ts` one `if` else-branch without a source location | Pre-existing / provider reports no location | No meaningful task behavior left; no test added. |

## Unable to test

- `sh scripts/check.sh` (`.taskcheck`) was not run because it invokes Gradle, which the parent
  excluded. The parent worker must run it before `done`.
- jsdom does not compute `isContentEditable`, so the `contenteditable` branch of the "ignores P in
  editable content" test only asserts where the property is supported. Inputs, textareas and
  selects are asserted unconditionally.
- Real browser focus and keyboard behavior (Playwright) was not run. The criteria ask only for
  unit tests, and the unit tests dispatch keydown events on the focused elements.

## Summary

Tests added and all validation passed: 75 new cases, all focused specs, the full web suite with
coverage and `npm run check` pass. No production defects are open. `.taskcheck` (Gradle) was not
run by this helper, so the parent must run it.
