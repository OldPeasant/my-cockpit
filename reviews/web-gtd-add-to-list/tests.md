# Test Report

Date: 2026-11-29

Task: web-gtd-add-to-list - Web: add a task directly to Next/Waiting/Scheduled/Someday

Scope: task base 71ba0391836462da2d85b5f96c422a8dcc2bad33, task commits 2277b6f05, 444ef4df1, f260c1013
(merged into HEAD via cdefc890a), test commit 9f17f6eda and fix commit 04ae269b0962a42690c37cd71d900beca5b44297
(TW-1 and CR-1..3, see `reviews/web-gtd-add-to-list/fixes.md`). Round 2 measured at HEAD
94d0ce61ba2062b86395b426ad7b846489314bb3, whose only commit after 04ae269b0 changes
`reviews/web-gtd-add-to-list/review.md`, so the measured code equals the fix commit. Production diff:
`git diff 71ba03918 HEAD -- web/`. Uncommitted inputs during round 2: none in `web/` (git status showed only
`reviews/web-gtd-add-to-list/review.md`, written by the reviewer, and the untracked root `node_modules/`).

Requirements:
- `tasks/web-gtd-add-to-list.md` acceptance criteria and recorded assumptions (Tickler not offered in create mode;
  no Waiting For contact picker; `TaskStore.added`)
- SPEC.md §5.3 "Add directly to a list" (as referenced by the task)
- `docs/ARCHITECTURE.md` "Testing" / "Coverage"; `AGENTS.md`
- Parent instructions (test list for create mode, retry idempotency, cancel, filter notice, N hotkey, focus, name;
  round 2: rerun only, no new tests unless an expectation is wrong)

## Test files changed

- `web/src/app/features/gtd/task-detail/task-detail-create.spec.ts` (new)
- `web/src/app/features/gtd/task-detail/task-create-dialog.spec.ts` (new; extended by the fixer in 04ae269b0 for
  CR-1..3)
- `web/src/app/features/gtd/task-detail/task-draft.spec.ts` (extended)
- `web/src/app/features/gtd/lists/list-pages.spec.ts` (extended)
- `web/src/app/features/gtd/next/next-view.spec.ts` (extended)

All committed in 9f17f6eda / 04ae269b0. Round 2 changed no test file.

## Tests added or updated

Count: 99 new tests in round 1 (26 in task-detail-create.spec.ts, 30 in task-create-dialog.spec.ts, 11 in
task-draft.spec.ts, 16 in list-pages.spec.ts, 8 in next-view.spec.ts), plus the fixer's additions to
task-create-dialog.spec.ts. Round 2: 0. No existing test was changed, weakened or skipped. After the fix all 26
create-mode tests pass unchanged, so no test expectation had to be corrected.

## Requirement coverage

