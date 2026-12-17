package ch.sonensei.cockpit.review

import ch.sonensei.cockpit.core.network.generated.apis.ProjectsApi
import ch.sonensei.cockpit.core.network.generated.apis.TasksApi
import ch.sonensei.cockpit.core.network.generated.apis.WeeklyReviewApi
import ch.sonensei.cockpit.core.network.generated.models.ReviewNextActionListResponse
import ch.sonensei.cockpit.core.network.generated.models.ReviewNextActionResponse
import ch.sonensei.cockpit.core.network.generated.models.TaskPatchRequest
import ch.sonensei.cockpit.core.network.generated.models.TaskResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/** Step 6's "High prio" block on the wire: the block's tasks from the next-actions answer, and unflagging one. */
class ReviewHighPrioActionsTest {
    private val reviews = mockk<WeeklyReviewApi>()
    private val tasks = mockk<TasksApi>()
    private val projects = mockk<ProjectsApi>()
    private val actions = ReviewActions(reviews, tasks, projects)

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val at = OffsetDateTime.of(2026, 9, 1, 8, 0, 0, 0, ZoneOffset.UTC)

    private fun taskResponse(
        n: Int,
        title: String,
        version: Long = 3,
        list: TaskResponse.List = TaskResponse.List.NEXT,
        highPrioSince: OffsetDateTime? = null,
    ) = TaskResponse(
        contextIds = emptyList(),
        createdAt = at,
        id = id(n),
        list = list,
        position = 0,
        title = title,
        updatedAt = at,
        version = version,
        highPrio = highPrioSince != null,
        highPrioSince = highPrioSince,
    )

    private fun <T> error(code: Int): Response<T> = Response.error(code, "{}".toResponseBody())

    private val flaggedSince = OffsetDateTime.of(2026, 8, 20, 9, 0, 0, 0, ZoneOffset.ofHours(2))

    @Test
    fun `the step's load maps the high-prio tasks in the server's order with their flag time, and the next actions`() =
        runTest {
            val answer =
                ReviewNextActionListResponse(
                    items =
                        listOf(
                            ReviewNextActionResponse(
                                task = taskResponse(1, "Renew passport", 4, highPrioSince = flaggedSince),
                                stale = true,
                            ),
                            ReviewNextActionResponse(task = taskResponse(2, "Water plants"), stale = false),
                        ),
                    highPrio =
                        listOf(
                            taskResponse(5, "Call the fictitious landlord", 9, TaskResponse.List.WAITING, flaggedSince.minusDays(10)),
                            taskResponse(1, "Renew passport", 4, highPrioSince = flaggedSince),
                        ),
                )
            coEvery { reviews.getReviewNextActions(ReviewActions.STALE_DAYS) } returns Response.success(answer)

            val load = (actions.nextActionsStep() as ReviewResult.Ok).value

            assertEquals(
                listOf(
                    ReviewTask(
                        id(5),
                        "Call the fictitious landlord",
                        9,
                        updatedAt = at.toInstant(),
                        highPrioSince = flaggedSince.minusDays(10).toInstant(),
                    ),
                    ReviewTask(id(1), "Renew passport", 4, updatedAt = at.toInstant(), highPrioSince = flaggedSince.toInstant()),
                ),
                load.highPrio,
            )
            assertEquals(listOf(id(1) to true, id(2) to false), load.nextActions.map { it.id to it.stale })
            assertEquals(flaggedSince.toInstant(), load.nextActions.first().highPrioSince)
            assertEquals(null, load.nextActions.last().highPrioSince)
            coVerify(exactly = 1) { reviews.getReviewNextActions(30) }
        }

    @Test
    fun `an answer without the high prio field gives an empty block, and items without a flag time are dropped`() =
        runTest {
            val next = listOf(ReviewNextActionResponse(task = taskResponse(2, "Water plants"), stale = false))
            coEvery { reviews.getReviewNextActions(any()) } returns
                Response.success(ReviewNextActionListResponse(items = next, highPrio = null)) andThen
                Response.success(
                    ReviewNextActionListResponse(
                        items = next,
                        highPrio = listOf(taskResponse(3, "No flag time"), taskResponse(4, "Flagged", highPrioSince = flaggedSince)),
                    ),
                )

            val withoutField = (actions.nextActionsStep() as ReviewResult.Ok).value
            assertEquals(emptyList<ReviewTask>(), withoutField.highPrio)
            assertEquals(listOf("Water plants"), withoutField.nextActions.map { it.title })

            val mixed = (actions.nextActionsStep() as ReviewResult.Ok).value
            assertEquals(listOf(id(4)), mixed.highPrio.map { it.id })
        }

    @Test
    fun `next actions alone still answers only the next actions of the same call`() =
        runTest {
            coEvery { reviews.getReviewNextActions(any()) } returns
                Response.success(
                    ReviewNextActionListResponse(
                        items = listOf(ReviewNextActionResponse(task = taskResponse(2, "Water plants"), stale = false)),
                        highPrio = listOf(taskResponse(4, "Flagged", highPrioSince = flaggedSince)),
                    ),
                )

            assertEquals(listOf(id(2)), (actions.nextActions() as ReviewResult.Ok).value.map { it.id })
        }

    @Test
    fun `a failed step load is offline for no connection or a server error, failed for a refusal`() =
        runTest {
            coEvery { reviews.getReviewNextActions(any()) } throws IOException("no network") andThen error(503) andThen error(403)

            assertEquals(ReviewResult.Offline, actions.nextActionsStep())
            assertEquals(ReviewResult.Offline, actions.nextActions())
            assertEquals(ReviewResult.Failed(403), actions.nextActionsStep())
        }

    @Test
    fun `unflag patches only highPrio false with the task's version as If-Match and answers the task as it is now`() =
        runTest {
            val task = ReviewTask(id(1), "Renew passport", 4, highPrioSince = flaggedSince.toInstant())
            coEvery { tasks.updateTask(id(1), TaskPatchRequest(highPrio = false), "\"4\"") } returns
                Response.success(taskResponse(1, "Renew passport", 5))

            val result = actions.unflag(task)

            assertEquals(ReviewResult.Ok(ReviewTask(id(1), "Renew passport", 5, updatedAt = at.toInstant(), highPrioSince = null)), result)
            coVerify(exactly = 1) { tasks.updateTask(id(1), TaskPatchRequest(highPrio = false), "\"4\"") }
            confirmVerified(tasks)
        }

    @Test
    fun `a refused or offline unflag is reported with its status, never as success`() =
        runTest {
            val task = ReviewTask(id(1), "Renew passport", 4, highPrioSince = flaggedSince.toInstant())
            coEvery { tasks.updateTask(any(), any(), any()) } returns error(412) andThen error(404) andThen error(500) andThenThrows
                IOException("gone")

            assertEquals(ReviewResult.Failed(412), actions.unflag(task))
            assertEquals(ReviewResult.Failed(404), actions.unflag(task))
            assertEquals(ReviewResult.Offline, actions.unflag(task))
            assertEquals(ReviewResult.Offline, actions.unflag(task))
        }
}
