# Test Report

Date: 2026-11-29

Task: web-gtd-add-to-list - Web: add a task directly to Next/Waiting/Scheduled/Someday

Scope: task base 71ba0391836462da2d85b5f96c422a8dcc2bad33, task commits 2277b6f05, 444ef4df1, f260c1013
(merged into HEAD via cdefc890a; measured at HEAD e0c21822f54b989b8b3f4e335adb652bc8511f95, whose only newer
commit adds `reviews/web-gtd-add-to-list/review.md`). Production diff: `git diff 71ba03918 HEAD -- web/`.
Uncommitted inputs: only the five test files listed below (no production changes).

Requirements:
- `tasks/web-gtd-add-to-list.md` acceptance criteria and recorded assumptions (Tickler not offered in create mode;
  no Waiting For contact picker; `TaskStore.added`)
- SPEC.md §5.3 "Add directly to a list" (as referenced by the task)
- `docs/ARCHITECTURE.md` "Testing" / "Coverage"; `AGENTS.md`
- Parent instructions (test list for create mode, retry idempotency, cancel, filter notice, N hotkey, focus, name)

## Test files changed

- `web/src/app/features/gtd/task-detail/task-detail-create.spec.ts` (new)
- `web/src/app/features/gtd/task-detail/task-create-dialog.spec.ts` (new)
- `web/src/app/features/gtd/task-detail/task-draft.spec.ts` (extended)
- `web/src/app/features/gtd/lists/list-pages.spec.ts` (extended)
- `web/src/app/features/gtd/next/next-view.spec.ts` (extended)

## Tests added or updated

Count: 99 new tests (26 in task-detail-create.spec.ts, 30 in task-create-dialog.spec.ts, 11 in task-draft.spec.ts,
16 in list-pages.spec.ts, 8 in next-view.spec.ts). No existing test was changed, weakened or skipped.

## Requirement coverage

