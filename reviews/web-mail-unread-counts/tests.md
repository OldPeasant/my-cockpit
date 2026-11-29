# Test Report

Date: 2026-11-29

Task: web-mail-unread-counts - Mail sidebar: unread counts per folder and account

Scope: task base 7e7a5eb02a0bb16232583db1030a21b142d57e16, implementation commit ce0a11967 (on main after the rebase it is e5322a60d), and the follow-up e2e locator commit f12eaa871, which is the final revision (HEAD when measured). The parent worker said which commits belong to the task. The e2e commit only changes e2e locators (web/e2e/phase5/demo.spec.ts, web/e2e/mail-list/list.spec.ts). I did not run or edit those files.

Requirements:
- tasks/web-mail-unread-counts.md acceptance criteria 1 to 5
- docs/ARCHITECTURE.md "Coverage"
- Parent worker instructions (which test cases to add)

## Test files changed

- `web/src/app/features/mail/list/mail-folders-store.spec.ts`
- `web/src/app/features/mail/list/mail-folder-tree.spec.ts`

## Tests added or updated

Count: 27 (counting each it.each case once): 16 in the store spec, 11 in the tree spec. No existing test was changed or weakened.

## Requirement coverage

Focused command (F): `cd web && npx ng test --watch=false --include 'src/app/features/mail/**/*.spec.ts' --include 'src/locale/*.spec.ts'`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: badge on selectable folders with unread mail, hidden at 0, "999+" above 999, exactly 999 stays "999" | `unreadBadge` (7 cases: 0, -3, 1, 998, 999, 1000, 123456); `folderUnread` returns the count / ignores a missing or negative count; tree: "shows a badge with the count ... 999+ above 999", "hides the badge and the bold name at 0" | F | Pass |
| AC1: Sent, Drafts, Trash and non-selectable folders show no badge | `folderUnread` "returns 0 for the SENT/DRAFTS/TRASH folder" (3 cases), "returns 0 for a non-selectable group..."; tree "shows no badge on Sent, Drafts, Trash and non-selectable groups" | F | Pass |
| AC1: name is bold when the folder has unread mail (class `unread`) | tree "makes the name bold (class unread) on rows with unread mail", plus negative checks in the 0 and no-badge tests | F | Pass |
| AC2: account header shows that account's Inbox count, also while collapsed | `inboxUnreadOf` (Inbox found by role, else by the name INBOX, else 0); store "sums the Inbox unread counts by account and in total", "counts an account without an Inbox or without an id as 0"; tree "shows each account Inbox count in its header, also while collapsed", "shows no header badge ... without unread Inbox mail" | F | Pass |
| AC2: "All inboxes" shows the sum of every account's Inbox count | store "sums the Inbox unread counts..." (Projects unread is left out of the sum); tree "shows the sum of all Inbox counts on All inboxes", "shows 999+ on All inboxes when the sum exceeds 999", "shows no badge on All inboxes without unread Inbox mail" | F | Pass |
| AC3: counts refresh on change events; a burst causes one reload | store live reloads "reloads once for a burst of message events and then holds the new counts" (10 events: 1 reload, new counts), plus the existing burst, resync and folder-event tests; tree "renders the new counts after a burst of change events causes one reload" | F | Pass |
| AC4: accessible label ("Inbox, 3 unread"), badge hidden from screen readers | tree "labels rows for screen readers with the exact count..." (also "Archive, 1000 unread" when the badge says 999+), header labels "work@example.test, 3 unread", "All inboxes, 5 unread"; no aria-label when there is nothing unread | F | Pass |
| AC4: readable in light and dark theme | none | - | Not testable in Vitest (jsdom does not compute colors). Needs a visual check by the parent worker. |
| AC5: Vitest coverage, `npm run check` passes | all tests above; the full web suite ran under `npm run coverage` | `cd web && npm run coverage` | Pass (202 files, 5178 tests). I did not run `npm run check` myself (lint ran only on the changed spec files, see below). |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include 'src/app/features/mail/**/*.spec.ts' --include 'src/locale/*.spec.ts'`

Result:

Pass: 21 files, 974 tests. After Prettier reformatted the two spec files, I ran `npx ng test --watch=false --include 'src/app/features/mail/list/mail-folder*.spec.ts'` again: Pass, 3 files, 165 tests. `npx eslint` on both spec files: clean. `npx prettier --check`: clean after `--write`.

## Full test execution

Command:

`cd web && npm run coverage`

Result:

Pass: 202 files, 5178 tests (the whole web Vitest suite). I did not run Gradle (server or Android), as instructed. The web part is the only part this task touches.

## .taskcheck

Result:

Not run (it runs Gradle, which I was told not to run). The parent worker runs it.

## Bugs found

None.

## Coverage

Status: verified (whole-file coverage of the task-changed web production files).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured as a separate metric. I checked by hand: no uncovered statement or branch falls on a line the task added or changed (see the gaps table).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-mail-unread-counts; base 7e7a5eb02a0bb16232583db1030a21b142d57e16; measured HEAD f12eaa871; task commits ce0a11967 (rebased as e5322a60d) and f12eaa871, as named by the parent worker; file list from `git diff --stat 7e7a5eb02..ce0a11967`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD f12eaa871 plus the two uncommitted spec files. sha256 when measured: mail-folders-store.spec.ts aa927f81...82b945, mail-folder-tree.spec.ts 879163d4...d1f7. Afterwards Prettier changed only whitespace in those two specs, and the focused rerun passed.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/mail/list/mail-folders-store.ts`, `web/src/app/features/mail/list/mail-folder-tree.ts`, `web/src/app/features/mail/list/mail-next-action.ts`. Excluded: `mail-unread-badge.scss` (stylesheet, not executable), `web/src/locale/messages.xlf` and `messages.de.xlf` (translation data; covered by the locale specs in the focused run), and the e2e spec files (test code). Nothing was renamed or deleted.
- Provider/version, command, working directory, and test selection: Vitest v5.0.5 with @vitest/coverage-v8, `npm run coverage` in `web/`, whole web suite.
- Run start/completion time and exit status: 2026-11-29, about 11:11 to 11:13 UTC; the run passed (all tests green).
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256 9cc9a63991649562080ebf8abe4ba72f85967ba502128e515d1cfcf52677d1f7), `web/coverage/web/coverage-summary.json`.
- Evidence outputs are fresh and inputs stayed unchanged: yes. Vitest rewrote `coverage/` during this run, which came after the new tests were written. The only later input change was Prettier whitespace in the spec files.
- Final run after latest test additions and production fixes: yes. No production fixes were made. f12eaa871 changes only e2e files, which these numbers do not include.

