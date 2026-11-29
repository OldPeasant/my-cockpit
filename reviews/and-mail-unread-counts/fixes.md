# Fix Report

Date: 2026-11-29

Task: and-mail-unread-counts - Android mail: unread counts in the mailbox picker

Scope: current task

## Fixed findings

### CR-1 / TW-1 - Top-bar mailbox button announces the unread count twice

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailboxPickerUnreadTest.kt`

Problem:
The top-bar mailbox TextButton has the description "Choose mailbox: Inbox, 3 unread" and the UnreadBadge
inside it also set "Inbox, 3 unread", so the merged node read the count twice (TalkBack and the
MailboxPickerUnreadTest assertion on the button's single description).

Fix:
`UnreadBadge` now takes a nullable `description`; when null it only sets the test tag. The top-bar button
passes null for its badge (tag `UNREAD_SHOWN`), so the button's merged description is just
"Choose mailbox: Inbox, 3 unread". Picker rows and account headers still pass their descriptions and are
unchanged.

Test change (justified): three tests asserted that the top-bar badge itself carried "Inbox, 3 unread" /
"All inboxes, 5 unread" / "Inbox, 1 unread", which is exactly the duplicate the finding removes. They now
use a helper `assertShownBadge` that checks the badge exists with no description of its own and that the
button's description is "Choose mailbox: ..." with the expected count. The coverage of the count (including
the live update and the All-inboxes sum) is kept; no assertion was dropped.

Validation:
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*'` - Pass (before the test update: 3 failures on the old badge-description assertions; after: all pass, including "the top-bar button shows the count of the shown folder")

## Not fixed

None.

## Validation summary

Focused tests:
- `./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*'` - Pass

Full test suite:
- Not run (parent worker runs `.taskcheck`)

Lint/type-check/build:
- ktlintCheck - Pass

`.taskcheck`:
- Not run (time budget; left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