Command for every row below (round 2, repo root):
`npm --prefix web run test:ci -- --include src/app/features/gtd` -> 38 files, 1115 tests passed.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: "+ Next action" / "+ Waiting for" / "+ Scheduled" / "+ Someday" buttons on the four views, opening the form with the list preset | `AddTaskButton labels and accessible names` (4), `opens the task form in create mode on its list, as a labelled dialog`; list pages `has a named ... button that opens the form on WAITING/SCHEDULED/SOMEDAY`, `the Logbook has no Add button`; NextView `has a "+ Next action" button ...` | test:ci gtd | Pass |
| AC1: create mode per list (Next, Waiting For, Scheduled, Someday) shows an empty form on that list, nothing loaded | `TaskDetail in create mode > opens an empty form on the view's list > NEXT/WAITING/SCHEDULED/SOMEDAY` | test:ci gtd | Pass |
| AC1: all edit-form fields available (notes, contexts, energy, creativity, estimate, project incl. "New project…", due date/time, repeat) | `offers every field of the edit form`, `"New project…" creates the project and assigns it; the task is created by Add task` | test:ci gtd | Pass |
| AC1: title required | `required fields > needs a title: empty or blank cannot be added`; `blankTask > an untouched blank form has no changes and needs a title` | test:ci gtd | Pass |
| AC1: Scheduled needs a scheduled date | `Scheduled needs a scheduled date`, `switching to Scheduled in the form asks for the date`; `blankTask > a blank Scheduled task needs a scheduled date`; `createRequest > Scheduled sends the scheduled date` | test:ci gtd | Pass |
| AC1: Waiting For with waitingSince = today and waiting-for text | `Waiting For waits since today and sends what it waits for`; `blankTask > a Waiting For task waits since today`; `createRequest > Waiting For sends the trimmed waiting-for text and waiting since today` | test:ci gtd | Pass |
| AC1: list can be changed in the form (Tickler not offered, per assumption) | `offers every list but Tickler, and the list can be changed`; `createRequest > list-bound fields of another list are not sent after the list was changed` | test:ci gtd | Pass |
| AC2: exactly one POST /api/v1/tasks with a client UUIDv7 id | `Add task creates exactly one task with a client UUIDv7 id, silently`, `Ctrl+Enter adds the task too`, `a second Add while the first is on its way sends nothing more`; `createRequest > sends the client id ...`, `sends every field of the form that is set` | test:ci gtd | Pass |
| AC2: retry after a network error keeps the id (no duplicate) | `a retry after a network error sends the same id, so it cannot duplicate the task`, `an edit between the failed try and the retry keeps the id`; also `shows field errors of a 400 ...`, `a 412 on create is not treated as an edit conflict` | test:ci gtd | Pass |
| AC2: created task appears without a reload | list pages `shows the created task without a reload` (3 pages); NextView `shows the new task without a reload` | test:ci gtd | Pass |
| AC2: "Added, hidden by the filter" notice when the active filter hides the task | `says "Added, hidden by the filter." when the view's filter hides the new task`, `asks the filter only after the view got the task`; NextView `a new task the context filter hides ...`, `a new task the area filter hides ...`, `a new task that matches the active filter shows, without a notice`, `a new task saved to another list does not show on Next`; list pages `a task saved to another list in the form is not shown here, and says so` | test:ci gtd | Pass |
| AC2: Cancel / Escape creates nothing | `TaskCreateDialog closes with nothing when the form is closed`, `AddTaskButton cancelling creates nothing and shows no notice`, page `cancelling the form changes nothing`; form `Cancel closes an untouched form without asking`, `Escape closes an untouched form`, `the close button closes it too`, `typed input is confirmed first; keeping it keeps the form open`, `Escape in the "New project…" title only cancels that field` | test:ci gtd | Pass |
| AC2: checklist, reminders, links, delete, convert, complete hidden in create mode | `hides what needs a saved task: checklist, reminders, links and the header actions` | test:ci gtd | Pass |
| AC3: N opens the same form on the four views | `the N hotkey > opens the same form`, `works with focus on the button itself`, `opens one form however often it is pressed`, `stops working when the view is left`; list pages `N opens the form on the list` (3); NextView `N opens the form on Next` | test:ci gtd | Pass |
| AC3: N ignored in input/textarea/contenteditable, with modifiers, with a dialog open | `isAddHotkey` (6 tests); `AddTaskButton the N hotkey > is ignored in an input, a textarea and a contenteditable`, `is ignored with Ctrl, Cmd, Alt or Shift`, `is ignored while a dialog is open` | test:ci gtd | Pass |
| AC3: N listed in the hotkey overview, no clash | `lists N in the keyboard shortcut overview while the view is shown`. Clash check by inspection: other `n` key only in the Inbox processing actions (`inbox-actions.ts`), not on these four views; shell uses Q, Ctrl+K, ? | test:ci gtd | Pass |
| AC4: focus moves to the title on open | `moves focus to the title when it opens` | test:ci gtd | Pass |
| AC4: focus back to the button on close | `focus goes back to the button when the form closes, added or cancelled` | test:ci gtd | Pass |
| AC4: button accessible name; dialog labelled | `labels and accessible names` (aria-label per list, `aria-keyshortcuts="N"`); `opens the task form ... as a labelled dialog`; `the dialog heading names the form for screen readers` | test:ci gtd | Pass |
| AC4: new strings in messages.xlf and messages.de.xlf | Not a unit test. Round-1 inspection: 14 new unit ids (`gtd.add.*`, `taskDetail.newTask`, `taskDetail.cancelCreate`, `taskDetail.add`) present in both files | grep of both xlf files (round 1) | Not testable as unit test (inspected) |
| AC5: `cd web && npm run check` passes | Not run by the test-writer (parent runs the full check and `.taskcheck`) | none | Not run: parent runs the check |

## Focused test execution

Command:

`npm --prefix web run test:ci -- --include src/app/features/gtd` (repo root, 2026-11-29T08:29:31Z to 08:29:43Z)

Result:

Pass: 38 test files, 1115 tests passed, 0 failed (includes all 26 create-mode tests of
`task-detail-create.spec.ts`).

## Full test execution

Command:

`npm --prefix web run coverage -- --include src/app/features/gtd` (all GTD specs, 38 files, with coverage)

Result:

Pass: 38 files, 1115 tests passed. The whole web suite (`npm run check`) was not run by the test-writer; the parent
runs it with `.taskcheck`.

