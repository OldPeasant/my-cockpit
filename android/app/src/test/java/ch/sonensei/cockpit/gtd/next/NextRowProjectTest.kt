package ch.sonensei.cockpit.gtd.next

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The project title in the details line of a Next Actions row (task and-next-row-project). */
@RunWith(AndroidJUnit4::class)
class NextRowProjectTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 10, 20)
    private val computer = GtdContext(id(81), "@computer", 0, 1)
    private val relaunch = id(50)
    private val draft =
        GtdTask(
            id(1),
            "Draft the landing page",
            TaskList.NEXT,
            0,
            1,
            projectId = relaunch,
            contextIds = listOf(computer.id),
            timeEstimateMin = 15,
        )
    private val water = GtdTask(id(2), "Water the plants", TaskList.NEXT, 1, 1)
    private val loaded =
        NextUiState(
            tasks = listOf(draft, water),
            total = 2,
            contexts = listOf(computer),
            projectTitles = mapOf(relaunch to "Website relaunch"),
            refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
            today = today,
        )

    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(loaded)

    private fun show(initial: NextUiState) {
        state = initial
        val callbacks =
            NextCallbacks(
                toggleContext = {},
                toggleEnergy = {},
                toggleCreativity = {},
                toggleMaxMinutes = {},
                clearFilter = {},
                complete = { calls += "complete ${it.title}" },
                undo = {},
                dismiss = {},
                retry = {},
            )
        composeRule.setContent { CockpitTheme { NextContent(state, callbacks) } }
    }

    private fun project(task: GtdTask) = composeRule.onNodeWithTag(TaskListTags.project(task.id), useUnmergedTree = true)

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun textBounds(text: String): Rect = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun layoutOf(task: GtdTask): TextLayoutResult = layoutOf(project(task))

    private fun layoutOf(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!
            .invoke(results)
        return results.single()
    }

    private val TextLayoutResult.cut get() = size.width < multiParagraph.intrinsics.maxIntrinsicWidth

    @Test
    fun `a task with a project shows its title before the contexts and the estimate`() {
        show(loaded)
        project(draft).assertIsDisplayed().assertTextEquals("Website relaunch")
        composeRule.onNodeWithText("@computer   15 min", useUnmergedTree = true).assertIsDisplayed()
        val projectBounds = bounds(TaskListTags.project(draft.id))
        val detailsBounds = textBounds("@computer   15 min")
        assertTrue("project before details: $projectBounds / $detailsBounds", projectBounds.right <= detailsBounds.left)
        assertEquals(projectBounds.top, detailsBounds.top, 1f)
        assertFalse("a short title is not cut", layoutOf(draft).cut)
    }

    @Test
    fun `a task without a project shows no project`() {
        show(loaded)
        project(water).assertDoesNotExist()
        composeRule.onNodeWithText("Water the plants").assertIsDisplayed()
    }

    @Test
    fun `a task whose project is not cached shows no project and no id`() {
        show(loaded.copy(projectTitles = emptyMap()))
        project(draft).assertDoesNotExist()
        composeRule.onNodeWithText(relaunch.toString(), substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Website relaunch", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("@computer   15 min", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a task with only a project shows the project alone in its details line`() {
        val bare = water.copy(projectId = relaunch)
        show(loaded.copy(tasks = listOf(bare), total = 1))
        project(bare).assertIsDisplayed().assertTextEquals("Website relaunch")
        composeRule.onNodeWithText("min", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a project shows next to the due date`() {
        val dueToday = draft.copy(dueDate = today)
        show(loaded.copy(tasks = listOf(dueToday), total = 1))
        composeRule.onNodeWithText("Due today", useUnmergedTree = true).assertIsDisplayed()
        project(dueToday).assertIsDisplayed()
        assertTrue(textBounds("Due today").right <= bounds(TaskListTags.project(dueToday.id)).left)
    }

    @Test
    fun `a long project title is ellipsized on one line while contexts and estimate stay in view`() {
        // Far wider than the test screen, whatever font metrics the test runtime uses.
        val long = "The complete relaunch of the website with every subpage, translation and redirect ".repeat(6).trim()
        show(loaded.copy(projectTitles = mapOf(relaunch to long)))

        val layout = layoutOf(draft)
        assertEquals(1, layout.lineCount)
        assertEquals(1, layout.layoutInput.maxLines)
        assertEquals(TextOverflow.Ellipsis, layout.layoutInput.overflow)
        // Robolectric's text shaping draws no ellipsis glyph, so the cut is checked as a box narrower than the title.
        assertTrue("the long title is cut: ${layout.size} of ${layout.multiParagraph.intrinsics.maxIntrinsicWidth}", layout.cut)
        assertFalse(
            "contexts and estimate keep their full width",
            layoutOf(composeRule.onNodeWithText("@computer   15 min", useUnmergedTree = true)).cut,
        )

        composeRule.onNodeWithText("@computer   15 min", useUnmergedTree = true).assertIsDisplayed()
        val row = bounds(TaskListTags.row(draft.id))
        val projectBounds = bounds(TaskListTags.project(draft.id))
        val detailsBounds = textBounds("@computer   15 min")
        assertTrue("details inside the row: $detailsBounds in $row", detailsBounds.right <= row.right)
        assertTrue("project before details", projectBounds.right <= detailsBounds.left)
        assertEquals("details on the project's line", projectBounds.top, detailsBounds.top, 1f)
    }

    @Test
    fun `a renamed project updates the row`() {
        show(loaded)
        project(draft).assertTextEquals("Website relaunch")
        state = state.copy(projectTitles = mapOf(relaunch to "Shop relaunch"))
        project(draft).assertTextEquals("Shop relaunch")
        composeRule.onNodeWithText("Website relaunch", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the checkbox of a row with a project still completes the task`() {
        show(loaded)
        composeRule.onNodeWithTag(TaskListTags.complete(draft.id)).performClick()
        assertEquals(listOf("complete Draft the landing page"), calls)
    }
}
