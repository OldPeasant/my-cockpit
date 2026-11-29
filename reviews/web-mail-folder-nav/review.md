# Code Review

Date: 2026-11-29

Task: web-mail-folder-nav - Mail sidebar: collapsible accounts and sticky folder pane

Scope: `git diff f8097d6ab..HEAD -- web/` (mail-folder-tree.ts/.scss/.spec.ts, mail-list-page.ts/.scss), committed changes only

Requirements:
- tasks/web-mail-folder-nav.md acceptance criteria and recorded assumptions (re-expanding the shown folder's collapsed account does not navigate; sticky offset `var(--app-topbar-height, 3.75rem)`)
- SPEC.md, docs/ARCHITECTURE.md, AGENTS.md project notes
- Existing conventions in web/src/app/features/mail/list and web/src/app/shell

Git range:
- Branch: main
- HEAD: fcf6dbda54aa0ed849344ed8caa1ec156afb1849
- Base/start: f8097d6ab50befa7d575e6bdda4aa41522c2db29
- Commits reviewed: 2 (f9ca6a0ae, fcf6dbda5)

Summary: 0 P0, 1 P1, 1 P2, 1 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Browser tests still expect every account's folders to be visible on /mail**
    - File: `web/e2e/mail-list/list.spec.ts:69`, `web/e2e/phase5/demo.spec.ts:106`, `web/e2e/phase5/demo.spec.ts:140`, `web/e2e/phase5/demo.spec.ts:321`
    - Category: Integration
    - Problem: With this change no account is open on first load of `/mail` (criterion 2), and closed accounts put their folder list in `<ul hidden>` (`mail-folder-tree.ts:79`). The Playwright tests above open `/mail` and then click or assert folder links inside the account region (`accountTree.getByRole('link', { name: 'Inbox' })`, `tree.getByRole('link', { name: folder })...toBeVisible()`, `accountTree(page).getByRole('link', { name: 'Sent' })`). Playwright role locators skip hidden elements, so these steps now time out. The diff does not touch these specs, and `.taskcheck` does not run e2e, so the check will not catch it.
    - Why it matters: The mail list e2e suite and the phase 5 demo flow fail after this task. That breaks the existing browser coverage of the mail list and blocks later phase demo runs.
    - Suggested fix: Update the specs to the new interaction. Before using folder links, expand the account by clicking its disclosure button (`getByRole('button', { name: ADDRESS })` inside the region, which also opens its Inbox). Or, where the step just wants the Inbox, assert the navigation that the account click does. Then run the affected Playwright specs against the stack they name.

## P2 Medium

- [ ] **CR-2 | Scrolling back to the top on a folder switch has no test**
    - File: `web/src/app/features/mail/list/mail-list-page.ts:207`
    - Category: Tests
    - Problem: Criterion 4 requires "Switching folders scrolls the message list back to its top". The new `restoreScroll(0)` call in `applyRoute` is not covered by any test at HEAD. `mail-list-page.spec.ts` only tests restoring a saved scroll position and starting at 0 on first load, not a route change from one folder to another while scrolled. The search-only case (same folder, scroll kept) is not covered either.
    - Why it matters: A later change to `applyRoute` (for example the early return or the `first` handling) could silently drop the scroll reset.
    - Suggested fix: Add a page test that scrolls the container (existing `document.body.scrollTop` pattern), changes the `folderId` route param, and asserts the scroll is 0. Add a second test where only the search changes and assert the scroll is kept.

## P3 Low

- [ ] **CR-3 | The folder-switch scroll reset also scrolls to the previous list's cursor row**
    - File: `web/src/app/features/mail/list/mail-list-page.ts:207` (via `restoreScroll`, lines 250-258)
    - Category: Quality
    - Problem: `restoreScroll(0)` sets `scrollTop = 0` and then calls `scrollIntoView({ block: 'nearest' })` on the row of `store.cursorId()`. At that point the cursor and the rendered rows still belong to the old folder (`store.load` runs afterwards). So the page first jumps to the old cursor row. The list only ends up near the top because `load` then replaces the list with the short "Loading messages…" state and the browser clamps the scroll position. The tracked `this.scrollTop` is also set from the old cursor position.
    - Why it matters: The scroll reset works only because of that clamping, not because of the code's intent. It would stop working if the loading state ever kept the old rows (for example a stale-while-loading change).
    - Suggested fix: For a folder switch, reset only the container's scroll position (set `scrollTop = 0` and update `this.scrollTop`) without the cursor `scrollIntoView`. Or call it after `store.load` has cleared the cursor.

## Review conclusion

Material issues found; fix before completing the task.

Notes on what was verified with no finding: the linkedSignal open-account logic meets criteria 1 and 2 (auto-open on URL, back/forward, folder create/rename and late folder load; last account kept for "All inboxes"; none on first load; toggle-only for the open account; Inbox navigation for other closed accounts, following the recorded assumption). The headers are native buttons with `aria-expanded`/`aria-controls`, and the "new folder" button stays. The header styling uses theme-aware Material tokens. The sticky pane sits inside `mat-sidenav-content`, the same scroll container as the shell's sticky top bar, and narrow layouts reset it to static. `npx ng test --watch=false --include src/app/features/mail/list/mail-folder-tree.spec.ts` -> 64 passed. Whether the pane looks right in a real browser (light and dark theme, sticky offset) was not checked in this review.
