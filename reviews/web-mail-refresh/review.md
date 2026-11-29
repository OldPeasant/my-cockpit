# Code Review

Date: 2026-11-29

Task: web-mail-refresh - Web mail: Refresh button and automatic check of stale folders

Scope: round 2, `git diff 731fa62e9..1e010c012 -- web` (full task diff), with focus on the fix commit
1e010c012. The current HEAD 425154cf9 is the same work rebased; `git diff 1e010c012 HEAD -- web/src/app/features/mail`
is empty, so the findings apply to HEAD unchanged.

Requirements:
- tasks/web-mail-refresh.md acceptance criteria and its three recorded assumptions
- SPEC.md 7.2 (sync model, IDLE on INBOX)
- api/openapi.yaml: POST /api/v1/mail/folders/{id}/sync, POST /api/v1/mail/inboxes/sync
- docs/ARCHITECTURE.md, AGENTS.md project notes (feature folders, i18n, lint, accessibility of controls)
- reviews/web-mail-refresh/fixes.md (fixer round 1)

Git range:
- Branch: main (local, task in progress)
- HEAD: 425154cf9 (reviewed code identical to 1e010c012)
- Base/start: 731fa62e9a9c1c4fc64879978eff5a91b381a730
- Commits reviewed: 5 task commits (b54b08976, 53a3e8b91, 61d31713c, 812f03b7d, 1e010c012); the
  report-only and assume commits contain no code

Summary: 0 P0, 0 P1, 0 P2, 1 P3

Files read in full: mail-list-sync.ts, mail-list-refresh.scss; the changed parts of
mail-list-page.ts/.html, mail.service.ts, mail-folders-store.ts; MailListStore `load`, `reload`,
`refresh`, `scope`, `items`, `loadError`; the Material button source in node_modules
(`_icon-button-chunk.mjs`: `aria-disabled` input, `_getAriaDisabled`, `_getDisabledAttribute`).
Tests were not reviewed in depth in this round (a separate helper re-checks them); no tests were run
here to avoid clashing with that helper.

## Round-1 findings: resolution

- CR-1 (P1, automatic check swallowed when switching lists): resolved. `checkIfStale` now stores the
  shown stale list as `pending` when another check runs, and `refresh` starts it in `finally` after
  `running` is reset (mail-list-sync.ts:59-65, 91). The pending check is dropped, and `autoChecked`
  re-armed, when the user opens a different list or shows a search (lines 76-80), so a pending check
  can only start for the list still shown. Reopening the list whose own check runs starts no second
  check (`runningFor`, line 90). A result for a list no longer shown neither reloads nor notifies
  (lines 49, 53), matching the recorded assumption. Walked through: A running, open B (pending B),
  back to A (pending dropped, no duplicate), to B again (pending B again); A running, search on B
  then clear (re-decided); all behave as intended. `running()` is read untracked in the effect path,
  so the effect does not re-run on check start or end.
- CR-2 (P2, Refresh did not recover a failed or loading list): resolved. `reloadList` calls
  `store.reload()` when `items()` is null or `loadError()` is set, otherwise `store.refresh()`
  (lines 101-105). Neither store method rejects, so the catch block cannot misreport a reload
  failure as a check failure. Restarting a first page that is still loading is a deliberate, harmless
  choice (the store's `loadSeq` drops the older page).
- CR-3 (P3, Refresh active during search): resolved by disabling it (`[disabled]="search() !== null"`
  plus a guard in the page's `refresh()`); recorded as an assumption. A natively disabled button
  during search does not cause the focus-loss problem of CR-4, because the user is in the search box
  when the search starts.
- CR-4 (P3, focus loss and reduced motion): resolved. While a check runs the button keeps no native
  `disabled` attribute and gets `aria-disabled="true"` through Material's `aria-disabled` input, which
  `_getAriaDisabled()` returns ahead of its own logic, so the host binding does not override it;
  clicks are ignored by the guards in the page and in `MailListSync.refresh`. The button therefore
  keeps keyboard focus. Under `prefers-reduced-motion: reduce` the rotation is now `animation: none`
  with a dimmed icon; `aria-busy` still conveys the state.
- CR-5 (P3, all-Inboxes check also checks fresh Inboxes): accepted as recorded assumption (the
  endpoint syncs all Inboxes in one call); no code change needed.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-6 | Busy state and click guard are global, not tied to the shown list**
    - File: `web/src/app/features/mail/list/mail-list-sync.ts:26` (with `:42`), `web/src/app/features/mail/list/mail-list-page.html:50-52`, `web/src/app/features/mail/list/mail-list-page.ts:326`
    - Category: Correctness
    - Problem: `running` is one signal for whatever list the running check belongs to. When the user
      leaves list A while its check runs (the all-Inboxes call can take several seconds) and opens a
      fresh list B, the Refresh button on B spins and is `aria-disabled` for A's check, and a
      Refresh click on B is ignored without being queued (`refresh` returns on `running()`). When A
      ends, its result is dropped (by design) and B is never checked although the user asked for it.
      A stale B is handled correctly through `pending`; only the manual click on B is lost.
    - Why it matters: a small, transient confusion (spinner unrelated to the shown folder, a
      swallowed click); the user can press Refresh again once the spinner stops. Not a criterion
      violation.
    - Suggested fix: derive the button state from `runningFor === shown list` (a signal), or let a
      manual Refresh while another list's check runs set `pending` for the shown list, as the
      automatic check already does. Optional; acceptable to leave as is.

## Review conclusion

No material issues found. All round-1 findings are resolved or covered by recorded assumptions;
the one new finding is P3 and optional.
