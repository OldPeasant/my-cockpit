# Fix Report

Date: 2026-11-29

Task: and-mail-refresh - Android mail: pull-to-refresh and automatic check of stale folders

Scope: current task; findings CR-1 (P2) and CR-2 (P3) of reviews/and-mail-refresh/review.md, identical to TW-1 and TW-2 of reviews/and-mail-refresh/tests.md

## Fixed findings

### CR-1 / TW-1 - A sync still running for the previous mailbox suppresses the stale check of the newly opened one and keeps its refresh indicator

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt`

Problem:
`checkStaleOnOpen` skipped any opening while some sync was active, whatever mailbox it checked; `select()` neither
cancelled the running sync nor ended `refreshing`, so the newly opened mailbox was never checked, showed the previous
mailbox's refresh indicator, and `pullRefresh()` was refused there.

Fix:
- The view model remembers the mailbox of the running sync (`syncMailbox`). `checkStaleOnOpen` skips only when a sync
  of the same mailbox is active; otherwise `sync()` cancels the other one and starts the check.
- `select()` with a different mailbox cancels the running sync and ends `refreshing`.
- Each sync takes a generation number (`syncCount`); the `finally` of a manual sync ends `refreshing` only when it is
  still the newest sync, so a cancelled sync whose `finally` runs late cannot end the indicator of a newer
  pull-to-refresh.

Validation:
- `./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' lintDebug` - Pass
  (StaleCheckRaceTest: the 3 CR-1 tests pass)

### CR-2 / TW-2 - The reload after a finished sync cancels a running non-quiet load, which can leave the loading bar on

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt`

Problem:
After a finished sync, `sync()` called `load(mailbox, quiet = true)`, which cancelled any running first-page load. A
cancelled manual load had set `loading = true`, and the quiet replacement leaves `loading` untouched on Offline/Failed,
so the loading bar stayed on with no message.

Fix:
New `reloadAfterSync(mailbox)`, used by `sync()`, which always joins the resulting first-page job:
- no first-page load running: quiet load, as before;
- a quiet load running (change event): it is not cancelled; `reloadPending = true` makes it load once more when done,
  the same pattern as `followMailChanges` (as suggested by the reviewer and the parent);
- a manual load running (Retry, resume reload): it is replaced by a manual load with the same message, so the loading
  bar ends with this reload whatever it finds (Ok, Offline or Failed).
`load()` records whether the running first-page job is quiet and its message (`firstPageQuiet`, `firstPageMessage`).

Deviation from the suggested fix: the parent asked to join any running first-page load. For a running manual load that
makes the test `a manual reload running when a refresh finishes still ends its loading bar` hang (its manual load
never answers, modelling a slow request), leaving both `loading` and `refreshing` on, and the instructions forbid
weakening that test. Replacing a running manual load by a manual one resolves the underlying defect (every path ends
the loading bar), keeps the test intact, and also keeps a slow manual load from holding the pull-to-refresh indicator.
For quiet loads the suggested join is used unchanged. The parent may want to have the reviewer confirm this choice.

Validation:
- `./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' lintDebug` - Pass
  (StaleCheckRaceTest: the CR-2 test passes)

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' lintDebug`
  - BUILD SUCCESSFUL; 50 test classes of the mail.list package, 0 failures, 0 errors; StaleCheckRaceTest 4 of 4 pass.
  A rerun of the same command without ktlintFormat was BUILD SUCCESSFUL too (ktlintFormat changed nothing).

Full test suite:
- Not run by the fixer (full `testDebugUnitTest` takes long and the parent runs `.taskcheck` next).

Lint/type-check/build:
- `ktlintCheck` Pass, `lintDebug` Pass, compile Pass (same command).

`.taskcheck`:
- Not run (left to the parent worker, as it runs the whole project check).

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