Values below use covered/total (percentage), from coverage-summary.json.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/mail/list/mail-folders-store.ts` | 111/111 (100%) | 77/78 (98.71%) | 44/44 (100%) | 90/90 (100%) |
| `web/src/app/features/mail/list/mail-folder-tree.ts` | 174/175 (99.42%) | 86/89 (96.62%) | 40/40 (100%) | 136/136 (100%) |
| `web/src/app/features/mail/list/mail-next-action.ts` | 13/13 (100%) | 7/7 (100%) | 5/5 (100%) | 12/12 (100%) |
| Aggregate (summed counters, all 3 files; none excluded or unmeasured) | 298/299 (99.67%) | 170/174 (97.70%) | 89/89 (100%) | 238/238 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `mail-folders-store.ts:47` (branch: `trees() ?? []` in accountById) | Existing accountById index, not changed by this task | Left as is: the task did not change this line, and the empty case is defensive |
| `mail-folder-tree.ts:282` (statement and branch: `create` without an account id) | Existing folder creation guard, not changed by this task | Left as is: outside the task scope |
| `mail-folder-tree.ts:369` (branch: `store.trees() ?? []`) | Existing code, not changed by this task | Left as is: outside the task scope |
| `mail-folder-tree.ts:172` (class declaration branch reported by the decorator transform) | Compiler-generated code, not behavior | Left as is: not material |

## Unable to test

- AC4 readability in light and dark theme (badge contrast in `mail-unread-badge.scss`): Vitest/jsdom does not compute colors. It needs a visual check or a browser test. The parent worker should decide how to verify it.
- AC3 "within a few seconds" against the real server and SSE stream: covered only with fake events and fake timers. The debounce (REFRESH_DEBOUNCE_MS) is what keeps the delay short.
- The e2e locator changes in f12eaa871 were not run by me (Playwright is out of scope here).

## Summary

Tests added and all validation passed. Task-scoped coverage is sufficient (only uncovered branches are in pre-existing code), and no production defects were found.
