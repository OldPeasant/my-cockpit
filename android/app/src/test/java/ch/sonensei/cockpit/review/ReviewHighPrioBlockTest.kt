package ch.sonensei.cockpit.review

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.next.HighPrioTags
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Step 6's "High prio" block on screen: heading, rows with the badge and keep / unflag / done, empty and loading states. */
@RunWith(AndroidJUnit4::class)
class ReviewHighPrioBlockTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    /** Fixed, so the badge's age is the same on every run. */
    private val today = LocalDate.of(2026, 9, 13)

    /** Noon UTC, so the flag lies on 2026-09-01 in every test JVM zone: 12 days before [today]. */
    private val passport =
        ReviewTask(id(1), "Renew the fictitious passport", version = 4, highPrioSince = Instant.parse("2026-09-01T12:00:00Z"))
    private val bike = ReviewTask(id(3), "Fix the bike", version = 2)

    private val calls = mutableListOf<String>()
    private val callbacks =
        ReviewCallbacks(
            loadStep = { calls += "load:${it.name}" },
            completeNextAction = { calls += "doneNext:${it.title}" },
            keepNextAction = { calls += "keepNext:${it.title}" },
            keepHighPrio = { calls += "keepHighPrio:${it.title}" },
            unflagHighPrio = { calls += "unflag:${it.title}" },
            completeHighPrio = { calls += "doneHighPrio:${it.title}" },
        )

    private fun step(state: ReviewUiState) = composeRule.setContent { CockpitTheme { NextActionsStep(state, callbacks, today) } }

    private fun blockChoice(
        task: UUID,
        tag: String,
    ): SemanticsNodeInteraction = composeRule.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(ReviewTags.highPrioItem(task))))

    private fun listChoice(
        task: UUID,
        tag: String,
    ): SemanticsNodeInteraction = composeRule.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(ReviewTags.item(task))))

    private fun decided() = calls.filterNot { it.startsWith("load:") }

    @Test
    fun `the block starts the step with its heading, then the next actions follow under their own heading`() {
        step(ReviewUiState(highPrio = StepData(listOf(passport)), nextActions = StepData(listOf(bike))))

        val heading =
            composeRule
                .onNodeWithTag(ReviewTags.HIGH_PRIO)
                .assertTextEquals("High prio")
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        val row = composeRule.onNodeWithTag(ReviewTags.highPrioItem(passport.id)).assertIsDisplayed()
        val nextHeading =
            composeRule
                .onNode(hasText("Next actions") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(ReviewTags.item(bike.id)))
        nextHeading.assertExists()
        val nextRow = composeRule.onNodeWithTag(ReviewTags.item(bike.id)).assertExists()

        val tops = listOf(heading, row, nextHeading, nextRow).map { it.getUnclippedBoundsInRoot().top.value }
        assertEquals("block heading, block row, next heading, next row from top to bottom", tops.sorted(), tops)
        assertTrue(tops.distinct().size == tops.size)
    }

    @Test
    fun `a row shows the title, the badge with the flag's age and the question, and its buttons keep, unflag or complete it`() {
        step(ReviewUiState(highPrio = StepData(listOf(passport)), nextActions = StepData(emptyList())))

        composeRule
            .onNode(hasText("Renew the fictitious passport") and hasAnyAncestor(hasTestTag(ReviewTags.highPrioItem(passport.id))))
            .assertIsDisplayed()
        composeRule
            .onNodeWithTag(HighPrioTags.badge(passport.id), useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("High prio · 12 days")))
        composeRule
            .onNode(hasText("Still high prio?") and hasAnyAncestor(hasTestTag(ReviewTags.highPrioItem(passport.id))))
            .assertIsDisplayed()
        blockChoice(passport.id, ReviewTags.KEEP).assertTextEquals("Keep").performClick()
        blockChoice(passport.id, ReviewTags.UNFLAG).assertTextEquals("Unflag").performClick()
        blockChoice(passport.id, ReviewTags.DONE).assertTextEquals("Done").performClick()

        assertEquals(
            listOf(
                "keepHighPrio:Renew the fictitious passport",
                "unflag:Renew the fictitious passport",
                "doneHighPrio:Renew the fictitious passport",
            ),
            decided(),
        )
    }

    @Test
    fun `a task in both parts calls the block's callbacks from the block and the list's from the list`() {
        step(ReviewUiState(highPrio = StepData(listOf(passport)), nextActions = StepData(listOf(passport))))

        blockChoice(passport.id, ReviewTags.DONE).performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(ReviewTags.item(passport.id)))
        listChoice(passport.id, ReviewTags.DONE).performClick()

        assertEquals(listOf("doneHighPrio:Renew the fictitious passport", "doneNext:Renew the fictitious passport"), decided())
    }

    @Test
    fun `a task flagged today says today`() {
        step(
            ReviewUiState(
                highPrio = StepData(listOf(passport.copy(highPrioSince = Instant.parse("2026-09-13T12:00:00Z")))),
                nextActions = StepData(emptyList()),
            ),
        )

        composeRule
            .onNodeWithTag(HighPrioTags.badge(passport.id), useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("High prio · today")))
    }

    @Test
    fun `a row whose decision is being saved disables its choices`() {
        val other = ReviewTask(id(2), "Call the fictitious landlord", version = 6, highPrioSince = Instant.parse("2026-09-10T12:00:00Z"))
        step(ReviewUiState(highPrio = StepData(listOf(passport, other)), nextActions = StepData(emptyList()), busy = setOf(passport.id)))

        listOf(ReviewTags.KEEP, ReviewTags.UNFLAG, ReviewTags.DONE).forEach { blockChoice(passport.id, it).assertIsNotEnabled() }
        blockChoice(passport.id, ReviewTags.UNFLAG).performClick()
        blockChoice(other.id, ReviewTags.UNFLAG).assertIsEnabled()

        assertEquals(emptyList<String>(), decided())
    }

    @Test
    fun `no high-prio task says so, and the next actions still follow`() {
        step(ReviewUiState(highPrio = StepData(emptyList()), nextActions = StepData(listOf(bike))))

        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO).assertIsDisplayed()
        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO_EMPTY).assertTextEquals("No high-prio tasks.")
        composeRule.onNode(hasText("Next actions") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
        composeRule.onNodeWithTag(ReviewTags.item(bike.id)).assertExists()
        composeRule.onNodeWithTag(ReviewTags.ITEMS_EMPTY).assertDoesNotExist()
    }

    @Test
    fun `the block is hidden while the step loads and when its first load failed, where the step's retry stands for both`() {
        var state by mutableStateOf(
            ReviewUiState(highPrio = StepData(loading = true), nextActions = StepData(loading = true)),
        )
        composeRule.setContent { CockpitTheme { NextActionsStep(state, callbacks, today) } }

        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO).assertDoesNotExist()
        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO_EMPTY).assertDoesNotExist()
        composeRule.onNodeWithText("Next actions").assertDoesNotExist()

        state = ReviewUiState(highPrio = StepData(failed = true), nextActions = StepData(failed = true))
        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO).assertDoesNotExist()
        composeRule.onNodeWithTag(ReviewTags.STEP_FAILED).assertIsDisplayed()
        composeRule.onNodeWithTag(ReviewTags.STEP_RETRY).performClick()
        assertEquals(listOf("load:NEXT_ACTIONS"), calls)
    }

    @Test
    fun `a failed reload keeps the block shown`() {
        step(ReviewUiState(highPrio = StepData(listOf(passport), failed = true), nextActions = StepData(listOf(bike), failed = true)))

        composeRule.onNodeWithTag(ReviewTags.highPrioItem(passport.id)).assertIsDisplayed()
        composeRule.onNodeWithTag(ReviewTags.STEP_FAILED).assertDoesNotExist()
    }

    @Test
    fun `the wizard's step 6 shows the block`() {
        val state =
            ReviewUiState(
                overview =
                    ReviewOverview(
                        OpenReview(UUID.fromString("00000000-0000-7000-8000-000000000009"), ReviewStep.NEXT_ACTIONS, Instant.EPOCH),
                        6,
                        emptyList(),
                    ),
                wizard = true,
                highPrio = StepData(listOf(passport)),
                nextActions = StepData(listOf(bike)),
            )
        composeRule.setContent { CockpitTheme { ReviewContent(state, callbacks, inbox = { Box(it) }) } }

        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO).assertIsDisplayed()
        blockChoice(passport.id, ReviewTags.UNFLAG).performClick()
        assertEquals(listOf("unflag:Renew the fictitious passport"), decided())
    }

    @Test
    @Config(qualifiers = "de")
    fun `in German the block, its question, unflag and empty text are translated`() {
        var state by mutableStateOf(ReviewUiState(highPrio = StepData(listOf(passport)), nextActions = StepData(emptyList())))
        composeRule.setContent { CockpitTheme { NextActionsStep(state, callbacks, today) } }

        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO).assertTextEquals("Hohe Priorität")
        composeRule.onNodeWithText("Noch hohe Priorität?").assertIsDisplayed()
        blockChoice(passport.id, ReviewTags.UNFLAG).assertTextEquals("Markierung entfernen")
        blockChoice(passport.id, ReviewTags.KEEP).assertTextEquals("Behalten")
        blockChoice(passport.id, ReviewTags.DONE).assertTextEquals("Erledigt")

        state = ReviewUiState(highPrio = StepData(emptyList()), nextActions = StepData(emptyList()))
        composeRule.onNodeWithTag(ReviewTags.HIGH_PRIO_EMPTY).assertTextEquals("Keine Aufgaben mit hoher Priorität.")
        composeRule.onNodeWithText("Nächste Aktionen").assertExists()
    }
}
