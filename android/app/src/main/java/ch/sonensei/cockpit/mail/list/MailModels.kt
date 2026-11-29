package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.core.network.generated.models.MailFolderResponse
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

/** The outcome of a mail call. */
sealed interface MailResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : MailResult<T>

    /** No connection (or the server or the mail server is down): nothing changed. */
    data object Offline : MailResult<Nothing>

    /** The server refused it; [status] is `null` for an unreadable answer. */
    data class Failed(
        val status: Int?,
    ) : MailResult<Nothing>
}

data class MailAccount(
    val id: UUID,
    /** The sender name ("Your name" in Settings); compose and identities use it. */
    val name: String,
    val address: String,
) {
    /** How the mail screens label the account: its email address, so accounts of the same person differ. */
    val label: String get() = address.ifBlank { name }
}

/** The special folders of SPEC.md §7.2, in the order the folder list shows them. */
enum class FolderRole { INBOX, DRAFTS, SENT, ARCHIVE, SPAM, TRASH }

data class MailFolder(
    val id: UUID,
    val accountId: UUID,
    val name: String,
    val path: String,
    val role: FolderRole?,
    /** Nesting depth from the path (0 for a top-level folder). */
    val depth: Int,
    /** The ETag value sent as If-Match when the folder is renamed or deleted. */
    val version: Long = 0,
    /** The server's hierarchy delimiter; `null` for a flat namespace. */
    val delimiter: String? = null,
    /** Cached mails in it not marked as seen (0 from servers that do not send it). */
    val unreadCount: Int = 0,
    /** When the server last checked it against the mail server; `null` when unknown (older servers). */
    val lastSyncedAt: Instant? = null,
) {
    /** Not checked against the mail server within [maxAge] before [now] (or never, as far as is known). */
    fun isStale(
        now: Instant,
        maxAge: Duration,
    ): Boolean = lastSyncedAt?.let { it.plus(maxAge) < now } ?: true

    /**
     * The count its unread badge shows: 0 (no badge) in Sent, Drafts and Trash, where unread mail is no news
     * (web-mail-unread-counts).
     */
    val badgeCount: Int get() = if (role in NO_BADGE_ROLES) 0 else unreadCount.coerceAtLeast(0)

    /** INBOX keeps its name; the server refuses to rename it. */
    val canRename: Boolean get() = role != FolderRole.INBOX

    /** Special folders stay; the server refuses to delete them. */
    val canDelete: Boolean get() = role == null

    /** [other] lies inside this folder (at any depth). */
    fun contains(other: MailFolder): Boolean = other.accountId == accountId && delimiter != null && other.path.startsWith(path + delimiter)
}

/** An account with its selectable folders: special folders first, the others by path. */
data class MailAccountFolders(
    val account: MailAccount,
    val folders: List<MailFolder>,
) {
    /** The unread count of the account's Inbox: what its label in the mailbox picker shows. */
    val inboxUnread: Int get() = folders.firstOrNull { it.role == FolderRole.INBOX }?.badgeCount ?: 0
}

/** The roles whose folders show no unread badge. */
private val NO_BADGE_ROLES = setOf(FolderRole.SENT, FolderRole.DRAFTS, FolderRole.TRASH)

/** The unread count of "All inboxes": the sum of every account's Inbox count. */
val List<MailAccountFolders>.unifiedUnread: Int get() = sumOf { it.inboxUnread }

/** The text of an unread badge: `null` (no badge) at 0, "999+" above 999. */
fun unreadBadgeText(count: Int): String? =
    when {
        count <= 0 -> null
        count > MAX_BADGE_COUNT -> "$MAX_BADGE_COUNT+"
        else -> count.toString()
    }

private const val MAX_BADGE_COUNT = 999

/** What the list shows: the unified Inbox of all accounts, or one folder. */
sealed interface Mailbox {
    data object Unified : Mailbox

    data class Folder(
        val accountId: UUID,
        val folderId: UUID,
    ) : Mailbox
}

/** Why the mail server of [accountId] could not be checked: the server's `errorCode` (e.g. `AUTH_FAILED`), if any. */
data class MailSyncFailure(
    val accountId: UUID?,
    val errorCode: String?,
)

/**
 * The answer of a check against the mail server: [finished] false (202) while a check goes on in the background;
 * [failures] lists the accounts whose check failed (for one folder, at most its own account).
 */
data class MailSync(
    val finished: Boolean,
    val failures: List<MailSyncFailure> = emptyList(),
)

/** A list entry (cached headers). */
data class MailSummary(
    val id: UUID,
    val accountId: UUID?,
    val sender: String,
    val subject: String,
    val snippet: String,
    val date: Instant?,
    val seen: Boolean,
    val flagged: Boolean,
    val hasAttachments: Boolean,
    /** The folder the mail is in; undoing a move puts it back there. */
    val folderId: UUID? = null,
)

