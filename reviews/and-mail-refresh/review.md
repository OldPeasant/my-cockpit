# Code Review

Date: 2026-11-29

Task: and-mail-refresh - Android mail: pull-to-refresh and automatic check of stale folders

Scope: round 2 review of the final code, `git diff 4c9d4943656c1cb26aa77b1d1e58e82bbada6f15..684217892` (task commits 0dfbc3843..684217892), production code and tests under `android/`. Includes verification of the fixes for round 1 findings CR-1 (P2) and CR-2 (P3) described in reviews/and-mail-refresh/fixes.md. Reviewed by reading only; Gradle was not run on request (a test-writer uses the build directory in parallel).

Requirements:
- tasks/and-mail-refresh.md (acceptance criteria and the two recorded assumptions: silent automatic check once per non-change-event load; raw server errorCode, 202 ends the indicator without a reload)
- api/openapi.yaml: `POST /api/v1/mail/folders/{id}/sync`, `POST /api/v1/mail/inboxes/sync`
- SPEC.md, docs/ARCHITECTURE.md, AGENTS.md project notes
- reviews/and-mail-refresh/review.md (round 1) and reviews/and-mail-refresh/fixes.md

Git range:
- Branch: main
- HEAD: 684217892046784a8b2c566787eace116fe30d6a
- Base/start: 4c9d4943656c1cb26aa77b1d1e58e82bbada6f15
- Commits reviewed: 6 (0dfbc3843, de5b0fa20, eb663f526, 3c0c6eb4e, acbd77966, 684217892)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Verification of the round 1 fixes

- CR-1 (sync of the previous mailbox suppressed the stale check and kept the indicator): fixed. `select()` with a different mailbox now cancels `syncJob`, clears `syncMailbox` and sets `refreshing = false` (`MailListViewModel.kt:380-387`). `checkStaleOnOpen` skips only when an active sync is for the same mailbox (`:297`). The generation counter `syncCount` makes the `finally` of a cancelled manual sync leave the indicator of a newer one alone (`:334-336`). The only other writer of `state.mailbox` is `select()`, so a running sync cannot target a different mailbox than the one shown; an automatic check therefore can never replace a manual sync of another mailbox (which would have left `refreshing` stuck). Covered by StaleCheckRaceTest: stale folder opened during a background check or a pull of the previous folder, no carried-over indicator, cancelled refresh not ending the newer one, Retry during a pull starting no second check.
- CR-2 (post-sync reload cancelled a running manual load and left the loading bar on): fixed. `reloadAfterSync` (`:349-356`) starts a quiet load when nothing runs, sets `reloadPending` and joins a running quiet load (the `followMailChanges` pattern), and replaces a running manual load by a manual load with the same message. The fixer's deviation (replace instead of join for a running manual load) is acceptable: the replacing load has the same purpose and message as the replaced one, sets `loading = true` itself and ends it on Ok, Offline and Failed, so every path ends the loading bar; the replaced load never emitted its opening, so the number of stale-check openings is unchanged. The cost is one repeated first-page request in a narrow timing window. Covered by `a manual reload running when a refresh finishes still ends its loading bar` and `a change-event reload running when a refresh finishes is kept and loads once more`.

## Acceptance criteria (verified by reading)

1. Pull-to-refresh: `PullToRefreshBox` with `isRefreshing = state.refreshing` calls `pullRefresh`, which syncs the shown folder (`syncFolder`) or All inboxes (`syncInboxes`), then reloads the first page before the indicator ends; 202 (or pending accounts) ends the indicator without a reload and the change event reloads. TalkBack custom action "Refresh" on the box; the empty state is a scrollable `LazyColumn` so the gesture works there too. Endpoints and DTOs match api/openapi.yaml.
2. Stale check: openings are emitted only by non-quiet loads that loaded the shown mailbox; each is checked once, not during search, with `STALE_AFTER` 60 s and unknown `lastSyncedAt` counted as stale; for All inboxes any account's Inbox decides. Matches the recorded assumption (once per non-change-event load, silent).
3. Failures: Offline gives the existing `OFFLINE` message, other failures `FAILED`, 502/503 per account `SYNC_FAILED` with the errorCode and, for All inboxes, the account label; the list is not cleared and is reloaded only when at least one account was checked successfully.
4. `MailFolderDto.lastSyncedAt` is optional; absent or unparsable values map to `null` (stale). The generated `MailFolderResponse` mapping carries it too.
5. Tests: MailSyncRepositoryTest (per mailbox type, 200/202/502/503/other, offline), MailSyncModelsTest (`lastSyncedAt`, staleness), MailListRefreshViewModelTest (indicator, reload after success, 202, automatic check, errors), MailListRefreshScreenTest (Compose: indicator, accessibility action, failure texts, offline), StaleCheckRaceTest (races). Whether `./gradlew ktlintCheck testDebugUnitTest lintDebug` passes was not run by this review (Gradle excluded on request); the parent must record that run as evidence.

## Notes (checked, no finding)

- Strings added in both `values` and `values-de`; no logging of mail content; no secrets.
- A folder whose account data could not be loaded (`state.folder == null`) is not checked automatically; this is documented in `isStale` and tested, and the next load retries it.
- Commit 684217892 is labelled partial (interrupted test-writer session). This review read the test names of all new test classes and the race tests in full, but did not compile them; only a Gradle run proves they compile and pass.

## Review conclusion

No material issues found.
