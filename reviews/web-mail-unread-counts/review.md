# Code Review

Date: 2026-11-29

Task: web-mail-unread-counts - Mail sidebar: unread counts per folder and account

Scope: full task implementation at final revision 8a5547b4d0a0847b35a3ec39a35ca97f3958afe8 (`git diff b61a5fcfb HEAD -- web/`), with a focused delta review of `git diff f12eaa871 HEAD -- web/`. Task code commits: e5322a60d (implementation), f12eaa871 (e2e locators accept the unread suffix), 20510fdd9 (fixer: phase 5 demo folder loop, CR-2), f95c63716 (test-writer unit tests). HEAD is a merge of origin/main; that merge changes no file under `web/` (only `tasks/web-mail-unread-counts.md`), so it does not affect the reviewed code.

Requirements:
- tasks/web-mail-unread-counts.md acceptance criteria 1-5 and the two recorded assumptions (reload on every MAIL_FOLDER event, debounced 300 ms; badge aria-hidden, row aria-label carries the exact count, Archive/Spam show badges)
- AGENTS.md project notes (lint, i18n, feature folder, style budget, grep e2e for changed selectors)
- Previous review of f12eaa871 and reviews/web-mail-unread-counts/fixes.md
- Parent instructions (delta review, do not run Gradle, do not commit)

Git range:
- Branch: main
- HEAD: 8a5547b4d0a0847b35a3ec39a35ca97f3958afe8 (revision reviewed)
- Base/start: b61a5fcfb (merge-base with origin/main); delta start f12eaa871
- Commits reviewed: 4 task code commits (e5322a60d, f12eaa871, 20510fdd9, f95c63716) plus the main merge (no web changes)

Summary: 0 P0, 0 P1, 0 P2, 1 P3 (open); earlier CR-1 and CR-2 resolved

## P0 Critical

None.

## P1 High

- [x] **CR-1 | Reviewed commits had no tests for badge rules, sums or the new refresh behaviour** (resolved in f95c63716)
    - File: `web/src/app/features/mail/list/mail-folders-store.spec.ts:134`, `web/src/app/features/mail/list/mail-folder-tree.spec.ts:373`
    - Category: Tests
    - Problem (original): criterion 5 tests were missing in the committed code.
    - Current status: Resolved. The store spec now covers `unreadBadge` (0, negative, 1, 998, 999, 1000, large -> "999+"), `folderUnread` (ordinary/Inbox/Archive/Spam counted; SENT/DRAFTS/TRASH, non-selectable, missing and negative -> 0), `inboxUnreadOf` (role first, path INBOX case-insensitive fallback, none -> 0), `inboxUnread` per account and total (Projects excluded, account without id skipped) and a burst of 10 MAIL_FOLDER events causing exactly one `accounts()` call with the new counts held. The tree spec covers badge text and "999+", hidden badge and no bold/aria-label at 0, no badge on Sent/Drafts/Trash/non-selectable group, the `unread` class, aria-labels "Inbox, 3 unread" and "Archive, 1000 unread" (exact count above 999), `aria-hidden` badge, account header badges and aria-labels while both accounts are collapsed (`aria-expanded="false"`), no header badge at 0, the "All inboxes" sum including "999+" with exact count in the label, and a rendered burst-to-one-reload. The assertions check rendered behaviour rather than internals, the fixtures go through the real store and `FakeEvents`, and fake timers are restored in `finally`.

- [x] **CR-2 | Phase 5 demo e2e still matched sidebar folder links by exact name** (resolved in 20510fdd9)
    - File: `web/e2e/phase5/demo.spec.ts:110`
    - Category: Tests
    - Problem (original): the folder loop used `{ name: folder, exact: true }`, which fails once a folder carries ", N unread".
    - Current status: Resolved. The loop now uses `unreadName(folder)` (line 363), an anchored regex with escaped name and an optional `, \d+ unread` suffix, so it still matches exactly one link per folder and stays strict about the visible name. Remaining exact locators were rechecked: `name: 'Sent', exact: true` (line 335) is safe because Sent never gets a suffix; `web/e2e/mail-list/list.spec.ts:77` (`name: 'Inbox'`) and the `All inboxes` locators are substring matches; the other `exact: true` hits in `web/e2e` are not sidebar folder rows.

## P2 Medium

None.

## P3 Low

- [ ] **CR-3 | Unrelated formatting change and duplicated escape regex** (partly invalid, remainder open and optional)
    - File: `web/src/app/features/mail/list/mail-next-action.ts:38`, `web/e2e/mail-list/list.spec.ts:71`
    - Category: Quality
    - Problem: The `$localize` re-wrap in `mail-next-action.ts` was confirmed by the fixer to be required by Prettier (reverting it fails `prettier --check`), so that part is invalid. The regex-escape-plus-suffix rule still exists twice: inline in `list.spec.ts:71` and as `unreadName` in `demo.spec.ts:363`.
    - Why it matters: Two copies of the same locator rule to keep in sync if the label format changes; no functional impact.
    - Suggested fix: Optionally move `unreadName` to a shared e2e support helper. Not required for this task.

## Notes on verified behaviour

- Implementation files (`mail-folder-tree.ts`, `mail-folders-store.ts`, `mail-unread-badge.scss`, locale files) are unchanged since f12eaa871; the behaviour verified in the previous review still holds: badge rules and bold name (criterion 1), account header Inbox count rendered inside the toggle so it shows while collapsed and "All inboxes" sum (criterion 2), MAIL_ACCOUNT/MAIL_FOLDER events and resync merged and debounced into one `load()` with the existing sequence guard against out-of-order responses and error handling that keeps the previous tree (criterion 3), `aria-hidden` badge with a localised aria-label and Material primary/on-primary colours (criterion 4).
- Criterion 3 depends on the server publishing MAIL_FOLDER UPDATED after read/unread, archive, delete, move, spam and sync; the web side reacts to any such event, which the new tests exercise.
- Criterion 4 dark-theme readability was not checked visually by this review (colours come from theme tokens).
- Commands run by this review on HEAD 8a5547b4d:
    - `cd web && npx ng test --watch=false --include src/app/features/mail/list/mail-folder-tree.spec.ts --include src/app/features/mail/list/mail-folders-store.spec.ts` -> 2 files, 122 tests passed
    - `npx eslint` on the two changed specs and `e2e/phase5/demo.spec.ts` -> no problems
    - `npx prettier --check` on the same three files -> all files use Prettier code style
- Playwright e2e specs (`mail-list`, `phase5`) were not run by this review; criterion evidence for them must come from the parent's own run against the real stack.

## Review conclusion

No material issues found.