/** One page of a folder, newest first; [nextCursor] is `null` on the last page. */
data class MailPage(
    val items: List<MailSummary>,
    val nextCursor: String?,
)

/**
 * What a search found, newest first. [hasMore]: more mail matches than is listed (only the newest is).
 * [failedAccounts]: accounts whose mail server could not be searched; only their cached mail is listed.
 */
data class MailSearchResult(
    val items: List<MailSummary>,
    val hasMore: Boolean = false,
    val failedAccounts: List<UUID> = emptyList(),
)

/**
 * The actions on mail (SPEC.md §7.3): the swipes archive and delete, and in the read view and on a multi-selection
 * also spam, read/unread, flag/unflag and move (to a folder of the mail's account).
 */
enum class MailListAction(
    internal val wire: String,
) {
    ARCHIVE("ARCHIVE"),
    DELETE("DELETE"),
    SPAM("SPAM"),
    READ("READ"),
    UNREAD("UNREAD"),
    FLAG("FLAG"),
    UNFLAG("UNFLAG"),
    MOVE("MOVE"),
    ;

    /** The mail leaves the folder it is in. */
    val removes: Boolean get() = this == ARCHIVE || this == DELETE || this == SPAM || this == MOVE

    /** The action that undoes a marking action; `null` for the actions that move the mail. */
    val inverse: MailListAction?
        get() =
            when (this) {
                READ -> UNREAD
                UNREAD -> READ
                FLAG -> UNFLAG
                UNFLAG -> FLAG
                else -> null
            }

    /** [mail] as it looks after a marking action (unchanged for the others). */
    fun applyTo(mail: MailSummary): MailSummary =
        when (this) {
            READ -> mail.copy(seen = true)
            UNREAD -> mail.copy(seen = false)
            FLAG -> mail.copy(flagged = true)
            UNFLAG -> mail.copy(flagged = false)
            else -> mail
        }
}

internal fun MailAccountDto.toAccount() =
    MailAccount(
        id = UUID.fromString(id),
        name = displayName?.takeIf { it.isNotBlank() } ?: emailAddress.orEmpty(),
        address = emailAddress.orEmpty(),
    )

internal fun MailFolderDto.toFolder(): MailFolder {
    val folderPath = path ?: name.orEmpty()
    val separator = delimiter?.takeIf { it.isNotEmpty() }
    return MailFolder(
        id = UUID.fromString(id),
        accountId = UUID.fromString(accountId),
        name = name?.takeIf { it.isNotBlank() } ?: folderPath,
        path = folderPath,
        role = role?.let { r -> FolderRole.entries.firstOrNull { it.name == r } },
        depth = separator?.let { folderPath.split(it).size - 1 } ?: 0,
        version = version ?: 0,
        delimiter = separator,
        unreadCount = unreadCount,
        lastSyncedAt = parseDate(lastSyncedAt),
    )
}

internal fun MailFolderResponse.toFolder() =
    MailFolderDto(
        id = id.toString(),
        accountId = accountId.toString(),
        name = name,
        path = path,
        delimiter = delimiter,
        role = role?.value,
        selectable = selectable,
        version = version,
        unreadCount = unreadCount,
        lastSyncedAt = lastSyncedAt?.toString(),
    ).toFolder()

/** Special folders in [FolderRole] order, then the others by path (so subfolders follow their parent). */
internal val folderOrder: Comparator<MailFolder> =
    compareBy<MailFolder> { it.role?.ordinal ?: FolderRole.entries.size }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.path }

internal fun MailSummaryDto.toSummary() =
    MailSummary(
        id = UUID.fromString(id),
        accountId = accountId?.let(UUID::fromString),
        sender = from.firstOrNull()?.display().orEmpty(),
        subject = subject.orEmpty(),
        snippet = snippet.orEmpty(),
        date = parseDate(receivedAt) ?: parseDate(sentAt),
        seen = seen,
        flagged = flagged,
        hasAttachments = hasAttachments,
        folderId = folderId?.let { runCatching { UUID.fromString(it) }.getOrNull() },
    )

/** "Name" when the address has one, else the address itself. */
fun MailAddressDto.display(): String = name?.takeIf { it.isNotBlank() } ?: address.orEmpty()

/** An ISO-8601 date of the server; an unreadable one is treated as missing. */
fun parseDate(value: String?): Instant? = value?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }

/** A Next action made from mail [mailId] by "Next action & archive"; [archived] false when the mail stayed in place. */
data class MailNextAction(
    val mailId: UUID,
    val taskId: UUID,
    val title: String,
    val archived: Boolean,
    /** The server's reason the archive failed (e.g. `NO_ROLE_FOLDER`), `null` when it was archived. */
    val archiveErrorCode: String? = null,
)
