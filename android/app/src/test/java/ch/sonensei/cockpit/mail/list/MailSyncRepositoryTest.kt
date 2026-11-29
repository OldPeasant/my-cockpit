package ch.sonensei.cockpit.mail.list

import ch.sonensei.cockpit.core.network.generated.apis.MailAccountsApi
import ch.sonensei.cockpit.core.network.generated.infrastructure.Serializer
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.UUID

/**
 * "Refresh" against a fake server (and-mail-refresh): the folder and all-Inboxes sync calls, 200 (finished), 202 (still
 * running), a mail server failure with the server's Problem Details `errorCode`, and no connection (offline).
 */
class MailSyncRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repository: MailRepository

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val folder = Mailbox.Folder(id(80), id(91))

    private fun json(
        body: String,
        code: Int = 200,
        type: String = "application/json",
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", type)
        .body(body)
        .build()

    private fun status(code: Int) = MockResponse.Builder().code(code).build()

    private val folderJson =
        """{"id":"${id(91)}","accountId":"${id(80)}","path":"Projects","version":2,"lastSyncedAt":"2026-10-21T08:00:00Z"}"""

    private fun problem(
        code: Int,
        errorCode: String?,
    ) = json(
        """{"type":"about:blank","title":"Bad Gateway","status":$code,"detail":"fictitious detail"""" +
            (errorCode?.let { ""","errorCode":"$it"""" } ?: "") + "}",
        code,
        "application/problem+json",
    )

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(Serializer.kotlinxSerializationJson.asConverterFactory("application/json".toMediaType()))
                .build()
        repository = MailRepository(retrofit.create(MailApi::class.java), retrofit.create(MailAccountsApi::class.java))
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `a folder is synced by a post to its sync endpoint, 200 means the check finished`() =
        runBlocking {
            server.enqueue(json(folderJson))

            assertEquals(MailResult.Ok(MailSync(finished = true)), repository.sync(folder))

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/mail/folders/${id(91)}/sync", request.url.encodedPath)
        }

    @Test
    fun `a folder check still running after the server's wait (202) is not finished`() =
        runBlocking {
            server.enqueue(json(folderJson, code = 202))
            assertEquals(MailResult.Ok(MailSync(finished = false)), repository.sync(folder))
        }

    @Test
    fun `a mail server that failed (502) is a failure of the folder's account with the server's errorCode`() =
        runBlocking {
            server.enqueue(problem(502, "AUTH_FAILED"))

            assertEquals(
                MailResult.Ok(MailSync(true, listOf(MailSyncFailure(id(80), "AUTH_FAILED")))),
                repository.sync(folder),
            )
        }

    @Test
    fun `busy connections (503) are a failure with their errorCode too`() =
        runBlocking {
            server.enqueue(problem(503, "POOL_EXHAUSTED"))
            assertEquals(
                MailResult.Ok(MailSync(true, listOf(MailSyncFailure(id(80), "POOL_EXHAUSTED")))),
                repository.sync(folder),
            )
        }

    @Test
    fun `a 502 without a readable errorCode is a failure without reason`() =
        runBlocking {
            server.enqueue(problem(502, null))
            server.enqueue(problem(502, "  "))
            server.enqueue(json("<html>Bad Gateway</html>", 502, "text/html"))
            server.enqueue(status(502))

            repeat(4) {
                assertEquals(
                    "answer ${it + 1}",
                    MailResult.Ok(MailSync(true, listOf(MailSyncFailure(id(80), null)))),
                    repository.sync(folder),
                )
            }
        }

    @Test
    fun `other refusals of a folder sync are failures with their status, other server errors offline`() =
        runBlocking {
            server.enqueue(problem(404, "FOLDER_GONE"))
            server.enqueue(problem(400, null))
            server.enqueue(status(500))

            assertEquals(MailResult.Failed(404), repository.sync(folder))
            assertEquals(MailResult.Failed(400), repository.sync(folder))
            assertEquals(MailResult.Offline, repository.sync(folder))
        }

    @Test
    fun `no connection to the server is offline`() =
        runBlocking {
            server.close()
            assertEquals(MailResult.Offline, repository.sync(folder))
            assertEquals(MailResult.Offline, repository.sync(Mailbox.Unified))
        }

    @Test
    fun `All inboxes is synced by a post to the inboxes sync, 200 without pending checks is finished`() =
        runBlocking {
            server.enqueue(json("""{"items":[$folderJson],"failures":[],"pending":[]}"""))

            assertEquals(MailResult.Ok(MailSync(finished = true)), repository.sync(Mailbox.Unified))

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/mail/inboxes/sync", request.url.encodedPath)
        }

    @Test
    fun `All inboxes lists the accounts that failed with their errorCode, the others still count`() =
        runBlocking {
            server.enqueue(
                json(
                    """{"items":[],"pending":[],"failures":[""" +
                        """{"accountId":"${id(80)}","folderId":"${id(90)}","errorCode":"AUTH_FAILED","detail":"fictitious"},""" +
                        """{"accountId":"${id(81)}","folderId":"${id(95)}","errorCode":"CONNECT_FAILED","detail":"fictitious"}]}""",
                ),
            )

            assertEquals(
                MailResult.Ok(
                    MailSync(true, listOf(MailSyncFailure(id(80), "AUTH_FAILED"), MailSyncFailure(id(81), "CONNECT_FAILED"))),
                ),
                repository.sync(Mailbox.Unified),
            )
        }

    @Test
    fun `a failure with a missing or malformed account id keeps its reason without an account`() =
        runBlocking {
            server.enqueue(
                json(
                    """{"items":[],"pending":[],"failures":[{"errorCode":"SYNC_FAILED"},{"accountId":"not-a-uuid"}]}""",
                ),
            )

            assertEquals(
                MailResult.Ok(MailSync(true, listOf(MailSyncFailure(null, "SYNC_FAILED"), MailSyncFailure(null, null)))),
                repository.sync(Mailbox.Unified),
            )
        }

    @Test
    fun `All inboxes with checks still running (202 or pending accounts) is not finished`() =
        runBlocking {
            server.enqueue(json("""{"items":[],"failures":[],"pending":["${id(81)}"]}""", code = 202))
            server.enqueue(json("""{"items":[],"failures":[],"pending":["${id(81)}"]}"""))
            server.enqueue(json("""{"items":[],"failures":[],"pending":[]}""", code = 202))

            repeat(3) {
                assertEquals("answer ${it + 1}", MailResult.Ok(MailSync(finished = false)), repository.sync(Mailbox.Unified))
            }
        }

    @Test
    fun `an older server's answer without lists reads as finished without failures`() =
        runBlocking {
            server.enqueue(json("{}"))
            assertEquals(MailResult.Ok(MailSync(finished = true)), repository.sync(Mailbox.Unified))
        }

    @Test
    fun `a refused or failing All inboxes sync is failed or offline by its status`() =
        runBlocking {
            server.enqueue(status(403))
            server.enqueue(status(502))

            assertEquals(MailResult.Failed(403), repository.sync(Mailbox.Unified))
            assertEquals(MailResult.Offline, repository.sync(Mailbox.Unified))
        }
}
