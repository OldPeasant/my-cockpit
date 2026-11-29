# Test Report

Date: 2026-11-29

Task: web-mail-folder-nav - Mail sidebar: collapsible accounts and sticky folder pane

Scope: base f8097d6ab50befa7d575e6bdda4aa41522c2db29, HEAD 0ad82ecc5 (task commits f9ca6a0ae, fcf6dbda5; 0ad82ecc5 only adds review.md), plus uncommitted working-tree changes: an in-progress fix of `web/src/app/features/mail/list/mail-list-page.ts` (folder-switch scroll reset without the cursor `scrollIntoView`, review finding CR-3) and e2e spec edits (`web/e2e/mail-list/list.spec.ts`, `web/e2e/phase5/demo.spec.ts`, review finding CR-1) made by the parent/fixer while this run was in progress. Production files in scope: `web/src/app/features/mail/list/mail-folder-tree.ts`, `mail-folder-tree.scss`, `mail-list-page.ts`, `mail-list-page.scss`.

Requirements:
- `tasks/web-mail-folder-nav.md` acceptance criteria and its two recorded assumptions (reopening the shown folder's account does not navigate; sticky offset token)
- `docs/ARCHITECTURE.md` "Coverage"
- `reviews/web-mail-folder-nav/review.md` findings CR-2 (missing scroll test) and CR-3 (cursor row scrolled on folder switch)
- parent instructions (review the collapsible-accounts tests, add folder-switch / search-change scroll tests)

## Test files changed

- `web/src/app/features/mail/list/mail-folder-tree.spec.ts`
- `web/src/app/features/mail/list/mail-list-page.spec.ts`

## Tests added or updated

Count: 14 added (8 in `mail-folder-tree.spec.ts`, 6 in `mail-list-page.spec.ts`); no existing test changed or weakened.

`MailFolderTree > collapsible accounts` (added):
- navigates to the Inbox of an account opened from the unified Inbox
- switches between closed accounts, one open at a time, each showing its Inbox
- reopens the collapsed account of the shown folder without leaving the folder (assumption 1)
- opens an account without an Inbox role folder but navigates nowhere
- never opens an account without an id
- keeps the account a folder is created in open when the folders reload
- follows the shown folder to another account that changes together with a reload
- keeps "All inboxes" at the top, before every account

`MailListPage > ... scroll position > when the shown folder or search changes` (added):
- scrolls the list back to its top when another folder is shown
- does not scroll the old folder's cursor row back into view on a folder switch (regression test for CR-3; with the HEAD version, `restoreScroll(0)` calls `scrollIntoView` on the old cursor row, so this test needs the uncommitted fix)
- scrolls to the top also between the unified Inbox and a folder
- scrolls to the top when a folder search result opens another folder
- keeps the scroll when only the search changes in the same folder
- keeps the scroll when the router repeats the shown folder

The existing 11 collapsible-accounts tests were reviewed and kept: they cover first load (none open), disclosure button with chevron and `aria-controls`, auto-open by URL, account click to Inbox, toggle-only open account, back/forward, last account kept for the unified Inbox, reopen on folder reload, late folder load and keyboard operability.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: disclosure button (chevron, aria-expanded, keyboard), email address, "new folder" button stays | makes each header a labelled disclosure button...; is operable with the keyboard as a native button; gives each account a labelled "New folder" button | `npx ng test --watch=false --include src/app/features/mail/list/mail-folder-tree.spec.ts --include src/app/features/mail/list/mail-list-page.spec.ts` | Pass |
| AC1: closed account opens, closes others, navigates to its Inbox (role INBOX) | opens a closed account, closes the others and shows its Inbox; navigates to the Inbox of an account opened from the unified Inbox; switches between closed accounts...; opens an account without an Inbox role folder but navigates nowhere; never opens an account without an id | same | Pass |
| AC1: open account header only toggles | only toggles the open account, without navigating; reopens the collapsed account of the shown folder without leaving the folder (assumption) | same | Pass |
| AC2: shown folder's account always open (URL, search result, back/forward, create/rename) | opens the account of the shown folder; follows the shown folder to another account (URL, back/forward); follows the shown folder to another account that changes together with a reload; reopens the shown folder account when the folders change; keeps the account a folder is created in open when the folders reload; opens the account once the shown folder becomes known | same | Pass |
| AC2: unified Inbox keeps last opened (none on first load); "All inboxes" visible at top | opens no account on first load...; keeps the last opened account open when the unified Inbox is shown; keeps "All inboxes" at the top, before every account | same | Pass |
| AC3: section-header styling in light and dark theme | none (visual) | - | Not testable in jsdom: needs a visual check in a real browser |
| AC4: sticky sidebar with own scroll, narrow layout without horizontal scroll | none (CSS layout) | - | Not run: jsdom has no layout; needs a browser check |
| AC4: switching folders scrolls the list to its top; message list keeps page scroll | scrolls the list back to its top when another folder is shown; does not scroll the old folder's cursor row...; scrolls to the top also between the unified Inbox and a folder; scrolls to the top when a folder search result opens another folder; existing scroll position and infinite scroll tests | same | Pass |
| AC4: search change in the same folder does not reset the scroll | keeps the scroll when only the search changes in the same folder; keeps the scroll when the router repeats the shown folder | same | Pass |
| AC5: Vitest component tests; `npm run check` passes | all of the above | `cd web && npm run check` | Pass (with build warnings, see Bugs found TW-1) |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include src/app/features/mail/list/mail-folder-tree.spec.ts --include src/app/features/mail/list/mail-list-page.spec.ts`

Result:

Pass: 2 files, 205 tests passed.

`npx prettier --check` and `npx eslint` on both spec files: clean (after `prettier --write` on `mail-folder-tree.spec.ts`).

## Full test execution

Command:

`cd web && npm run coverage` (the whole web Vitest suite with coverage) and `cd web && npm run check` (api:check, lint, e2e typecheck, test:ci, ng build)

Result:

Pass: 202 files, 5139 tests passed; `npm run check` completed through `ng build`.

Server and Android suites were not run: the task is web only, and Gradle was not started to avoid clashing with the parent's concurrent builds.

## .taskcheck

Result:

Not run as a whole (`sh scripts/check.sh` includes the Gradle builds of server and Android, which are outside this web-only scope and could clash with the parent's concurrent work). Its web part, `npm run check`, passed. The parent runs `.taskcheck` before `done`.

## Bugs found

### mail-list-page.scss now exceeds the 4 kB component style budget

Finding ID:

`TW-1`

Test:

`cd web && npm run check` (ng build budget warning; not a failing test)

Production source:

`web/src/app/features/mail/list/mail-list-page.scss`

Requirement:

AGENTS.md "Lint is part of the contract: fix warnings, don't suppress them"; AC5 `npm run check` passes.

Expected behavior:

The build emits no new warning for files this task changes.

Actual behavior:

`ng build` warns: "src/app/features/mail/list/mail-list-page.scss exceeded maximum budget. Budget 4.00 kB was not met by 285 bytes with a total of 4.29 kB." The source grew from 5001 bytes at the base to 5505 bytes with this task's sticky-pane rules; the overrun (285 bytes) is about the size of the added rules, so the warning is very likely new with this task (the base build was not run to confirm). The check still exits successfully.

Severity:

Low

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.` (for example move the sticky side-pane rules into a separate stylesheet in `styleUrls`, as other components did)

No functional defects were found. Review finding CR-3 is addressed by the uncommitted change in `mail-list-page.ts`; the new regression test passes against it.

## Coverage

Status: verified (for the working-tree snapshot below, which includes the uncommitted CR-3 fix in `mail-list-page.ts`).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting the added lines of `git diff -U0 f8097d6ab -- web/src/app/features/mail/list/mail-folder-tree.ts` (and the same for `mail-list-page.ts`, working tree) with statement and branch start lines in `coverage-final.json`: `mail-folder-tree.ts` 34/34 statements, 17/17 branches on changed lines; `mail-list-page.ts` 4/4 statements, 4/4 branches on changed lines (100% both).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-mail-folder-nav; base f8097d6ab50befa7d575e6bdda4aa41522c2db29 (from the parent); HEAD 0ad82ecc5; task commits f9ca6a0ae and fcf6dbda5 (`git log f8097d6ab..HEAD`), file scope given by the parent and confirmed by the diff.
- Source/test snapshot identifier (including uncommitted inputs): sha256 `mail-folder-tree.ts` ff86eb63fcc0..., `mail-folder-tree.spec.ts` f99e6365f66b..., `mail-list-page.ts` 374da248b681... (uncommitted CR-3 fix), `mail-list-page.spec.ts` 7bb629056e24..., `mail-folder-tree.scss` 86d063e653cc..., `mail-list-page.scss` d9ccbc686d6f...
- Exact included files; renamed/deleted/excluded files and reasons: measured `mail-folder-tree.ts`, `mail-list-page.ts`. Excluded `mail-folder-tree.scss`, `mail-list-page.scss` (stylesheets, not instrumented by V8), spec files and e2e specs (tests). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8`; `npm run coverage` in `web/`; whole web suite.
- Run start/completion time and exit status: 2026-11-29T10:23:11+01:00 to 10:24:53+01:00; all 5139 tests passed, summary written.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-summary.json` sha256 30201d87e1ba..., `web/coverage/web/coverage-final.json` sha256 d8470b44a83e...
- Evidence outputs are fresh and inputs stayed unchanged: yes; the six input hashes were identical before and after the run. An earlier coverage run (10:20) was discarded because `mail-list-page.ts` changed during it (the parent's CR-3 fix).
- Final run after latest test additions and production fixes: yes, for the code on disk at 10:23; any later production change makes these numbers stale.

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/mail/list/mail-folder-tree.ts` | 154/155 (99.35%) | 74/77 (96.10%) | 36/36 (100%) | 123/123 (100%) |
| `web/src/app/features/mail/list/mail-list-page.ts` | 296/297 (99.66%) | 205/213 (96.24%) | 72/73 (98.63%) | 250/250 (100%) |
| Aggregate (2 measured files; 2 stylesheets excluded) | 450/452 (99.56%) | 279/290 (96.21%) | 108/109 (99.08%) | 373/373 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `mail-folder-tree.ts:159` (class decorator branch) | compiler artefact | none: not behavior |
| `mail-folder-tree.ts:243` (`create` without account id), `:330` (`trees() ?? []` fallback) | pre-existing defensive code, not changed by the task | none: outside task scope |
| `mail-list-page.ts:57, 109, 113, 120, 131, 426, 465, 524, 545` | pre-existing fallbacks and one unused callback, not changed by the task | none: outside task scope |

All lines and branches added by this task are covered.

## Unable to test

- AC3 (section-header look in light and dark theme) and AC4 layout (sticky pane, own vertical scroll, top-bar offset, narrow layout without horizontal scroll): jsdom has no layout or rendering. Needs a browser check (manual or Playwright) by the parent.
- The updated Playwright specs (`web/e2e/mail-list/list.spec.ts`, `web/e2e/phase5/demo.spec.ts`, review finding CR-1) were edited by the parent/fixer during this run and were not run here; they need a run against the e2e stack.

## Summary

Tests added and all validation passed for the folder tree and the folder-switch scroll reset (including a regression test for CR-3). One Low build-warning finding (TW-1, style budget of `mail-list-page.scss`) must be passed to the `fixer`; visual and layout criteria (AC3, AC4 sticky/narrow) remain untested here and need a browser check.
