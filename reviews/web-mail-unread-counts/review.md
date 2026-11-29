# Code Review

Date: 2026-11-29

Task: web-mail-unread-counts - Mail sidebar: unread counts per folder and account

Scope: task commits from base 7e7a5eb02 to reviewed revision f12eaa871 (`git diff 7e7a5eb02..f12eaa871`), web only. Code commits: e5322a60d (implementation; `git range-diff` shows it identical to the originally reviewed ce0a11967) and f12eaa871 (e2e locators accept the unread suffix). The other commits in the range are board-only (heartbeat, assume).

Requirements:
- tasks/web-mail-unread-counts.md acceptance criteria and recorded assumption (reload on every MAIL_FOLDER event, debounced)
- AGENTS.md project notes (lint, i18n, feature folder, style budget, grep e2e for changed selectors)
- Parent instructions (server publishes MAIL_FOLDER UPDATED per affected folder; do not run Gradle)

Git range:
- Branch: main
- HEAD: f12eaa871 (reviewed revision f12eaa87112a9b3ebb05cc34bc8df60f5216a9b5)
- Base/start: 7e7a5eb02a0bb16232583db1030a21b142d57e16
- Commits reviewed: 5 (2 with code changes, 3 board-only)

Summary: 0 P0, 2 P1, 0 P2, 1 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Reviewed commits have no tests for badge rules, sums or the new refresh behaviour**
    - File: `web/src/app/features/mail/list/mail-folders-store.spec.ts:388`
    - Category: Tests
    - Problem: The only unit-spec change in the range flips one existing assertion (a known-folder UPDATED event now reloads). There are no committed tests for `folderUnread` (Sent/Drafts/Trash/group/missing/negative counts), `unreadBadge` (0 hidden, 999 vs "999+"), `inboxUnreadOf` / `inboxUnread` (per-account and "All inboxes" sum), the burst-to-one-reload behaviour, or the tree rendering (badge, bold class, aria-label "Inbox, 3 unread", account header badge while collapsed). Acceptance criterion 5 names exactly these. The working tree contains uncommitted additions to `mail-folders-store.spec.ts` (apparently from the parallel test-writer) covering the store helpers; they are not part of the reviewed revision.
    - Why it matters: Criterion 5 is not met by the committed code; badge and accessibility rules could regress unnoticed.
    - Suggested fix: Commit the test-writer's store tests and make sure they also cover the `inboxUnread` sum, a debounced burst of MAIL_FOLDER events causing a single `accounts()` call, and a `mail-folder-tree.spec.ts` case for badge text, `unread` class, aria-label and the collapsed account header badge.

- [ ] **CR-2 | Phase 5 demo e2e still matches sidebar folder links by exact name**
    - File: `web/e2e/phase5/demo.spec.ts:110`
    - Category: Tests
    - Problem: f12eaa871 adapted the account toggle and the Inbox link in test 3, but test 1 still asserts `tree.getByRole('link', { name: folder, exact: true })` for Inbox, Archive, Spam and Projects. With this task a folder row with unread mail is named "Inbox, 2 unread" (aria-label), so the exact match fails whenever the first sync has already delivered the seeded (unread) messages before line 110. Because the store now reloads on every MAIL_FOLDER event, the tree picks up those counts within about 300 ms of the sync, so the failure is likely, not only theoretical. (Sent/Drafts/Trash never get a suffix, so line 335 `name: 'Sent', exact: true` is fine; `name: 'All inboxes'` at line 116 is a substring match and also fine.)
    - Why it matters: The phase 5 demo e2e is not part of `.taskcheck`, so the breakage would only surface when the e2e suite runs; this is the same class of stale selector the second commit set out to fix.
    - Suggested fix: Use `unreadName(folder)` for that loop as well, and run the phase 5 demo and mail-list e2e specs against the real stack to confirm.

## P2 Medium

None.

## P3 Low

- [ ] **CR-3 | Unrelated formatting change and duplicated escape regex**
    - File: `web/src/app/features/mail/list/mail-next-action.ts:38`, `web/e2e/mail-list/list.spec.ts:71`
    - Category: Quality
    - Problem: The implementation commit re-wraps one `$localize` line in a file unrelated to unread counts (formatter output only). In f12eaa871 the regex-escape-plus-suffix logic is written inline in `list.spec.ts` and again as `unreadName` in `demo.spec.ts`.
    - Why it matters: Diff noise; two copies of the same locator rule to keep in sync if the label format changes.
    - Suggested fix: Keep the re-wrap if the formatter requires it; consider moving `unreadName` to a shared e2e support helper.

## Notes on verified behaviour

- Badge rules: `folderUnread` returns 0 for non-selectable folders and SENT/DRAFTS/TRASH roles and clamps missing/negative counts; `unreadBadge` hides 0 and caps at "999+". Bold via `.unread .name`. Matches criterion 1.
- Account header uses its Inbox count (by role, falling back to path INBOX), rendered inside the toggle button so it shows while collapsed; "All inboxes" uses the sum. Matches criterion 2.
- Refresh: MAIL_ACCOUNT and MAIL_FOLDER events and resync are merged and debounced (REFRESH_DEBOUNCE_MS) into one `load()`; `load()` already guards against out-of-order responses with a sequence number, and a failed reload keeps the previous tree and shows the error. Matches criterion 3 together with the server events.
- Accessibility: badge is `aria-hidden`, the row/button gets a localised aria-label with the exact count (de translation added; unit `mail.unified` moved from template i18n to `$localize` with unchanged source text). Badge colours use the Material primary/on-primary pair, which follows the theme. Matches criterion 4 (no visual dark-theme check performed by this review).
- Styles split into `mail-unread-badge.scss` to respect the per-file style budget; the `a.row` flex override is more specific than the existing `.row` block, so the ellipsis moves to `.name` correctly.
- The e2e regex in f12eaa871 escapes the address correctly and anchors both ends, so the "New folder in ..." button is still excluded.
- `npx ng test --watch=false --include 'src/app/features/mail/**/*.spec.ts'` -> 20 files, 949 tests passed (run on the working tree, which includes the uncommitted spec additions mentioned in CR-1). E2e specs were not run by this review.

## Review conclusion

Material issues found; fix before completing the task.
