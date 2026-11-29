# Test Report

Date: 2026-11-29

Task: web-mail-folder-nav - Mail sidebar: collapsible accounts and sticky folder pane (test-writer round 2, final code)

Scope: base 5cffa7401e641b897c1a26c817b2b475c76303ee (from the parent), measured HEAD 9fef21d5e2380428bc80dcd7c58ad7b28032c7a0. Task commits (`git log 5cffa7401..HEAD`): b383574c8 (implementation), 7305f3ce2 (tests), c650bb233 (review round 1, reviews only), 8f580338a (test-writer round 1 tests and report), 34ae6f2ef (fixer round 1: CR-1 e2e steps, CR-3 scroll reset), 9fef21d5e (fixer round 2: TW-1 sticky `.side` rules moved into `mail-list-side.scss`). Clean working tree; no uncommitted inputs. Production files in scope (`git diff --name-only 5cffa7401..HEAD -- web/src`, without specs): `web/src/app/features/mail/list/mail-folder-tree.ts`, `mail-folder-tree.scss`, `mail-list-page.ts`, `mail-list-page.scss`, `mail-list-side.scss` (new).

Requirements:
- `tasks/web-mail-folder-nav.md` acceptance criteria 1-5 and its two recorded assumptions (reopening the shown folder's account does not navigate; sticky offset token)
- `docs/ARCHITECTURE.md` "Coverage"
- `reviews/web-mail-folder-nav/fixes.md` (rounds 1 and 2) and the round 1 test report findings
- parent instructions for round 2 (check AC 1-5 coverage, add tests only for a real gap, no Playwright run)

## Test files changed

None in this round. Round 1 test files of this task (already committed): `web/src/app/features/mail/list/mail-folder-tree.spec.ts`, `web/src/app/features/mail/list/mail-list-page.spec.ts`.

## Tests added or updated

Count: 0 in round 2.

Review of the final code against the existing tests:
- Fixer round 1 changed the folder-switch scroll reset in `mail-list-page.ts` (CR-3) into its committed form. The round 1 regression test "does not scroll the old folder's cursor row back into view on a folder switch" and "scrolls the list back to its top when another folder is shown" exercise exactly that branch and pass against the committed code; changed-line coverage of `mail-list-page.ts` is complete.
- Fixer round 2 (TW-1) only moved CSS rules into a new stylesheet and added it to `styleUrls`; there is no new behavior a jsdom test can observe. The build no longer warns about `mail-list-page.scss`.
- Fixer round 1 e2e edits (CR-1) are Playwright specs, run by the parent.

So no real gap exists for AC 1, 2, 4 (scroll reset) and 5; the existing 25 collapsible-accounts tests in `mail-folder-tree.spec.ts` and the 6 folder-switch scroll tests in `mail-list-page.spec.ts` (listed in round 1) remain the evidence.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: disclosure button (chevron, aria-expanded, keyboard), email address, "new folder" button stays | makes each header a labelled disclosure button...; is operable with the keyboard as a native button; gives each account a labelled "New folder" button | `npm --prefix web run check` (test:ci, whole suite) | Pass |
| AC1: closed account opens, closes others, navigates to its Inbox (role INBOX) | opens a closed account, closes the others and shows its Inbox; navigates to the Inbox of an account opened from the unified Inbox; switches between closed accounts, one open at a time, each showing its Inbox; opens an account without an Inbox role folder but navigates nowhere; never opens an account without an id | same | Pass |
| AC1: open account header only toggles | only toggles the open account, without navigating; reopens the collapsed account of the shown folder without leaving the folder (assumption 1) | same | Pass |
| AC2: shown folder's account always open (URL, search result, back/forward, create/rename) | opens the account of the shown folder; follows the shown folder to another account (URL, back/forward); follows the shown folder to another account that changes together with a reload; reopens the shown folder account when the folders change; keeps the account a folder is created in open when the folders reload; opens the account once the shown folder becomes known | same | Pass |
| AC2: unified Inbox keeps last opened (none on first load); "All inboxes" visible at top | opens no account on first load...; keeps the last opened account open when the unified Inbox is shown; keeps "All inboxes" at the top, before every account | same | Pass |
| AC3: section-header styling in light and dark theme | none (visual) | - | Not testable in jsdom: needs a visual check in a real browser |
| AC4: sticky sidebar with own scroll, top-bar offset, narrow layout without horizontal scroll | none (CSS layout, now in `mail-list-side.scss`) | - | Not run: jsdom has no layout; needs a browser check (parent) |
| AC4: switching folders scrolls the list to its top without scrolling the old cursor row | scrolls the list back to its top when another folder is shown; does not scroll the old folder's cursor row back into view on a folder switch; scrolls to the top also between the unified Inbox and a folder; scrolls to the top when a folder search result opens another folder | same | Pass |
| AC4: message list keeps page scroll; search change in the same folder keeps the scroll | keeps the scroll when only the search changes in the same folder; keeps the scroll when the router repeats the shown folder; existing scroll position and infinite scroll tests | same | Pass |
| AC5: Vitest component tests; `cd web && npm run check` passes | all of the above | `npm --prefix web run check` | Pass (no build warning for task files) |

## Focused test execution

Command:

`npm --prefix web run check` (its `test:ci` step runs the whole web Vitest suite, which includes both task spec files)

Result:

Pass: 202 files, 5139 tests passed (2026-11-29, start 10:33:04+01:00).

A separate focused run was not needed: no test was added or changed in this round, and the whole suite ran twice (check and coverage).

## Full test execution

Command:

`npm --prefix web run check` (api:check, `ng lint --max-warnings=0`, e2e typecheck, test:ci, `ng build`), then `npm --prefix web run coverage`

Result:

Pass. api:check: generated client up to date; lint: all files pass; e2e typecheck: pass; test:ci: 202 files, 5139 tests passed; `ng build`: completed. Remaining build warnings are outside this task and existed before it: initial bundle over 500 kB, and `src/app/features/calendar/views/calendar-view.scss` over the 4 kB budget. The round 1 finding TW-1 (`mail-list-page.scss` over budget) no longer appears. Coverage run: 202 files, 5139 tests passed.

Server and Android suites were not run: the task is web only, and Gradle was not started to avoid clashing with the parent's builds.

## .taskcheck

Result:

Not run as a whole (`sh scripts/check.sh` also runs the server and Android Gradle builds, outside this web-only scope and liable to clash with the parent's work). Its web part, `npm run check`, passed. The parent runs `.taskcheck` before `done`.

## Bugs found

None in round 2. Round 1 finding TW-1 (style budget of `mail-list-page.scss`) is fixed by fixer round 2 (commit 9fef21d5e) and confirmed by the `ng build` output above.

## Coverage

Status: verified for HEAD 9fef21d5e (clean working tree).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting the added lines of `git diff -U0 5cffa7401 --` for each of the two files with statement and branch start lines in `coverage-final.json` (script `.tmp/tw2-cov.py`, Git-ignored): `mail-folder-tree.ts` 34/34 statements, 17/17 branches on changed lines; `mail-list-page.ts` 4/4 statements, 4/4 branches on changed lines (100% both). Branch coverage here means branches whose location starts on a changed line.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-mail-folder-nav; base 5cffa7401e641b897c1a26c817b2b475c76303ee (from the parent); HEAD 9fef21d5e2380428bc80dcd7c58ad7b28032c7a0; task commits from `git log 5cffa7401..HEAD` (listed under Scope); file scope from `git diff --name-only 5cffa7401..HEAD -- web/src`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 9fef21d5e with a clean tree (`git status --short` empty before and after). sha256: `mail-folder-tree.ts` ff86eb63fcc0..., `mail-folder-tree.spec.ts` f99e6365f66b..., `mail-folder-tree.scss` 86d063e653cc..., `mail-list-page.ts` 1707bda5e06d..., `mail-list-page.spec.ts` 7bb629056e24..., `mail-list-page.scss` 64b9c0952f12..., `mail-list-side.scss` c7d3410d9545...
- Exact included files; renamed/deleted/excluded files and reasons: measured `mail-folder-tree.ts`, `mail-list-page.ts`. Excluded `mail-folder-tree.scss`, `mail-list-page.scss`, `mail-list-side.scss` (stylesheets, not instrumented by V8), spec files and e2e specs (tests). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8`; `npm --prefix web run coverage` from the clone root (runs in `web/`); whole web suite.
- Run start/completion time and exit status: started 10:34:23+01:00, tests 10:34:37 to about 10:35:43+01:00; all 5139 tests passed, coverage summary written, npm finished without error.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-summary.json` sha256 bcbc236b6dfb..., `web/coverage/web/coverage-final.json` sha256 3671e92be76a... (both written 10:35:43+01:00, during this run).
- Evidence outputs are fresh and inputs stayed unchanged: yes; report files were written by this run, and the seven input hashes were identical before and after it.
- Final run after latest test additions and production fixes: yes; it measures HEAD 9fef21d5e, which includes fixer rounds 1 and 2 and all task tests.

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/mail/list/mail-folder-tree.ts` | 154/155 (99.35%) | 74/77 (96.10%) | 36/36 (100%) | 123/123 (100%) |
| `web/src/app/features/mail/list/mail-list-page.ts` | 296/297 (99.66%) | 205/213 (96.24%) | 72/73 (98.63%) | 250/250 (100%) |
| Aggregate (2 measured files; 3 stylesheets excluded, none unmeasured) | 450/452 (99.56%) | 279/290 (96.21%) | 108/109 (99.08%) | 373/373 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `mail-folder-tree.ts:159` (class decorator branch) | compiler artefact | none: not behavior |
| `mail-folder-tree.ts:243` (`create` without account id), `:330` (`trees() ?? []` fallback) | pre-existing defensive code, not changed by the task | none: outside task scope |
| `mail-list-page.ts:57` (decorator), `:109, 113, 120, 426, 465, 524, 545` (fallback branches), `:131` (one unused callback) | pre-existing fallbacks, not changed by the task | none: outside task scope |

All lines and branches added by this task are covered.

## Unable to test

- AC3 (section-header look in light and dark theme) and AC4 layout (sticky pane, own vertical scroll, top-bar offset, narrow layout without horizontal scroll; rules now in `mail-list-side.scss`): jsdom has no layout or rendering. Needs a browser check by the parent.
- The Playwright specs changed by this task (`web/e2e/mail-list/list.spec.ts`, `web/e2e/phase5/demo.spec.ts`) were not run here, as instructed; their TypeScript compiles (`e2e:typecheck` in `npm run check`). The parent runs the full e2e suite.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. No tests were added in round 2: acceptance criteria 1, 2, 4 (scroll reset) and 5 are covered by the existing Vitest tests, which pass against the final code, and all task-changed lines are covered. `npm run check` passes without a budget warning for task files (TW-1 resolved). AC3 and the AC4 layout need a browser check by the parent.
