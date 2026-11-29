# Code Review

Date: 2026-11-29

Task: web-mail-refresh - Web mail: Refresh button and automatic check of stale folders

Scope: `git diff 731fa62e9..1532e951a -- web` (task commits df5286949, 1532e951a)

Requirements:
- tasks/web-mail-refresh.md acceptance criteria
- SPEC.md 7.2 (sync model, IDLE on INBOX), 7.3
- api/openapi.yaml: POST /api/v1/mail/folders/{id}/sync, POST /api/v1/mail/inboxes/sync, MailInboxesSyncResponse, MailInboxSyncFailure
- docs/ARCHITECTURE.md, AGENTS.md project notes (feature folders, i18n, lint)

Git range:
- Branch: main (local, task in progress)
- HEAD: 1532e951a
- Base/start: 731fa62e9a9c1c4fc64879978eff5a91b381a730
- Commits reviewed: 2

Summary: 0 P0, 1 P1, 1 P2, 3 P3

Files read in full: mail-list-sync.ts, mail-list-page.ts, mail-list-page.html, mail-list-store.ts,
mail-folders-store.ts, the changed part of mail.service.ts, api.ts (`invoke$Response`), api-error.ts,
mail-list-refresh.scss, the new trans-units in messages.xlf and messages.de.xlf. The working tree
has an uncommitted change to mail-list-page.spec.ts from the parallel test-writer; tests were not
part of this review.

What is correct: the Refresh button has an accessible name and title from the i18n unit
`mail.refresh`, spins and is disabled while a check runs, and double clicks are guarded. The folder
endpoint is called for a folder and the all-Inboxes endpoint for "All inboxes". A 200 reloads through
`MailListStore.refresh()`, which keeps cursor and selection on items still present; the DOM rows are
tracked by id, so the scroll position stays. A 202 leaves the list as it is and relies on the
existing MAIL_FOLDER event subscription, as the criterion asks. A result for a list that is no longer
shown does not reload the new list (scope guard on line 39). The automatic check waits for the folder
tree, treats a missing or unparsable `lastSyncedAt` as stale, uses the 60 s threshold, runs once per
opened list (re-armed when the list changes), is skipped while a search is shown, and does not block
the cached list. Errors use `NotificationService.error` with the Problem Details `detail` or title,
and "All inboxes" failures name each account by address with the server's `detail`. The effect writes
signals only inside `untracked`, which Angular 22 allows. The four new i18n units exist in both
messages.xlf and messages.de.xlf with matching ids and placeholder.

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Switching lists while a check runs swallows the new list's automatic check**
    - File: `web/src/app/features/mail/list/mail-list-sync.ts:32` (with lines 66-68)
    - Category: Correctness
    - Problem: `checkIfStale` marks the new list as checked (`this.autoChecked = key`, line 66) and
      then calls `refresh(folderId)`, which returns immediately when any check is running (line 32).
      Sequence: open "All inboxes" (or a folder) that is stale, its check starts (the server may wait
      up to 15 s); click another stale folder in the tree before the check answers. The second
      folder's check is never started, and because `autoChecked` already equals its key it is not
      retried when the first check ends. Meanwhile the Refresh button of the newly shown folder
      spins and is disabled for the old list's check, and a failure of the old check shows its error
      notification on the new list without saying which folder it was about.
    - Why it matters: acceptance criterion 2 ("Opening a folder ... whose lastSyncedAt is older than
      60 s ... starts the same check in the background once") is not met in a normal navigation
      flow; the user sees a stale folder with no check and a busy Refresh button that is unrelated to
      it. This is exactly the folder-switch race the task is exposed to.
    - Suggested fix: only mark the list as auto-checked when its check actually starts, or remember a
      pending list and start its check in the `finally` of the running one when it is still the
      shown list. Tie `running` (or a separate "running for key" signal) to the list it belongs to so
      the button state reflects the shown list. Add a test: stale A opened, check pending, switch to
      stale B, resolve A, expect a sync call for B.

## P2 Medium

- [ ] **CR-2 | Refresh does not reload a list that failed to load or is still loading**
    - File: `web/src/app/features/mail/list/mail-list-sync.ts:39`
    - Category: Correctness
    - Problem: after a successful check, `refresh` calls `MailListStore.refresh()`, which returns
      without doing anything when `items()` is null (`mail-list-store.ts:401`), i.e. while the
      first page loads or after it failed (`loadError` shown). Pressing Refresh on the "The messages
      could not be loaded" screen therefore spins, checks the folder on the server, and leaves the
      error screen as it is; only "Try again" recovers. The same applies to the automatic check
      when its 200 arrives before the first page did and the list request was answered from the
      cache before the sync finished (the folder event only follows when content changed).
    - Why it matters: criterion 1 says the check is followed by a reload of the list; a Refresh
      button that cannot recover the error state is a resilience gap users will hit when the
      server was briefly unreachable.
    - Suggested fix: when `store.items()` is null or `store.loadError()` is set (and no search is
      shown), call `store.reload()` instead of `store.refresh()`; for the still-loading case a
      reload after the running load (or ignoring it, if accepted) should be a deliberate choice.

## P3 Low

- [ ] **CR-3 | Refresh is enabled while a search is shown but does nothing visible to the results**
    - File: `web/src/app/features/mail/list/mail-list-page.html:46`
    - Category: Correctness
    - Problem: the button stays active with search results shown; it syncs the folder, but
      `MailListStore.refresh()` returns early for a search scope (`mail-list-store.ts:401`), so the
      results are not re-run. The spinner turns and nothing changes.
    - Why it matters: confusing behaviour; the criteria exclude the automatic check during a search
      but say nothing about the manual one, so the current behaviour is an unrecorded decision.
    - Suggested fix: either disable the button while `search()` is set, or re-run the search after
      the check; record the choice with `tasks.py assume`.

- [ ] **CR-4 | Keyboard focus is lost when the button disables itself; spin ignores reduced motion**
    - File: `web/src/app/features/mail/list/mail-list-page.html:51`, `web/src/app/features/mail/list/mail-list-refresh.scss:9`
    - Category: Quality
    - Problem: `[disabled]="sync.running()"` disables the focused button right after Enter or Space,
      so the browser drops focus to the document body and a keyboard or screen reader user loses
      their place in the toolbar. Under `prefers-reduced-motion: reduce` the icon still rotates
      continuously (only slower).
    - Why it matters: accessibility of a new control; small but concrete.
    - Suggested fix: keep the button focusable while busy (Material `disabledInteractive`, or
      `aria-disabled` plus the existing `running()` guard in `refresh`), and stop the animation
      (`animation: none`) under reduced motion, relying on `aria-busy`/disabled state instead.

- [ ] **CR-5 | "All inboxes" automatic check also re-checks fresh (IDLE) Inboxes**
    - File: `web/src/app/features/mail/list/mail-list-sync.ts:64-68`
    - Category: Correctness
    - Problem: when any one account's Inbox is older than 60 s, `syncInboxes()` checks the Inbox of
      every account, including ones synced seconds ago via IDLE. Criterion 2 says the Inbox is
      "included only if older than that threshold too"; the code applies the threshold only to
      decide whether to start, not to which Inboxes are included.
    - Why it matters: extra IMAP round trips on each opening of "All inboxes" for multi-account
      users; arguably a criterion deviation, depending on reading.
    - Suggested fix: either call the folder endpoint for the stale Inboxes only, or keep the
      single all-Inboxes call and record the interpretation with `tasks.py assume`.

## Review conclusion

Material issues found; fix before completing the task.