## .taskcheck

Result:

Not run (parent's instruction; the parent runs it as part of the quality gate).

## Bugs found

### Create mode never starts: the form opens as "The task could not be loaded."

Finding ID:

`TW-1`

Status in round 2: fixed in 04ae269b0 (`startCreate` is now called when `createIn` is set, and the `shownId`
effect no longer loads the not yet existing task in create mode). All 26 tests of `TaskDetail in create mode`
pass unchanged.

Test:

All 26 tests of `TaskDetail in create mode` in `web/src/app/features/gtd/task-detail/task-detail-create.spec.ts`.

Production source:

`web/src/app/features/gtd/task-detail/task-detail.ts` (`startCreate` and the `shownId` effect)

Requirement:

AC1, AC2, AC4 (create mode with list preset; one POST with client UUIDv7 id; focus on the title).

Expected behavior:

With `createIn` set, the form shows at once: empty title with focus, the list preset, "New task" heading, Add task /
Cancel, no GET of the task; Add task sends one `POST /api/v1/tasks` with the client UUIDv7 id.

Actual behavior:

Round 1: the component sent `GET /api/v1/tasks/` with an empty id and showed the failed/404 state. Round 2: the
expected behavior is observed; the tests pass.

Severity:

High (resolved)

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.` Done in 04ae269b0; no further fix required.

No new defects were found in round 2.

## Observations (not defects)

- On the list pages a task that the user moved to another list in the form (e.g. created from Someday but saved on
  Inbox) shows "Added, hidden by the filter.". The text says "filter" although the reason is the list. The criterion
  only names filters, so this is not listed as a bug. Tests `a task saved to another list ...` document the current
  behavior.
- In create mode, switching the list in the form to Waiting For (from another list) shows no "Since" field and
  sends no `waitingSince`, because the field only shows when the blank task started on WAITING
  (`task-detail.html`). The server presumably defaults it. AC1 only requires `waitingSince` = today for the
  Waiting For view, which `Waiting For waits since today ...` covers.

## Coverage

Status: verified (round 2, fresh run on the fixed code, all GTD specs including `task-detail-create.spec.ts`,
exit 0).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-gtd-add-to-list; base
  71ba0391836462da2d85b5f96c422a8dcc2bad33; HEAD 94d0ce61ba2062b86395b426ad7b846489314bb3 (code identical to fix
  commit 04ae269b0962a42690c37cd71d900beca5b44297); task commits 2277b6f05, 444ef4df1, f260c1013, 9f17f6eda,
  04ae269b0 supplied by the parent and git log; file list from `git diff --name-only 71ba03918 HEAD -- web/src`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD above, no uncommitted changes under `web/`.
  sha256 task-detail-create.spec.ts af1a73a4b02af70520a6d7a769b8962de0220d5066623b81293f672bf3421f03 (unchanged
  since round 1), task-create-dialog.spec.ts 6005b98a79f0402adc79c0c38c2f6974af204b8f17c40aa9151179c80f2ef64e
  (as committed in 04ae269b0).
- Exact included files (under `web/src/app/features/gtd/`): `data/task-store.ts`, `lists/list-page.ts`,
  `lists/scheduled-page.ts`, `lists/someday-page.ts`, `lists/waiting-page.ts`, `next/next-view.ts`,
  `task-detail/task-create-dialog.ts`, `task-detail/task-detail.service.ts`, `task-detail/task-detail.ts`,
  `task-detail/task-draft.ts`. Excluded: the `.html` templates (compiled into the components, v8 has no separate
  counters), `messages.xlf` / `messages.de.xlf` (translations, no executable code), spec files. No renamed or
  deleted files. All 10 included files are present in the report; none missing.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` via
  `ng test` (`npm run coverage`); `npm --prefix web run coverage -- --include src/app/features/gtd` from the repo
  root; all 38 GTD spec files.
- Run start/completion time and exit status: started 2026-11-29T08:29:48Z (bundle built 08:29:51Z), duration
  12.47 s, exit 0, 38 files / 1115 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256
  35b37d21fab9dad5a1220efdf0c5f514971d6f19cfe7278fee917123bfabad87), `web/coverage/web/coverage-summary.json`
  (sha256 1dba267cddc09b1fc0bf5bb73b1e0042babf6568b75f07e1b40f84bd23edec8d). Both differ from the round-1 hashes,
  so they were rewritten by this run. Per-file counters read with `.tmp/cov_r2.py`.
- Evidence outputs are fresh and inputs stayed unchanged: yes; no file under `web/` changed between the test run,
  the coverage run and the hash check (git status).
