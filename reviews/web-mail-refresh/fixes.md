# Fix Report

Date: 2026-11-29

Task: web-mail-refresh - Web mail: Refresh button and automatic check of stale folders

Scope: current task; findings CR-1 to CR-5 in `reviews/web-mail-refresh/review.md` and TW-1 in
`reviews/web-mail-refresh/tests.md`, all in `web/src/app/features/mail/list/`.

## Fixed findings

### CR-1 / TW-1 (P1) - Switching lists while a check runs swallowed the new list's automatic check

Files changed:
- `web/src/app/features/mail/list/mail-list-sync.ts`
- `web/src/app/features/mail/list/mail-list-page.spec.ts` (tests added; the TW-1 test is unchanged)
- `web/src/app/features/mail/list/mail-list-sync.spec.ts` (tests added)

Problem:
`checkIfStale` marked the new list as checked and then called `refresh`, which returned at once
because the previous list's check was still running. The new list was never checked, and a failure
of the old check was reported while the new list was shown.

Fix:
When a stale list is opened while a check runs, `MailListSync` now remembers it as the pending
check and starts it in the `finally` of the running check. The pending check is dropped when the
user opens another list or shows a search (the list is then decided again once it is shown without
a search). Reopening the list whose own check is still running starts no second check. A finished
check whose list is no longer shown (store scope changed) neither reloads nor reports failures or
errors, since the notification would have no context (parent-approved assumption; the parent
records it with `tasks.py assume`).

Validation:
- `npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'` (from `web/`) - Pass,
  including "checks a stale folder opened while the check of the previous one still runs" and the
  new tests "does not report the failure of a check for a list no longer shown", "drops the waiting
  check of a list left before the running check ended" (page) and "a stale list opened while another
  check runs is checked when that one ends", "drops the waiting check when a search is shown, and
  decides again once it ends", "does not check a list again that is reopened while its own check
  runs", "reports no failure of a check for a list no longer shown" (sync)

### CR-2 (P2) - Refresh did not reload a list that failed to load or had not loaded yet

Files changed:
- `web/src/app/features/mail/list/mail-list-sync.ts`
- `web/src/app/features/mail/list/mail-list-page.spec.ts`, `web/src/app/features/mail/list/mail-list-sync.spec.ts` (tests added)

Problem:
After a finished check, `MailListStore.refresh()` returns without doing anything when `items()` is
null, so Refresh on the "could not be loaded" screen left the error as it was.

Fix:
After a finished check on the shown list (no search shown), `MailListSync` calls `store.reload()`
when `items()` is null or `loadError()` is set, otherwise `store.refresh()` as before. While the
first page still loads, this deliberately restarts the load, so the list shows the checked state.

Validation:
- Page test "loads a list that could not be loaded anew after the check"; sync tests "loads the list
  anew after the check when it has not loaded yet / could not be loaded / shows an error after a
  later failure" and "does not reload a search shown when the check ends" - Pass

### CR-3 (P3) - Refresh was enabled while a search was shown

Files changed:
- `web/src/app/features/mail/list/mail-list-page.html`
- `web/src/app/features/mail/list/mail-list-page.ts`
- `web/src/app/features/mail/list/mail-list-page.spec.ts` (test added)

Problem:
With search results shown the button synced the folder, but the results were not re-run.

Fix:
The button is disabled (native `disabled`, also `aria-disabled`) while a search is shown, and the
page's `refresh()` returns early then. The parent records the choice with `tasks.py assume`.

Validation:
- Page test "is disabled while a search is shown, and enabled again once it is cleared" - Pass

### CR-4 (P3) - Keyboard focus lost while busy; rotation ignored reduced motion

Files changed:
- `web/src/app/features/mail/list/mail-list-page.html`
- `web/src/app/features/mail/list/mail-list-page.ts`
- `web/src/app/features/mail/list/mail-list-refresh.scss`
- `web/src/app/features/mail/list/mail-list-page.spec.ts` (assertions adjusted, test added)

Problem:
`[disabled]="sync.running()"` disabled the focused button right after activation, so focus fell to
the document body. Under `prefers-reduced-motion: reduce` the icon still rotated (slower).

Fix:
While a check runs the button is no longer natively disabled: it gets `aria-disabled="true"` through
the Material button's `aria-disabled` input (a plain `attr.aria-disabled` binding is overridden by
the Material host binding), keeps `aria-busy`, and clicks are ignored (`refresh()` in the page and
in `MailListSync` both return early while running). The busy button shows a default cursor. Under
reduced motion the rotation is stopped (`animation: none`) and the icon is dimmed instead.
The existing page tests that asserted the native `disabled` state while running now assert
`aria-disabled="true"` and that `disabled` stays false (helper `busy()`); this follows the changed
required behaviour, not a weakening.

Validation:
- Page tests "is busy (aria-disabled, still focusable) and spinning while the check runs, and enabled
  again after it" and "keeps the keyboard focus on the button while the check runs" - Pass

## Not fixed

### CR-5 (P3) - "All inboxes" automatic check also re-checks fresh (IDLE) Inboxes

Status:
Invalid (no code change)

Reason:
The all-Inboxes endpoint (`POST /api/v1/mail/inboxes/sync`) syncs the Inboxes of all accounts at
once; the single call is kept and the interpretation is already recorded as an assumption in
`tasks/web-mail-refresh.md` (the check starts only if at least one Inbox is stale, and then a fresh
Inbox is checked too).

## Validation summary

Focused tests:
- `npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'` (from `web/`) - Pass:
  10 files, 601 tests passed

Full test suite:
- `npm run test:ci` (from `web/`) - Pass: 203 files, 5243 tests passed

Lint/type-check/build:
- `npx ng lint --max-warnings=0` - Pass ("All files pass linting.")
- `npx prettier --check src/app/features/mail/list` - Pass
- `npm run check` (from `web/`; api:check, lint, e2e:typecheck, test:ci, ng build) - ran to the end
  of the build; only the existing bundle budget warnings (initial bundle, calendar-view.scss), none
  from this task

`.taskcheck`:
- Not run: `sh scripts/check.sh` runs Gradle, which the parent told this fixer not to run.

Remaining unresolved findings:
0 (CR-5 needs no code change, see above)

## Final status

All validated findings fixed and validation passed.
