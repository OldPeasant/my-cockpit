package ch.sonensei.cockpit.review

import ch.sonensei.cockpit.gtd.projects.ProjectOpenRequests
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.UUID

/** Step 6's "High prio" block in the view model: loaded with the next actions, kept, unflagged or done. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReviewHighPrioViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val actions = mockk<ReviewActions>()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val since = Instant.parse("2026-09-01T08:00:00Z")

    /** Flagged and a next action: in both parts. */
    private val passport = ReviewTask(id(1), "Renew the fictitious passport", version = 4, highPrioSince = since)

    /** Flagged but waiting: in the block only. */
    private val landlord = ReviewTask(id(2), "Call the fictitious landlord", version = 6, highPrioSince = since.minusSeconds(86_400))

    /** A plain next action. */
    private val bike = ReviewTask(id(3), "Fix the bike", version = 2)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm() = ReviewViewModel(mockk(), mockk(), mockk(), mockk(), actions, ReviewDrafts(), ProjectOpenRequests())

    private fun load(
        highPrio: List<ReviewTask>,
        next: List<ReviewTask>,
    ): ReviewResult<NextActionsLoad> = ReviewResult.Ok(NextActionsLoad(highPrio, next))

    private fun TestScope.stepVm(
        highPrio: List<ReviewTask> = listOf(landlord, passport),
        next: List<ReviewTask> = listOf(passport, bike),
    ): ReviewViewModel {
        coEvery { actions.nextActionsStep() } returns load(highPrio, next)
        return vm().also {
            it.loadStep(ReviewStep.NEXT_ACTIONS)
            advanceUntilIdle()
        }
    }

    private val ReviewViewModel.state get() = uiState.value

    @Test
    fun `step 6 fills the block and the next actions from one load`() =
        runTest(dispatcher) {
            val vm = stepVm()

            assertEquals(StepData(listOf(landlord, passport)), vm.state.highPrio)
            assertEquals(StepData(listOf(passport, bike)), vm.state.nextActions)
            coVerify(exactly = 1) { actions.nextActionsStep() }
            coVerify(exactly = 0) { actions.nextActions() }
        }

    @Test
    fun `both parts load together, a failed first load fails both, a failed reload keeps both shown`() =
        runTest(dispatcher) {
            val pending = CompletableDeferred<ReviewResult<NextActionsLoad>>()
            coEvery { actions.nextActionsStep() } coAnswers { pending.await() } andThen load(listOf(landlord), listOf(bike)) andThen
                ReviewResult.Failed(500)
            val vm = vm()

            vm.loadStep(ReviewStep.NEXT_ACTIONS)
            runCurrent()
            assertEquals(StepData<List<ReviewTask>>(loading = true), vm.state.highPrio)
            assertEquals(StepData<List<ReviewTask>>(loading = true), vm.state.nextActions)

            pending.complete(ReviewResult.Offline)
            advanceUntilIdle()
            assertEquals(StepData<List<ReviewTask>>(failed = true), vm.state.highPrio)
            assertEquals(StepData<List<ReviewTask>>(failed = true), vm.state.nextActions)

            vm.loadStep(ReviewStep.NEXT_ACTIONS)
            advanceUntilIdle()
            assertEquals(StepData(listOf(landlord)), vm.state.highPrio)

            vm.loadStep(ReviewStep.NEXT_ACTIONS)
            advanceUntilIdle()
            assertEquals(StepData(listOf(landlord), failed = true), vm.state.highPrio)
            assertEquals(StepData(listOf(bike), failed = true), vm.state.nextActions)
        }

    @Test
    fun `keep removes the task from the block only, with no server call`() =
        runTest(dispatcher) {
            val vm = stepVm()

            vm.keepHighPrio(passport)

            assertEquals(listOf(landlord), vm.state.highPrio.value)
            assertEquals(listOf(passport, bike), vm.state.nextActions.value)
            assertEquals(ReviewDecision(ReviewDecision.Kind.KEPT, passport.title), vm.state.decision)
            coVerify(exactly = 0) { actions.unflag(any()) }
            coVerify(exactly = 0) { actions.complete(any()) }
        }

    @Test
    fun `unflag removes the flag on the server, leaves the block and gives the next action its new version`() =
        runTest(dispatcher) {
            val vm = stepVm()
            val unflagged = passport.copy(version = 5, highPrioSince = null)
            coEvery { actions.unflag(passport) } returns ReviewResult.Ok(unflagged)
            coEvery { actions.complete(any()) } returns ReviewResult.Ok(Unit)

            vm.unflagHighPrio(passport)
            advanceUntilIdle()

            assertEquals(listOf(landlord), vm.state.highPrio.value)
            assertEquals(listOf(passport.copy(version = 5, highPrioSince = null), bike), vm.state.nextActions.value)
            assertEquals(ReviewDecision(ReviewDecision.Kind.UNFLAGGED, passport.title), vm.state.decision)
            assertEquals(emptySet<UUID>(), vm.state.busy)
            coVerify(exactly = 1) { actions.unflag(passport) }

            // Done in the list afterwards sends the new version, not the one the block had.
            vm.completeNextAction(
                vm.state.nextActions.value!!
                    .first(),
            )
            advanceUntilIdle()
            coVerify(exactly = 1) { actions.complete(match { it.id == passport.id && it.version == 5L }) }
        }

    @Test
    fun `unflag of a task that is not a next action leaves the next actions as they are`() =
        runTest(dispatcher) {
            val vm = stepVm()
            coEvery { actions.unflag(landlord) } returns ReviewResult.Ok(landlord.copy(version = 7, highPrioSince = null))

            vm.unflagHighPrio(landlord)
            advanceUntilIdle()

            assertEquals(listOf(passport), vm.state.highPrio.value)
            assertEquals(listOf(passport, bike), vm.state.nextActions.value)
        }

    @Test
    fun `done completes the task and removes it from the block and the next actions`() =
        runTest(dispatcher) {
            val vm = stepVm()
            coEvery { actions.complete(passport) } returns ReviewResult.Ok(Unit)

            vm.completeHighPrio(passport)
            advanceUntilIdle()

            assertEquals(listOf(landlord), vm.state.highPrio.value)
            assertEquals(listOf(bike), vm.state.nextActions.value)
            assertEquals(ReviewDecision(ReviewDecision.Kind.COMPLETED, passport.title), vm.state.decision)
            coVerify(exactly = 1) { actions.complete(passport) }
        }

    @Test
    fun `a refused or offline unflag or done keeps the task in both parts, frees it and says why`() =
        runTest(dispatcher) {
            val vm = stepVm()
            coEvery { actions.unflag(passport) } returnsMany listOf(ReviewResult.Failed(403), ReviewResult.Offline)
            coEvery { actions.complete(passport) } returns ReviewResult.Failed(500)

            vm.unflagHighPrio(passport)
            advanceUntilIdle()
            assertEquals(ReviewMessage.ACTION_FAILED, vm.state.message)
            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)
            assertEquals(listOf(passport, bike), vm.state.nextActions.value)
            assertEquals(emptySet<UUID>(), vm.state.busy)
            assertNull(vm.state.decision)

            vm.unflagHighPrio(passport)
            advanceUntilIdle()
            assertEquals(ReviewMessage.SAVE_OFFLINE, vm.state.message)
            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)

            vm.completeHighPrio(passport)
            advanceUntilIdle()
            assertEquals(ReviewMessage.ACTION_FAILED, vm.state.message)
            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)
            assertEquals(listOf(passport, bike), vm.state.nextActions.value)
            assertNull(vm.state.decision)
            // Not loaded again for these failures.
            coVerify(exactly = 1) { actions.nextActionsStep() }
        }

    @Test
    fun `a task changed elsewhere (404, 409, 412) loads the step again, keeping tasks decided in the block out`() =
        runTest(dispatcher) {
            for (status in listOf(404, 409, 412)) {
                coEvery { actions.nextActionsStep() } returns load(listOf(landlord, passport), listOf(passport, bike))
                coEvery { actions.unflag(landlord) } returns ReviewResult.Failed(status)
                val vm = vm()
                vm.loadStep(ReviewStep.NEXT_ACTIONS)
                advanceUntilIdle()
                vm.keepHighPrio(passport)

                vm.unflagHighPrio(landlord)
                advanceUntilIdle()

                assertEquals("status $status", ReviewMessage.ITEM_CHANGED, vm.state.message)
                // The server still has the kept task flagged; it must not come back into the block.
                assertEquals("status $status", listOf(landlord), vm.state.highPrio.value)
                assertEquals("status $status", listOf(passport, bike), vm.state.nextActions.value)
                assertEquals("status $status", ReviewDecision(ReviewDecision.Kind.KEPT, passport.title), vm.state.decision)
                coVerify(exactly = 2) { actions.nextActionsStep() }
                clearMocks(actions)
            }
        }

    @Test
    fun `a reload leaves out tasks completed in the block from both parts, and unflagged ones from the block`() =
        runTest(dispatcher) {
            val vm = stepVm()
            coEvery { actions.complete(passport) } returns ReviewResult.Ok(Unit)
            coEvery { actions.unflag(landlord) } returns ReviewResult.Ok(landlord.copy(version = 7, highPrioSince = null))
            coEvery { actions.complete(bike) } returns ReviewResult.Failed(409)
            // The reload still reads the old state (e.g. a replica lagging behind).
            coEvery { actions.nextActionsStep() } returns load(listOf(landlord, passport), listOf(passport, bike))

            vm.completeHighPrio(passport)
            vm.unflagHighPrio(landlord)
            advanceUntilIdle()
            vm.completeNextAction(bike)
            advanceUntilIdle()

            assertEquals(ReviewMessage.ITEM_CHANGED, vm.state.message)
            assertEquals(emptyList<ReviewTask>(), vm.state.highPrio.value)
            assertEquals(listOf(bike), vm.state.nextActions.value)
        }

    @Test
    fun `a task decided in the block while the step loads stays out of what the load returns`() =
        runTest(dispatcher) {
            val vm = stepVm()
            val reload = CompletableDeferred<ReviewResult<NextActionsLoad>>()
            coEvery { actions.nextActionsStep() } coAnswers { reload.await() }

            vm.loadStep(ReviewStep.NEXT_ACTIONS)
            runCurrent()
            vm.keepHighPrio(landlord)
            reload.complete(load(listOf(landlord, passport), listOf(passport, bike)))
            advanceUntilIdle()

            assertEquals(listOf(passport), vm.state.highPrio.value)
            assertFalse(vm.state.highPrio.loading)
        }

    @Test
    fun `done, someday or delete in the next actions also removes the task from the block, keep does not`() =
        runTest(dispatcher) {
            val report = ReviewTask(id(4), "Annual fictitious report", version = 1, highPrioSince = since)
            val tax = ReviewTask(id(5), "File the fictitious tax return", version = 1, highPrioSince = since)
            val photos = ReviewTask(id(6), "Sort photos", version = 1, highPrioSince = since)
            val vm = stepVm(highPrio = listOf(passport, report, tax, photos), next = listOf(passport, report, tax, photos))
            coEvery { actions.complete(passport) } returns ReviewResult.Ok(Unit)
            coEvery { actions.moveToSomeday(report) } returns ReviewResult.Ok(Unit)
            coEvery { actions.delete(tax) } returns ReviewResult.Ok(Unit)

            vm.completeNextAction(passport)
            advanceUntilIdle()
            assertEquals(listOf(report, tax, photos), vm.state.highPrio.value)
            vm.moveToSomeday(report)
            advanceUntilIdle()
            assertEquals(listOf(tax, photos), vm.state.highPrio.value)
            vm.deleteNextAction(tax)
            advanceUntilIdle()
            assertEquals(listOf(photos), vm.state.highPrio.value)
            vm.keepNextAction(photos)
            assertEquals("keeping a next action says nothing about its flag", listOf(photos), vm.state.highPrio.value)

            assertEquals(emptyList<ReviewTask>(), vm.state.nextActions.value)
            // Announced as the list's decision, not as a block decision.
            assertEquals(ReviewDecision(ReviewDecision.Kind.KEPT, photos.title), vm.state.decision)
        }

    @Test
    fun `a failed done in the next actions keeps the task in the block`() =
        runTest(dispatcher) {
            val vm = stepVm()
            coEvery { actions.complete(passport) } returns ReviewResult.Failed(500)

            vm.completeNextAction(passport)
            advanceUntilIdle()

            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)
            assertEquals(ReviewMessage.ACTION_FAILED, vm.state.message)
        }

    @Test
    fun `a decision is busy while saved and ignores a second tap, keep or another choice`() =
        runTest(dispatcher) {
            val vm = stepVm()
            val pending = CompletableDeferred<ReviewResult<ReviewTask>>()
            coEvery { actions.unflag(passport) } coAnswers { pending.await() }

            vm.unflagHighPrio(passport)
            runCurrent()
            assertEquals(setOf(passport.id), vm.state.busy)
            vm.unflagHighPrio(passport)
            vm.completeHighPrio(passport)
            vm.keepHighPrio(passport)
            runCurrent()
            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)
            assertNull(vm.state.decision)

            pending.complete(ReviewResult.Ok(passport.copy(version = 5, highPrioSince = null)))
            advanceUntilIdle()
            assertEquals(emptySet<UUID>(), vm.state.busy)
            assertEquals(listOf(landlord), vm.state.highPrio.value)
            assertEquals(ReviewDecision(ReviewDecision.Kind.UNFLAGGED, passport.title), vm.state.decision)
            coVerify(exactly = 1) { actions.unflag(passport) }
            coVerify(exactly = 0) { actions.complete(any()) }
        }

    @Test
    fun `a block decision finishing after the user moved to another step leaves the block but is not announced there`() =
        runTest(dispatcher) {
            val vm = stepVm()
            val pending = CompletableDeferred<ReviewResult<Unit>>()
            coEvery { actions.complete(passport) } coAnswers { pending.await() }
            coEvery { actions.someday() } returns ReviewResult.Ok(emptyList())

            vm.completeHighPrio(passport)
            runCurrent()
            vm.loadStep(ReviewStep.SOMEDAY)
            pending.complete(ReviewResult.Ok(Unit))
            advanceUntilIdle()

            assertNull(vm.state.decision)
            assertEquals(listOf(landlord), vm.state.highPrio.value)
            assertEquals(listOf(bike), vm.state.nextActions.value)
        }

    @Test
    fun `step 6 shown again offers the tasks kept in the block on its last visit again`() =
        runTest(dispatcher) {
            val vm = stepVm()
            vm.keepHighPrio(passport)
            assertEquals(listOf(landlord), vm.state.highPrio.value)

            vm.loadStep(ReviewStep.NEXT_ACTIONS)
            advanceUntilIdle()

            assertEquals(listOf(landlord, passport), vm.state.highPrio.value)
            assertNull(vm.state.decision)
        }
}
