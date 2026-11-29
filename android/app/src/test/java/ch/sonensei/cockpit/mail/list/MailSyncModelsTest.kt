package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import ch.sonensei.cockpit.core.network.generated.models.MailFolderResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

/**
 * When a mailbox was last checked against the mail server (and-mail-refresh): `lastSyncedAt` read from the server,
 * absent or unreadable from older servers (then stale), and the 60 s staleness of a folder and of "All inboxes".
 */
class MailSyncModelsTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val json = Serializer.kotlinxSerializationJson
    private val now = Instant.parse("2026-10-21T08:00:00Z")
    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")

    private fun dto(extra: String) =
        json.decodeFromString(
            MailFolderDto.serializer(),
            """{"id":"${id(90)}","accountId":"${work.id}","name":"INBOX","path":"INBOX","role":"INBOX","version":3$extra}""",
        )

    private fun folder(
        n: Int,
        account: UUID,
        role: FolderRole?,
        syncedAt: Instant?,
    ) = MailFolder(id(n), account, "F$n", "F$n", role, 0, lastSyncedAt = syncedAt)

    @Test
    fun `a folder answer with lastSyncedAt carries the instant into the folder`() {
        val dto = dto(""","lastSyncedAt":"2026-10-21T09:59:30+02:00"""")
        assertEquals("2026-10-21T09:59:30+02:00", dto.lastSyncedAt)
        assertEquals(Instant.parse("2026-10-21T07:59:30Z"), dto.toFolder().lastSyncedAt)
    }

    @Test
    fun `a folder answer of an older server without lastSyncedAt is unknown and so stale`() {
        val dto = dto("")
        assertNull(dto.lastSyncedAt)
        val folder = dto.toFolder()
        assertNull(folder.lastSyncedAt)
        assertTrue(folder.isStale(now, STALE_AFTER))
    }

    @Test
    fun `a null or unreadable lastSyncedAt is unknown`() {
        assertNull(dto(""","lastSyncedAt":null""").toFolder().lastSyncedAt)
        assertNull(dto(""","lastSyncedAt":"yesterday"""").toFolder().lastSyncedAt)
        assertTrue(dto(""","lastSyncedAt":"yesterday"""").toFolder().isStale(now, STALE_AFTER))
    }

    @Test
    fun `the generated folder answer carries its lastSyncedAt`() {
        fun response(syncedAt: OffsetDateTime?) =
            MailFolderResponse(
                accountId = work.id,
                id = id(93),
                name = "INBOX",
                path = "INBOX",
                roleOverridden = false,
                selectable = true,
                unreadCount = 0,
                version = 4,
                lastSyncedAt = syncedAt,
                role = MailFolderResponse.Role.INBOX,
            )
        assertEquals(
            Instant.parse("2026-10-21T07:59:30Z"),
            response(OffsetDateTime.parse("2026-10-21T09:59:30+02:00")).toFolder().lastSyncedAt,
        )
        assertNull(response(null).toFolder().lastSyncedAt)
    }

    @Test
    fun `a folder is stale only when checked more than 60 s ago`() {
        assertEquals(Duration.ofSeconds(60), STALE_AFTER)
        val justNow = folder(1, work.id, null, now.minusSeconds(1))
        val exactly = folder(2, work.id, null, now.minus(STALE_AFTER))
        val justOver = folder(3, work.id, null, now.minus(STALE_AFTER).minusMillis(1))
        val future = folder(4, work.id, null, now.plusSeconds(30))
        assertFalse(justNow.isStale(now, STALE_AFTER))
        assertFalse("exactly 60 s is not older than 60 s", exactly.isStale(now, STALE_AFTER))
        assertTrue(justOver.isStale(now, STALE_AFTER))
        assertFalse("a clock skew into the future is fresh", future.isStale(now, STALE_AFTER))
    }

    @Test
    fun `the folder shown decides staleness, an unknown folder is not checked`() {
        val fresh = folder(91, work.id, null, now.minusSeconds(10))
        val stale = folder(92, work.id, null, now.minusSeconds(120))
        val accounts = listOf(MailAccountFolders(work, listOf(fresh, stale)))

        assertFalse(MailListUiState(mailbox = Mailbox.Folder(work.id, fresh.id), accounts = accounts).isStale(now))
        assertTrue(MailListUiState(mailbox = Mailbox.Folder(work.id, stale.id), accounts = accounts).isStale(now))
        // Folders not loaded yet (or a folder no longer listed): nothing to judge.
        assertFalse(MailListUiState(mailbox = Mailbox.Folder(work.id, id(99))).isStale(now))
    }

    @Test
    fun `All inboxes is stale when any account's Inbox is stale, other folders do not count`() {
        val freshInbox = folder(90, work.id, FolderRole.INBOX, now.minusSeconds(5))
        val staleArchive = folder(91, work.id, FolderRole.ARCHIVE, null)
        val freshHomeInbox = folder(95, home.id, FolderRole.INBOX, now.minusSeconds(30))
        val staleHomeInbox = freshHomeInbox.copy(lastSyncedAt = now.minusSeconds(61))

        val allFresh =
            MailListUiState(
                accounts =
                    listOf(
                        MailAccountFolders(work, listOf(freshInbox, staleArchive)),
                        MailAccountFolders(home, listOf(freshHomeInbox)),
                    ),
            )
        assertFalse(allFresh.isStale(now))

        val oneStale =
            allFresh.copy(
                accounts = listOf(MailAccountFolders(work, listOf(freshInbox)), MailAccountFolders(home, listOf(staleHomeInbox))),
            )
        assertTrue(oneStale.isStale(now))

        val unknown = allFresh.copy(accounts = listOf(MailAccountFolders(work, listOf(freshInbox.copy(lastSyncedAt = null)))))
        assertTrue(unknown.isStale(now))

        assertFalse("no accounts, nothing to check", MailListUiState().isStale(now))
    }
}