Commands (run from the repo root):
- A: `npm --prefix web run test:ci -- --include=src/app/features/gtd/task-detail/task-detail-create.spec.ts`
- B: `npm --prefix web run test:ci -- --include=src/app/features/gtd/task-detail/task-create-dialog.spec.ts`
- C: `npm --prefix web run test:ci -- --include=src/app/features/gtd/task-detail/task-draft.spec.ts`
- D: `npm --prefix web run test:ci -- --include=src/app/features/gtd/lists/list-pages.spec.ts`
- E: `npm --prefix web run test:ci -- --include=src/app/features/gtd/next/next-view.spec.ts`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: "+ Next action" / "+ Waiting for" / "+ Scheduled" / "+ Someday" buttons on the four views, opening the form with the list preset | `AddTaskButton labels and accessible names` (4), `opens the task form in create mode on its list, as a labelled dialog`; list pages `has a named ... button that opens the form on WAITING/SCHEDULED/SOMEDAY`, `the Logbook has no Add button`; NextView `has a "+ Next action" button ...` | B, D, E | Pass |
| AC1: create mode per list (Next, Waiting For, Scheduled, Someday) shows an empty form on that list, nothing loaded | `TaskDetail in create mode > opens an empty form on the view's list > NEXT/WAITING/SCHEDULED/SOMEDAY` | A | Fail (TW-1) |
| AC1: all edit-form fields available (notes, contexts, energy, creativity, estimate, project incl. "New project…", due date/time, repeat) | `offers every field of the edit form`, `"New project…" creates the project and assigns it; the task is created by Add task` | A | Fail (TW-1) |
| AC1: title required | `required fields > needs a title: empty or blank cannot be added`; `blankTask > an untouched blank form has no changes and needs a title` | A, C | A: Fail (TW-1); C: Pass |
| AC1: Scheduled needs a scheduled date | `Scheduled needs a scheduled date`, `switching to Scheduled in the form asks for the date`; `blankTask > a blank Scheduled task needs a scheduled date`; `createRequest > Scheduled sends the scheduled date` | A, C | A: Fail (TW-1); C: Pass |
| AC1: Waiting For with waitingSince = today and waiting-for text | `Waiting For waits since today and sends what it waits for`; `blankTask > a Waiting For task waits since today`; `createRequest > Waiting For sends the trimmed waiting-for text and waiting since today` | A, C | A: Fail (TW-1); C: Pass |
| AC1: list can be changed in the form (Tickler not offered, per assumption) | `offers every list but Tickler, and the list can be changed`; `createRequest > list-bound fields of another list are not sent after the list was changed` | A, C | A: Fail (TW-1); C: Pass |
| AC2: exactly one POST /api/v1/tasks with a client UUIDv7 id | `Add task creates exactly one task with a client UUIDv7 id, silently`, `Ctrl+Enter adds the task too`, `a second Add while the first is on its way sends nothing more`; `createRequest > sends the client id ...`, `sends every field of the form that is set` | A, C | A: Fail (TW-1); C: Pass |
| AC2: retry after a network error keeps the id (no duplicate) | `a retry after a network error sends the same id, so it cannot duplicate the task`, `an edit between the failed try and the retry keeps the id`; also `shows field errors of a 400 ...`, `a 412 on create is not treated as an edit conflict` | A | Fail (TW-1) |
| AC2: created task appears without a reload | list pages `shows the created task without a reload` (3 pages); NextView `shows the new task without a reload` | D, E | Pass |
| AC2: "Added, hidden by the filter" notice when the active filter hides the task | `says "Added, hidden by the filter." when the view's filter hides the new task`, `asks the filter only after the view got the task`; NextView `a new task the context filter hides ...`, `a new task the area filter hides ...`, `a new task that matches the active filter shows, without a notice`, `a new task saved to another list does not show on Next`; list pages `a task saved to another list in the form is not shown here, and says so` | B, D, E | Pass |
| AC2: Cancel / Escape creates nothing | Dialog wiring: `TaskCreateDialog closes with nothing when the form is closed`, `AddTaskButton cancelling creates nothing and shows no notice`, page `cancelling the form changes nothing`. Form: `Cancel closes an untouched form without asking`, `Escape closes an untouched form`, `the close button closes it too`, `typed input is confirmed first; keeping it keeps the form open`, `Escape in the "New project…" title only cancels that field` | A, B, D, E | B/D/E: Pass; A: Fail (TW-1) |
| AC2: checklist, reminders, links, delete, convert, complete hidden in create mode | `hides what needs a saved task: checklist, reminders, links and the header actions` | A | Fail (TW-1) |
| AC3: N opens the same form on the four views | `the N hotkey > opens the same form`, `works with focus on the button itself`, `opens one form however often it is pressed`, `stops working when the view is left`; list pages `N opens the form on the list` (3); NextView `N opens the form on Next` | B, D, E | Pass |
| AC3: N ignored in input/textarea/contenteditable, with modifiers, with a dialog open | `isAddHotkey` (6 tests: typing targets incl. select and contenteditable, Ctrl/Meta/Alt/Shift, dialog open, repeat/composing/handled, other keys); `AddTaskButton the N hotkey > is ignored in an input, a textarea and a contenteditable`, `is ignored with Ctrl, Cmd, Alt or Shift`, `is ignored while a dialog is open` | B | Pass |
| AC3: N listed in the hotkey overview, no clash | `lists N in the keyboard shortcut overview while the view is shown` (registers and unregisters with PageShortcuts). Clash check by inspection: other `n` key only in the Inbox processing actions (`inbox-actions.ts`), not on these four views; shell uses Q, Ctrl+K, ? | B | Pass |
| AC4: focus moves to the title on open | `moves focus to the title when it opens` | A | Fail (TW-1) |
| AC4: focus back to the button on close | `focus goes back to the button when the form closes, added or cancelled` | B | Pass |
| AC4: button accessible name; dialog labelled | `labels and accessible names` (aria-label per list, `aria-keyshortcuts="N"`); `opens the task form ... as a labelled dialog` (ariaLabelledBy `td-new-heading`); `the dialog heading names the form for screen readers` | A, B | B: Pass; A: Fail (TW-1) |
| AC4: new strings in messages.xlf and messages.de.xlf | Not a unit test. Inspection: 14 new unit ids (`gtd.add.*`, `taskDetail.newTask`, `taskDetail.cancelCreate`, `taskDetail.add`) present in both files | grep of both xlf files | Not testable as unit test (inspected) |
| AC5: `cd web && npm run check` passes | Not run on parent's request (a check was running in parallel). With TW-1 open, `test:ci` would fail on task-detail-create.spec.ts | none | Not run: parent runs the check |