- Final run after latest test additions and production fixes: yes (after 04ae269b0; round 2 added no tests).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/data/task-store.ts` | 86/86 (100%) | 99/102 (97.05%) | 29/29 (100%) | 69/69 (100%) |
| `web/src/app/features/gtd/lists/list-page.ts` | 35/35 (100%) | 8/9 (88.88%) | 11/11 (100%) | 29/29 (100%) |
| `web/src/app/features/gtd/lists/scheduled-page.ts` | 9/9 (100%) | 10/11 (90.9%) | 3/3 (100%) | 5/5 (100%) |
| `web/src/app/features/gtd/lists/someday-page.ts` | 9/9 (100%) | 10/11 (90.9%) | 5/5 (100%) | 5/5 (100%) |
| `web/src/app/features/gtd/lists/waiting-page.ts` | 32/32 (100%) | 19/21 (90.47%) | 12/12 (100%) | 24/24 (100%) |
| `web/src/app/features/gtd/next/next-view.ts` | 104/107 (97.19%) | 40/43 (93.02%) | 40/41 (97.56%) | 88/90 (97.77%) |
| `web/src/app/features/gtd/task-detail/task-create-dialog.ts` | 73/76 (96.05%) | 46/46 (100%) | 14/17 (82.35%) | 51/51 (100%) |
| `web/src/app/features/gtd/task-detail/task-detail.service.ts` | 21/21 (100%) | 8/8 (100%) | 17/17 (100%) | 19/19 (100%) |
| `web/src/app/features/gtd/task-detail/task-detail.ts` | 401/406 (98.76%) | 248/266 (93.23%) | 77/77 (100%) | 333/333 (100%) |
| `web/src/app/features/gtd/task-detail/task-draft.ts` | 117/117 (100%) | 154/156 (98.71%) | 16/16 (100%) | 92/92 (100%) |
| Aggregate (summed counters, 10 files; templates and xlf excluded as above, no file missing) | 887/898 (98.78%) | 642/673 (95.39%) | 224/228 (98.25%) | 715/717 (99.72%) |

Compared with the round-1 diagnostic run (which left out the create-mode spec): `task-detail.ts` rose from
363/398 statements and 299/325 lines to 401/406 and 333/333; `task-detail.service.ts` (`create`) is now fully
covered.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `task-detail.ts:389, 444, 538, 553` (early `return` when no draft/task or busy) | Defensive guards in handlers that the template only offers with a loaded task | Not material: unreachable through the UI; no test added |
| `task-detail.ts:616[0], 620[1]` (create: response for a task that is no longer shown) | Stale create response after the form switched to another task | Low risk: create mode is a dialog that cannot switch tasks while open; no test added |
| `task-detail.ts` remaining branch arms `104[0], 201[1], 216[1], 248[1], 259[1], 291[1], 330[1], 368[1], 393[1], 518[1], 558[1]` | Mostly optional-chaining / fallback arms of edit-mode code that existed before this task | Whole-file metric; outside the task's changes or defensive; no test added |
| `task-create-dialog.ts:43, 172` (`viewChild.required` lambdas), `176` (default `shown = () => true`) | Default filter predicate when a view passes none | Not material: every view passes `[shown]`; v8 counts the uncalled arrow functions |
| `task-draft.ts:273[1], 274[1]` (Waiting For without waiting-for text / without `waitingSince`) | createRequest skips empty waiting fields | The no-`waitingSince` arm is reachable only when the list is switched to Waiting For in the form (see Observations). Low risk, no test added |
| `next-view.ts:253-255` (`toggleDone` reopen branch), `218[1]`, `82[0]`; `task-store.ts:62[1], 101[1], 119[1]`; `list-page.ts:13[1]`; `scheduled-page.ts:14[0]`; `someday-page.ts:13[0]`; `waiting-page.ts:34[0], 62[1]` | Code that existed before this task (whole-file metric) | Outside the task's changes; no test added |

## Unable to test

- AC5 `cd web && npm run check` and `.taskcheck`: not run by the test-writer, as the parent asked; the parent runs
  them.
- German translations: not unit-testable; the 14 new ids were checked in both xlf files in round 1. `npm run
  build:de` was not run.
- Screen reader behavior beyond the DOM (real announcements of the `role=status` notice, dialog labelling in a real
  browser): needs a browser/AT check; the unit tests only cover the attributes and focus moves.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. TW-1 from round 1 is fixed in
04ae269b0, all 1115 GTD tests (including the 26 create-mode tests) pass, and the task-scoped coverage run on the
fixed code is fresh and verified.
