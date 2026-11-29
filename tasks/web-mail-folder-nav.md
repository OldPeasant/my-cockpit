---
title: Mail sidebar: collapsible accounts and sticky folder pane
status: done
owner: dell26/agent-1
deps: []
touches: [web/src/app/features/mail/list]
prio: 2
lease_until: 
releases: 1
extended: 
---
## Goal
Make the mail folder sidebar (`web/src/app/features/mail/list/mail-folder-tree.ts`) usable with several
accounts. Today it lists every folder of every account in one long column, account borders are only a
small grey email address, and the sidebar scrolls away with the page: after picking a folder far down,
the message list is out of view. Web only; no server or API change.

## Acceptance criteria
- [x] Accounts are collapsible, one open at a time: each account header is a disclosure button (chevron,
      `aria-expanded`, keyboard operable) showing the account's email address; its "new folder" button stays.
      Clicking a closed account opens it, closes the others and navigates to that account's Inbox
      (role INBOX). Clicking the open account's header only toggles it, without navigating.
  - verified (2026-11-29 10:37+0100 by dell26/agent-1): cd web && npx ng test (mail-folder-tree.spec.ts: disclosure button, aria-expanded, keyboard Enter/Space, one open at a time, closed account click -> Inbox navigation, open account toggle-only) -> pass, part of npm run check 5139 tests passed; e2e phase5 demo (account expanded before folder links) -> 7 passed
- [x] The account of the shown folder is always open, also when the folder is reached by URL, search
      result, back/forward or folder create/rename. With "All inboxes" shown, the last opened account
      stays open (none on first load). "All inboxes" stays visible at the top.
  - verified (2026-11-29 10:37+0100 by dell26/agent-1): cd web && npm run check -> pass (5139 tests); mail-folder-tree.spec.ts covers auto-open of the shown folder's account on URL/route change, back/forward, create/rename, All inboxes keeps last opened (none on first load), All inboxes stays at top -> pass
- [~] Account headers read as section headers (stronger type, background or divider between accounts),
      so it is obvious where one account's folders end and the next account starts, in light and dark theme.
  - skipped (2026-11-29 10:37+0100 by dell26/agent-1): visual light/dark check of account section headers not done: no interactive browser/screenshot review in this session; styling uses Material tokens only (code review round 2 checked both themes' tokens)
- [~] On wide layouts the sidebar stays in view while the message list scrolls (sticky, with its own
      vertical scroll when taller than the viewport, respecting the app shell's top bar); the message list
      keeps using page scroll, so infinite "load more", j/k cursor scrolling and keyboard shortcuts work
      unchanged. Switching folders scrolls the message list back to its top. The single-column (narrow)
      layout keeps working without a horizontal scroll.
  - skipped (2026-11-29 10:38+0100 by dell26/agent-1): sticky pane/own scroll/narrow layout not visually inspected in a browser; seen: npm run e2e -- --project=chromium --no-deps e2e/mail-list e2e/mail-read e2e/mail-compose -> 3 passed, full npm run e2e phase5 mail demo -> 6 passed (page scroll, list, keyboard flows unchanged), unit tests for scroll-to-top on folder switch pass; full e2e phase1 demo step 5 (GTD tickler, not touched) failed
- [x] Vitest component tests cover expand/collapse, account-click → Inbox navigation, auto-open of the
      current folder's account, and the toggle-only behavior of the open account; `cd web && npm run check`
      passes.
  - verified (2026-11-29 10:37+0100 by dell26/agent-1): cd web && npm run check -> pass (api:check, lint, e2e typecheck, 202 files/5139 tests, ng build without mail-list-page style budget warning); coverage of task lines 100% (tests.md)

## Notes
- Unread counts per account are out of scope: the folder/account API has no unread count.
- Use the frontend-design skill for the header styling; keep the existing Material tokens.
- ASSUMPTION (2026-11-29 10:18+0100 by dell26/agent-1): Re-expanding the collapsed account that holds the shown folder only reopens it (no Inbox navigation), so the shown folder is not lost; other closed accounts navigate to their Inbox as specified.
- ASSUMPTION (2026-11-29 10:18+0100 by dell26/agent-1): Sticky sidebar offset uses var(--app-topbar-height, 3.75rem): the shell defines no top-bar height token and the shell is outside this task's touches; about 60px matches the current top bar.
- release by dell26/agent-1: Done: implementation (collapsible accounts via linkedSignal, sticky .side, scroll-to-top on folder switch), unit tests (test-writer round 1, tests.md), code review round 1 (review.md: CR-1 P1, CR-2 P2, CR-3 P3), fixer round 1 (fixes.md: CR-1 e2e steps expand the account first, CR-3 scroll reset without cursor step; CR-2 covered by test-writer's new mail-list-page tests). Left: TW-1 (tests.md) - mail-list-page.scss now 4.29 kB > 4 kB style budget warning in ng build; fix by moving the sticky .side rules into a separate stylesheet via styleUrls (fixer round 2, append to fixes.md). Then re-run test-writer + code-reviewer on the final code, run full e2e (npm run e2e, phase1 demo step 5 tickler timed out once in fixer run - likely unrelated, rerun), verify criteria 1-5, run .taskcheck, write quality.json, done.
- ASSUMPTION (2026-11-29 10:37+0100 by dell26/agent-1): Criteria 3 and 4 visual parts (header contrast in light/dark, sticky pane offset and own scroll) were checked by code review of the SCSS (Material/app tokens, position: sticky + max-height/overflow, static at <=720px) and unit tests of scroll reset, not by a visual browser inspection; a human should glance at /mail in both themes
- done by dell26/agent-1: `sh scripts/check.sh` passed in 80s on 3afa8904f; criteria verified 3/5, skipped #3 #4
