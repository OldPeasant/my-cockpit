# Code Review

Date: 2026-11-29

Task: web-mail-folder-nav - Mail sidebar: collapsible accounts and sticky folder pane

Scope: round 2 on the final code, `git diff 5cffa7401..HEAD -- web` (all task commits after the base), committed changes only

Requirements:
- tasks/web-mail-folder-nav.md acceptance criteria 1-5 and the recorded assumptions (reopening the collapsed account of the shown folder does not navigate; sticky offset `var(--app-topbar-height, 3.75rem)`)
- SPEC.md, docs/ARCHITECTURE.md, AGENTS.md project notes
- Round 1 review (CR-1..CR-3) and reviews/web-mail-folder-nav/fixes.md (rounds 1 and 2)
- Existing conventions in web/src/app/features/mail/list, web/src/app/shell and web/e2e

Git range:
- Branch: main
- HEAD: 9fef21d5e2380428bc80dcd7c58ad7b28032c7a0
- Base/start: 5cffa7401e641b897c1a26c817b2b475c76303ee
- Commits reviewed: 6 (b383574c8, 7305f3ce2, c650bb233, 8f580338a, 34ae6f2ef, 9fef21d5e; c650bb233 touches only reviews/)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Round 1 findings

- CR-1 (P1, e2e specs expected all folders visible on /mail): resolved. `web/e2e/mail-list/list.spec.ts` now checks the account header starts with `aria-expanded="false"`, clicks it, and asserts the expanded state, the Inbox URL and `aria-current="page"` on the Inbox link. `web/e2e/phase5/demo.spec.ts` adds `accountToggle`/`openAccount` helpers (exact name match, so the "New folder in ..." button does not match) and opens the account before every folder link use in steps 1, 3 and 6. Step 1 goes back via "All inboxes" and asserts the account stays open, so later steps start from the same page as before. A grep of `web/e2e` for the folder navigation, the account region and folder link names finds no other spec that depends on the tree's folder links. The fixer recorded a run of the changed specs: all Phase 5 steps passed. The only failure was Phase 1 demo step 5 (tickler), which this task does not touch, and the mail-list spec passed when run with `--no-deps`. The parent still has to run the full e2e for the final evidence.
- CR-2 (P2, no test for the scroll reset): resolved. `mail-list-page.spec.ts` "when the shown folder or search changes" covers a folder switch, unified Inbox to folder and back, a search result opening another folder, a search-only change (scroll kept) and a repeated route (scroll kept, no reload).
- CR-3 (P3, the reset also scrolled to the old cursor row): resolved. `applyRoute` (`mail-list-page.ts:206-212`) now sets only the container's `scrollTop` and `this.scrollTop` to 0 when the folder changes, and it skips the first application, so a restored list still gets its saved position through `restoreScroll`. A test asserts that `scrollIntoView` is not called and that the position saved on leaving is 0.
- TW-1 (style budget, fixer round 2): the sticky `.side` rules moved unchanged into `mail-list-side.scss`, and the media override comes after the base rule in the same file. `styleUrls` order is page, side, search. No other stylesheet targets `.side`, so the cascade is unchanged. I did not re-run the production build. The fixer's report says `npm run build` no longer warns for this component.

## Review conclusion

No material issues found.

What I checked without finding a problem:
- Criterion 1: each header is a native `button` inside the `h2`, with a chevron, `aria-expanded`, `aria-controls` pointing to the account's `ul`, and the email address as its text. The "new folder" button stays. `toggle` (`mail-folder-tree.ts:194-206`) closes the open account without navigating. A closed account becomes the only open one and goes to its INBOX-role folder, except when it holds the shown folder, which follows the recorded assumption. An account without an id or without an INBOX folder does not navigate.
- Criterion 2: the `linkedSignal` (`mail-folder-tree.ts:178-184`) uses the shown folder's account and the trees as its source. It reopens that account on a URL change, back/forward, a search result, folder create/rename (the trees reload) and folders that load late. With "All inboxes" it keeps the previous value, and nothing is open on first load. "All inboxes" stays above the account sections.
- Criterion 3: every account section has a `--app-border` divider. The open account's header gets a `--mat-sys-surface-container` background, and the header text uses title-small at weight 600. These are theme tokens, so they also work in dark theme. Focus-visible and reduced motion are handled.
- Criterion 4: `.side` is sticky below the shell's sticky top bar, with `max-height` from `100dvh` and its own `overflow-y: auto`. `scrollContainer` starts at the page host's parent, so the list still scrolls the shell's content, and infinite scroll, cursor scrolling and keyboard shortcuts keep the same container. At 720px and below the pane goes back to static, in second position, without a max-height, so the narrow layout gets no horizontal scroll.
- Criterion 5: `mail-folder-tree.spec.ts` "collapsible accounts" covers expand/collapse, account click to Inbox navigation, auto-open from the current folder (URL, late folder load, reload, create), toggle-only for the open account, and one account open at a time. The "keyboard" test dispatches a click on a focused native button, which matches how browsers activate buttons with Enter and Space.
- I did not run tests or builds in this review, because a test-writer was running vitest at the same time. Whether `npm run check` passes and how the pane looks in a real browser (light and dark, sticky offset) has to come from the parent's evidence.
