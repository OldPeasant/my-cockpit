package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import ch.sonensei.cockpit.core.network.generated.models.MailFolderResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

/** The unread counts of the mailbox picker: read from the server (0 from older ones), the badge rules and the sums. */
class MailUnreadModelsTest {
    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val work = MailAccount(id(80), "Ann Example", "me@example.org")
    private val home = MailAccount(id(81), "Ann Example", "me@example.net")

    private fun folder(
        n: Int,
        role: FolderRole?,
        unread: Int,
        account: UUID = work.id,
    ) = MailFolder(id(n), account, "F$n", "F$n", role, 0, unreadCount = unread)

    private val json = Serializer.kotlinxSerializationJson

    private fun dto(extra: String) =
        json.decodeFromString(
            MailFolderDto.serializer(),
            """{"id":"${id(90)}","accountId":"${work.id}","name":"INBOX","path":"INBOX","role":"INBOX","version":3$extra}""",
        )

    @Test
    fun `a folder answer with unreadCount carries it into the folder`() {
        val dto = dto(""","unreadCount":7""")
        assertEquals(7, dto.unreadCount)
        assertEquals(7, dto.toFolder().unreadCount)
    }

    @Test
    fun `a folder answer of an older server without unreadCount reads as 0`() {
        val dto = dto("")
        assertEquals(0, dto.unreadCount)
        assertEquals(0, dto.toFolder().unreadCount)
        assertEquals(0, dto.toFolder().badgeCount)
    }

    @Test
    fun `a folder list answer reads every folder's count`() {
        val list =
            json.decodeFromString(
                MailFolderListDto.serializer(),
                """{"items":[{"id":"${id(90)}","accountId":"${work.id}","path":"INBOX","unreadCount":2},""" +
                    """{"id":"${id(91)}","accountId":"${work.id}","path":"Projects"}]}""",
            )
        assertEquals(listOf(2, 0), list.items.map { it.toFolder().unreadCount })
    }

    @Test
    fun `the generated folder answer carries its unread count`() {
        val response =
            MailFolderResponse(
                accountId = work.id,
                id = id(93),
                name = "INBOX",
                path = "INBOX",
                roleOverridden = false,
                selectable = true,
                unreadCount = 12,
                version = 4,
                role = MailFolderResponse.Role.INBOX,
            )
        val folder = response.toFolder()
        assertEquals(12, folder.unreadCount)
        assertEquals(12, folder.badgeCount)
        assertEquals(FolderRole.INBOX, folder.role)
    }

    @Test
    fun `Sent, Drafts and Trash show no badge, every other folder shows its count`() {
        listOf(FolderRole.SENT, FolderRole.DRAFTS, FolderRole.TRASH).forEach {
            assertEquals("$it", 0, folder(1, it, 5).badgeCount)
        }
        listOf(FolderRole.INBOX, FolderRole.ARCHIVE, FolderRole.SPAM, null).forEach {
            assertEquals("$it", 5, folder(1, it, 5).badgeCount)
        }
    }

    @Test
    fun `a negative count shows no badge`() {
        assertEquals(0, folder(1, FolderRole.INBOX, -3).badgeCount)
        assertEquals(0, folder(1, null, -1).badgeCount)
    }

    @Test
    fun `the badge text is hidden at 0, the count up to 999, then 999+`() {
        assertNull(unreadBadgeText(0))
        assertNull(unreadBadgeText(-1))
        assertEquals("1", unreadBadgeText(1))
        assertEquals("998", unreadBadgeText(998))
        assertEquals("999", unreadBadgeText(999))
        assertEquals("999+", unreadBadgeText(1000))
        assertEquals("999+", unreadBadgeText(Int.MAX_VALUE))
    }

    @Test
    fun `an account shows its Inbox count only, 0 without an Inbox`() {
        val withInbox = MailAccountFolders(work, listOf(folder(1, null, 9), folder(2, FolderRole.INBOX, 4), folder(3, FolderRole.SPAM, 2)))
        assertEquals(4, withInbox.inboxUnread)
        assertEquals(0, MailAccountFolders(work, listOf(folder(1, null, 9))).inboxUnread)
        assertEquals(0, MailAccountFolders(work, emptyList()).inboxUnread)
        assertEquals(0, MailAccountFolders(work, listOf(folder(2, FolderRole.INBOX, -2))).inboxUnread)
    }

    @Test
    fun `All inboxes sums every account's Inbox count`() {
        val accounts =
            listOf(
                MailAccountFolders(work, listOf(folder(1, FolderRole.INBOX, 3), folder(2, null, 50))),
                MailAccountFolders(home, listOf(folder(3, FolderRole.INBOX, 1001, home.id), folder(4, FolderRole.SENT, 8, home.id))),
                MailAccountFolders(MailAccount(id(82), "Ann Example", "x@example.com"), emptyList()),
            )
        assertEquals(1004, accounts.unifiedUnread)
        assertEquals(0, emptyList<MailAccountFolders>().unifiedUnread)
    }

    @Test
    fun `the shown count is the folder's badge, or the All inboxes sum`() {
        val inbox = folder(1, FolderRole.INBOX, 3)
        val sent = folder(2, FolderRole.SENT, 6)
        val projects = folder(3, null, 11)
        val homeInbox = folder(4, FolderRole.INBOX, 2, home.id)
        val accounts = listOf(MailAccountFolders(work, listOf(inbox, sent, projects)), MailAccountFolders(home, listOf(homeInbox)))
        val state = MailListUiState(accounts = accounts, loaded = true)

        assertEquals(5, state.shownUnread)
        assertEquals(11, state.copy(mailbox = Mailbox.Folder(work.id, projects.id)).shownUnread)
        assertEquals(0, state.copy(mailbox = Mailbox.Folder(work.id, sent.id)).shownUnread)
        // A folder no longer listed shows no count.
        assertEquals(0, state.copy(mailbox = Mailbox.Folder(work.id, id(99))).shownUnread)
        assertEquals(0, MailListUiState().shownUnread)
    }
}
