# Fix Report

Date: 2026-11-29

Task: web-mail-folder-nav - Mail sidebar: collapsible accounts and sticky folder pane

Scope: current task; findings CR-1 (P1) and CR-3 (P3) of `reviews/web-mail-folder-nav/review.md`, as assigned by the parent worker. CR-2 (tests for the scroll reset) is handled by the test-writer and is not part of this fix round.

## Fixed findings

### CR-1 - Browser tests still expect every account's folders to be visible on /mail

Files changed:
- `web/e2e/mail-list/list.spec.ts`
- `web/e2e/phase5/demo.spec.ts`

Problem:
After this task no account is open on first load of `/mail`, and a closed account's folder list is `hidden`. The mail list e2e spec and the phase 5 demo clicked or asserted folder links right after opening `/mail`, so those role locators would time out.

Fix:
- `mail-list/list.spec.ts`: instead of clicking the account's Inbox link, the test checks that the account header button (role button, exact name = account address, so the "New folder in ..." button does not match) starts with `aria-expanded="false"`, clicks it, checks `aria-expanded="true"`, the Inbox URL, and that the Inbox link is the current page. The rest of the flow is unchanged.
- `phase5/demo.spec.ts`: new helpers `accountToggle(page)` and `openAccount(page)` (clicks the header only when it is not expanded, then asserts `aria-expanded="true"`). Step 1 asserts the account starts closed, opens it (which shows its Inbox, asserted by the heading), checks all folder links, then goes back via "All inboxes" and asserts the account stays open there before checking the unified list, so steps 2 and later start from the same page as before. Step 3 and the Sent step after `page.goto('/mail')` call `openAccount` before using folder links.

Validation:
- `cd web && npm run e2e:typecheck` - Pass
- `npx prettier --check` and `npx eslint` on the changed files - Pass
- `cd web && npm run e2e -- e2e/mail-list/list.spec.ts e2e/phase5/demo.spec.ts` - see Validation summary

### CR-3 - The folder-switch scroll reset also scrolls to the previous list's cursor row

Files changed:
- `web/src/app/features/mail/list/mail-list-page.ts`

Problem:
`applyRoute` called `restoreScroll(0)` on a folder change; that also ran `scrollIntoView` on the old folder's cursor row, so the reset only ended at the top because the loading state clamped the scroll position.

Fix:
On a folder change `applyRoute` now sets only the scroll container's `scrollTop` to 0 and `this.scrollTop = 0`, without the cursor step. `restoreScroll` is unchanged and still used for restoring a saved list.

Validation:
- `cd web && npx ng test --watch=false --include src/app/features/mail/list` - Pass (9 files, 516 tests, including the test-writer's in-progress spec changes)

## Not fixed

None of the assigned findings.

## Validation summary

Focused tests:
- `cd web && npx ng test --watch=false --include src/app/features/mail/list` - Pass (516 tests)
- `cd web && npm run e2e:typecheck` - Pass
- `npx prettier --check` / `npx eslint` on the three changed files - Pass

Full test suite:
- `cd web && npm run e2e -- e2e/mail-list/list.spec.ts e2e/phase5/demo.spec.ts` (full stack via podman-compose, phase-demos project first) - 30 passed, 1 failed, 5 did not run. All six Phase 5 demo steps passed, including the changed steps 1, 3 and 6. The failure is `e2e/phase1/demo.spec.ts:216` (Phase 1 demo step 5, tickler: timed out waiting for the "Back in the inbox on" field after pressing `t` on the GTD Inbox), which this task does not touch; the 5 skipped tests are the following Phase 1 steps, and the `mail-list` spec was skipped because its project depends on `phase-demos`.
- `cd web && npm run e2e -- --project=chromium --no-deps e2e/mail-list/list.spec.ts` (fresh stack) - 1 passed. Run with `--no-deps` only to exercise the changed spec despite the unrelated Phase 1 failure above.

Lint/type-check/build:
- covered by the focused commands above; `npm run check` not run by the fixer (the test-writer is editing specs in parallel)

`.taskcheck`:
- Not run (left to the parent worker after the test-writer finishes)

Remaining unresolved findings:
0 of the assigned findings

## Final status

All validated findings fixed and validation passed for the changed code (CR-1 and CR-3). The full e2e run still has one failure outside this task (Phase 1 demo step 5, tickler), which the parent worker should judge separately.

Note for the parent worker: the production build during the e2e run warned that `src/app/features/mail/list/mail-list-page.scss` exceeds the 4 kB component style budget (4.29 kB). This comes from the task's own style changes, not from these fixes, and was not changed here.

## Round 2

Date: 2026-11-29

Scope: finding TW-1 from `reviews/web-mail-folder-nav/tests.md`.

### TW-1 - mail-list-page.scss over the 4 kB component style budget

Files changed:
- `web/src/app/features/mail/list/mail-list-page.scss`
- `web/src/app/features/mail/list/mail-list-side.scss` (new)
- `web/src/app/features/mail/list/mail-list-page.ts`

Problem:
`ng build` warned that `mail-list-page.scss` exceeded the 4 kB per-component style budget (4.29 kB), so `npm run check` was not warning-free (AGENTS.md: fix warnings, don't suppress them).

Fix:
Moved the sticky folder-pane rules unchanged into the new `mail-list-side.scss`: the `.side` block with its comment and the `.side` override from the `@media (max-width: 720px)` block (wrapped in the same media query there). Added the file to `styleUrls` as `['./mail-list-page.scss', './mail-list-side.scss', './mail-list-search.scss']`. No other rule in `mail-list-page.scss` or `mail-list-search.scss` targets `.side`, the selectors keep their specificity, and the media override still comes after the base rule, so the cascade and behavior are identical. The budget was not raised.

Validation:
- stylelint: not configured in `web/` (no script or config), so not run
- `npx prettier --check` on the three changed files - Pass
- `npm run lint` (in `web/`) - Pass, all files pass linting
- `npm run build` (in `web/`) - Pass; no budget warning for `mail-list-page.scss` any more. Remaining warnings are outside this task and unchanged by it: initial bundle over 500 kB, and `src/app/features/calendar/views/calendar-view.scss` over the 4 kB budget
- `npx ng test --watch=false --include src/app/features/mail/list/mail-folder-tree.spec.ts --include src/app/features/mail/list/mail-list-page.spec.ts` (in `web/`) - Pass, 2 files, 205 tests

Full test suite / `.taskcheck`:
- Not run by the fixer; left to the parent worker

Remaining unresolved findings (round 2):
0

Final status (round 2):
All validated findings fixed and validation passed.
