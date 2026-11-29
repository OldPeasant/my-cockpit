# Upstream bug report: Angus Mail NPE on untagged VANISHED with several UIDs

Text for a human to file at https://github.com/eclipse-ee4j/angus-mail/issues.

## Title

IMAPFolder: NullPointerException in handleResponse for an untagged `VANISHED` with two or more UIDs (QRESYNC)

## Affected versions

Angus Mail 2.0.5 (seen in production); the same code is still in 2.1.0-M1. JavaMail 1.6.x has the same code.

## Description

Once QRESYNC is enabled on a connection (RFC 7162), the server reports expunges as `* VANISHED <uid-set>`
instead of `* n EXPUNGE`. `IMAPFolder.handleResponse` builds the vanished messages with
`createMessagesForUIDs(long[] uids)`, which increments the index twice per iteration:

```java
for (int i = 0; i < uids.length; i++) {
    IMAPMessage m = ...;          // from uidTable, or a new expunged message
    msgs[i++] = m;                // off-by-one: i is also incremented by the for loop
}
```

Every second slot of the array stays `null`, and the following loop in `handleResponse` fails:

```
java.lang.NullPointerException: Cannot invoke "jakarta.mail.Message.getMessageNumber()" because "m" is null
  at org.eclipse.angus.mail.imap.IMAPFolder.handleResponse(IMAPFolder.java:3608)
  at org.eclipse.angus.mail.iap.Protocol.notifyResponseHandlers(Protocol.java:253)
  at org.eclipse.angus.mail.imap.protocol.IMAPProtocol.moveuid(IMAPProtocol.java:2326)
  at org.eclipse.angus.mail.imap.IMAPFolder.moveUIDMessages(IMAPFolder.java:2098)
```

A `VANISHED` with a single UID works, because slot 0 is filled. The exception is thrown after the server has
already run the command (e.g. `MOVE` of several messages), so the caller can't tell whether the command was applied.

Fix: `msgs[i] = m;`.

## Minimal reproduction

1. Open a folder with QRESYNC: `folder.open(Folder.READ_WRITE, new ResyncData(uidValidity, modSeq))` on a server
   that advertises `QRESYNC MOVE UIDPLUS` (this sends `ENABLE QRESYNC`).
2. `folder.moveUIDMessages(folder.getMessagesByUID(1, 3), store.getFolder("Trash"))`.
3. The server answers `* VANISHED 1:3` and `A5 OK [COPYUID 7 1:3 11:13] done` (allowed by RFC 6851 and RFC 7162).
4. `moveUIDMessages` throws the NullPointerException above.

A scripted socket server that does exactly this is in our test
`VanishedSafeImapStoreTests` ("plain Angus store fails with an NPE on a multi-UID VANISHED").

## Related observation

After a `VANISHED` the folder's `getMessageCount()` still returns the old total, even for a single UID, unless the
server sends a new `EXISTS`.

## Our workaround

An `IMAPFolder` subclass whose `handleResponse` passes a multi-UID `VANISHED` on as one `VANISHED` per UID, highest
UID first (`server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt`).