## Focused test execution

Command:

Commands A to E above, one per spec file, plus `npm --prefix web exec -- eslint --max-warnings=0` and
`npm --prefix web exec -- prettier --check` on the five spec files (absolute paths), and
`npm --prefix web exec -- tsc -p web/tsconfig.spec.json --noEmit`.

Result:

Fail. B 30/30, C 44/44, D 64/64, E 58/58 pass; A 0/26 pass (all 26 fail because of TW-1). eslint, prettier and
tsc on the spec files: clean.

## Full test execution

Command:

`npm --prefix web run coverage -- --include=src/app/features/gtd/**/*.spec.ts` (all GTD specs, 38 files)

Result:

Fail: 1087 passed, 26 failed (exactly the 26 create-mode tests of TW-1; every other GTD test passes). The whole web
suite and `npm run check` were not run, on the parent's instruction.

## .taskcheck

Result:

Not run (parent's instruction; a check was running in parallel). Expected to fail in the web unit tests until TW-1
is fixed.

## Bugs found

### Create mode never starts: the form opens as "The task could not be loaded."

Finding ID:

`TW-1`

Test:

All 26 tests of `TaskDetail in create mode` in `web/src/app/features/gtd/task-detail/task-detail-create.spec.ts`,
e.g. `opens an empty form on the view's list > NEXT: list preset, no title, nothing loaded or saved`.

Production source:

`web/src/app/features/gtd/task-detail/task-detail.ts:576` (`private startCreate(list)` is defined but never
called anywhere), and `web/src/app/features/gtd/task-detail/task-detail.ts:241-249` (the `shownId` effect always
calls `load(id, 'initial')`, also in create mode).

Requirement:

AC1 (opens the task form in create mode with the list preset), AC2 (Save creates exactly one task via POST with a
client UUIDv7 id; Cancel/Escape; existing-task parts hidden), AC4 (focus moves to the title on open).

Expected behavior:

With `createIn` set (as `TaskCreateDialog` does), the form shows at once: empty title with focus, the list preset
(Waiting For with `waitingSince` today), "New task" heading, Add task / Cancel, no GET of the task; Add task sends
one `POST /api/v1/tasks` with the client UUIDv7 id.

Actual behavior:

`newId` stays `''`, so `shownId()` is `''`; the effect runs `load('', 'initial')`, i.e. `GET /api/v1/tasks/{id}`
with an empty id. The form never renders: the component shows "Loading…" and then the 404/failed state ("This task
does not exist or is in the Trash." / "The task could not be loaded."). No task can be added from any of the four
views. Fixing it needs both parts: start create mode when `createIn` is set (call `startCreate`), and keep the
`shownId` effect from loading the not yet existing task in create mode. Otherwise the effect replaces the blank form
with a 404 as soon as `newId` changes.

Severity:

High

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Observations (not defects)

- On the list pages a task that the user moved to another list in the form (e.g. created from Someday but saved on
  Inbox) shows "Added, hidden by the filter.". The text says "filter" although the reason is the list. The criterion
  only names filters, so this is not listed as a bug. Tests `a task saved to another list ...` document the current
  behavior.
- In create mode, switching the list in the form to Waiting For (from another list) shows no "Since" field and
  sends no `waitingSince`, because the field only shows when the blank task started on WAITING
  (`task-detail.html:248`). The server presumably defaults it. AC1 only requires `waitingSince` = today for the
  Waiting For view, which `Waiting For waits since today ...` covers.
- Because the create-mode tests could not run against a working create mode (TW-1), their assertions were
  checked against the code and template, not executed against a passing implementation. After the fix, failures
  there may also come from a wrong test expectation, so they need a second look then.

## Coverage

Status: partial-failed. The coverage run over all GTD specs exited 1 (26 failing tests from TW-1) and Vitest wrote
no report (`coverage/` was removed and not regenerated). The numbers below come from a second, diagnostic run that
leaves out `task-detail-create.spec.ts`. They are not verified task coverage: the create-mode code in
`task-detail.ts` is unreached because of TW-1.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-gtd-add-to-list; base
  71ba0391836462da2d85b5f96c422a8dcc2bad33; HEAD e0c21822f54b989b8b3f4e335adb652bc8511f95; task commits
  2277b6f05, 444ef4df1, f260c1013 supplied by the parent; file list from
  `git diff --name-only 71ba03918 HEAD -- web/src`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD above with no production changes, plus
  sha256 of the test files: task-create-dialog.spec.ts 416008b4…e0e41, task-detail-create.spec.ts af1a73a4…f1f03,
  task-draft.spec.ts 6efb5044…1a76cf1b21a, list-pages.spec.ts be3cba79…d39b34fa82dd75138f8a87e20ff7d6c195,
  next-view.spec.ts df472c77…a626ca (the same before and after the runs).
- Exact included files: `web/src/app/features/gtd/data/task-store.ts`, `lists/list-page.ts`,
  `lists/scheduled-page.ts`, `lists/someday-page.ts`, `lists/waiting-page.ts`, `next/next-view.ts`,
  `task-detail/task-create-dialog.ts`, `task-detail/task-detail.service.ts`, `task-detail/task-detail.ts`,
  `task-detail/task-draft.ts` (all under `web/src/app/features/gtd/`). Excluded: the `.html` templates (compiled
  into the component, v8 has no separate counters for them), `messages.xlf` / `messages.de.xlf` (translations, no
  executable code), `list-pages.spec.ts` (a test). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` via
  `ng test` (`npm run coverage`), working directory = repo root with `--prefix web`. Run 1 (failed):
  `npm --prefix web run coverage -- --include=src/app/features/gtd/**/*.spec.ts`. Run 2 (diagnostic):
  `npm --prefix web run coverage -- --include=src/app/features/gtd/task-detail/task-create-dialog.spec.ts --include=src/app/features/gtd/task-detail/task-detail.spec.ts --include=src/app/features/gtd/task-detail/task-detail-page.spec.ts --include=src/app/features/gtd/task-detail/task-draft.spec.ts --include=src/app/features/gtd/task-detail/task-detail.service.spec.ts --include=src/app/features/gtd/next/**/*.spec.ts --include=src/app/features/gtd/lists/**/*.spec.ts --include=src/app/features/gtd/data/**/*.spec.ts`
- Run start/completion time and exit status: run 1 started 2026-11-29T08:24:37Z, about 17 s, exit 1 (1087 passed,
  26 failed), no report; run 2 started 2026-11-29T08:25:08Z, about 10 s, exit 0 (16 files, 571 tests passed).
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256
  850a068dd86ba6359d92be22f9148b19352ff3f6e4a01de958e7b99cbc9d3251), `web/coverage/web/coverage-summary.json`
  (sha256 fc4ccd75e508faa7eb9f6d5c1c5c82c6993ab9959e7be38ac4893a5262e101cc), from run 2.
- Evidence outputs are fresh and inputs stayed unchanged: run 1 removed the old 2026-11-23 report and wrote none,
  so run 2's files were created fresh. Test file hashes and production files (git status) are the same before and
  after.
- Final run after latest test additions and production fixes: yes for test additions; no production fix exists yet
  (TW-1 open). After the fix, coverage must be measured again with `task-detail-create.spec.ts` included.

Values below use covered/total (percentage), diagnostic run 2.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/data/task-store.ts` | 86/86 (100%) | 99/102 (97.05%) | 29/29 (100%) | 69/69 (100%) |
| `web/src/app/features/gtd/lists/list-page.ts` | 35/35 (100%) | 8/9 (88.88%) | 11/11 (100%) | 29/29 (100%) |
| `web/src/app/features/gtd/lists/scheduled-page.ts` | 9/9 (100%) | 10/11 (90.9%) | 3/3 (100%) | 5/5 (100%) |
| `web/src/app/features/gtd/lists/someday-page.ts` | 9/9 (100%) | 10/11 (90.9%) | 5/5 (100%) | 5/5 (100%) |
| `web/src/app/features/gtd/lists/waiting-page.ts` | 32/32 (100%) | 19/21 (90.47%) | 12/12 (100%) | 24/24 (100%) |
| `web/src/app/features/gtd/next/next-view.ts` | 104/107 (97.19%) | 40/43 (93.02%) | 40/41 (97.56%) | 88/90 (97.77%) |
| `web/src/app/features/gtd/task-detail/task-create-dialog.ts` | 66/68 (97.05%) | 42/42 (100%) | 12/14 (85.71%) | 46/46 (100%) |
| `web/src/app/features/gtd/task-detail/task-detail.service.ts` | 20/21 (95.23%) | 8/8 (100%) | 16/17 (94.11%) | 18/19 (94.73%) |
| `web/src/app/features/gtd/task-detail/task-detail.ts` | 363/398 (91.2%) | 237/262 (90.45%) | 72/76 (94.73%) | 299/325 (92%) |
| `web/src/app/features/gtd/task-detail/task-draft.ts` | 117/117 (100%) | 154/156 (98.71%) | 16/16 (100%) | 92/92 (100%) |
| Aggregate (summed counters, 10 files; templates and xlf excluded as above) | 841/882 (95.35%) | 627/665 (94.29%) | 216/224 (96.43%) | 675/704 (95.88%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `task-detail.ts:576-590` (`startCreate`), `596-611` (`create`), `614-618` (Escape in create mode), `636` (save dispatches to create), `152` (Tickler filtered from lists), `347` (New project in create mode) | AC1, AC2, AC4: the whole create mode | Tests written (task-detail-create.spec.ts) but they cannot reach this code: `startCreate` is never called (TW-1). Left out of run 2 because the failing run gives no report |
| `task-detail.service.ts:45-46` (`create`) | AC2: POST /api/v1/tasks, silent errors | Reached only via create mode; covered by `Add task creates exactly one task ...` once TW-1 is fixed (checks `createTask` and `SILENT_ERRORS`) |
| `task-create-dialog.ts:156, 160` (anonymous functions of `viewChild.required` and the default `shown = () => true`) | Default filter predicate when a view passes none | Not material: every view passes `[shown]`; no test added |
| `task-draft.ts:273[1], 274[1]` (Waiting For without waiting-for text / without `waitingSince`) | createRequest skips empty waiting fields | Partly covered by `createRequest` tests; the no-`waitingSince` branch is reachable only when the list is switched to Waiting For in the form (see Observations). Low risk, no test added |
| `next-view.ts:253-255` (`toggleDone` reopen branch), `218[1]`, `82[0]`; `task-store.ts:62[1], 101[1], 119[1]`; `list-page.ts:13[1]`; `scheduled-page.ts:14[0]`; `someday-page.ts:13[0]`; `waiting-page.ts:34[0], 62[1]` | Code that existed before this task (whole-file metric) | Outside the task's changes; no test added |

## Unable to test

- Create mode end to end (the form, POST, retry, Cancel/Escape, focus on the title): tests are written but cannot
  pass until TW-1 is fixed. They must be run again after the fix, together with a fresh coverage run.
- AC5 `cd web && npm run check` and `.taskcheck`: not run, as the parent asked (a check was running in parallel).
  The parent runs them after the fix.
- German translations: not unit-testable; the 14 new ids were checked in both xlf files. `npm run build:de` was not
  run.
- Screen reader behavior beyond the DOM (real announcements of the `role=status` notice, dialog labelling in a real
  browser): needs a browser/AT check; the unit tests only cover the attributes and focus moves.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion.
