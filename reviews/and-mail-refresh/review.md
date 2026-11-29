# Code Review

Date: 2026-11-29

Task: and-mail-refresh - Android mail: pull-to-refresh and automatic check of stale folders

Scope: production code of the task commits, `git diff ab0373fc9..HEAD -- android` (tests excluded on request: a test-writer is adjusting them concurrently). Reviewed by reading only; Gradle was not run on request (a parallel helper uses the build directory).

Requirements:
- tasks/and-mail-refresh.md (acceptance criteria and the recorded assumption about the silent automatic check)
- api/openapi.yaml: `POST /api/v1/mail/folders/{id}/sync`, `POST /api/v1/mail/inboxes/sync`, schemas `MailInboxesSyncResponse`, `MailInboxSyncFailure`
- SPEC.md, docs/ARCHITECTURE.md, AGENTS.md project notes

Git range:
- Branch: main
- HEAD: 69cad8abf8c5f0b11be06ec178e61460b9e463b4
- Base/start: ab0373fc9393ad849ee6d0ba63cc7e9a2473bd43
- Commits reviewed: 2 code commits (7bf8b204c pull-to-refresh and stale-folder check, 69cad8abf compile fix and format); the other commits in the range touch only task state

Summary: 0 P0, 0 P1, 1 P2, 1 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | A sync still running for the previous mailbox suppresses the stale check of the newly opened one and keeps its refresh indicator**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt:285` (also 268 and 351)
    - Category: Correctness
    - Problem: `checkStaleOnOpen` marks the opening as checked (`checkedOpening = count`) and then returns when `syncJob?.isActive == true`, without looking at which mailbox that sync is for. `select()` does not cancel `syncJob`. The server may hold a sync request for up to 15 s, so: open stale folder A (automatic check starts), switch to folder B within that time; B's opening is consumed while A's sync is active, and B is never checked, even though its cache is stale. The same holds after a pull-to-refresh in A: in addition, `refreshing` stays `true` until A's request ends, so B shows the refresh indicator for A's check and `pullRefresh()` on B is ignored (`current.refreshing` guard at line 268).
    - Why it matters: acceptance criterion 2 says opening a stale mailbox starts the check once; switching folders quickly is normal navigation, and the missed check is never retried for that opening. The carried-over indicator and the blocked pull on B are visible glitches.
    - Suggested fix: remember the mailbox of the running sync; in `checkStaleOnOpen` skip only when the running sync is for the same mailbox, otherwise cancel it and start the new one. Cancel (or detach the indicator from) a running sync when `select()` changes the mailbox, so `refreshing` ends with the switch. Add a unit test for "switch mailbox while a sync is running".

## P3 Low

- [ ] **CR-2 | The reload after a finished sync cancels a running non-quiet load, which can leave the loading bar on**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt:303`
    - Category: Correctness
    - Problem: after a finished sync, `sync()` calls `load(mailbox, quiet = true)`, which cancels `firstPageJob` unconditionally (line 863). If a non-quiet load of the same mailbox is running at that moment (for example the `LifecycleResumeEffect` refresh after returning to the app during a pull, or Retry), that load has already set `loading = true`; the quiet replacement leaves `loading` untouched on `Offline`/`Failed` (lines 910-913), so the linear progress indicator stays on with no message until the next load. `followMailChanges` avoids this by setting `reloadPending` when `firstPageJob` is active; `sync()` does not follow that pattern.
    - Why it matters: narrow timing window, but the result is a permanent loading bar with no error, which the review checklist names as a defect (every path must end loading).
    - Suggested fix: reuse the `followMailChanges` approach: if `firstPageJob` is active, set `reloadPending = true` and join it instead of cancelling it; otherwise start the quiet load.

## Notes (verified, no finding)

- Endpoints, methods and DTOs match api/openapi.yaml: folder sync 200/202 with `MailFolderResponse`, 502/503 Problem Details with `errorCode`; inboxes sync with `items`, `failures`, `pending`. Unknown fields such as `detail` are ignored by the existing JSON configuration.
- `lastSyncedAt` is optional in `MailFolderDto`; absent or unparsable values become `null` and count as stale (criterion 4).
- Failures in the manual path show `OFFLINE`, `FAILED`, or the new `SYNC_FAILED` line with per-account reasons for "All inboxes"; the cached list is not cleared (criterion 3). The automatic check is silent, as the recorded assumption says.
- The automatic check is not started while a search is shown, and quiet reloads (change events, post-sync reloads) do not emit openings, so there is no sync/reload loop.
- The TalkBack custom action "Refresh" on the `PullToRefreshBox` calls the same `pullRefresh`, and the empty state is scrollable so the gesture works there too (criterion 1). Both string files have the new keys.
- Retrofit buffers error bodies, so reading the Problem Details body in `problemCode` does no network I/O on the caller's thread.

## Review conclusion

Material issues found; fix before completing the task.
