package ch.sonensei.cockpit.dashboard

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

/**
 * The High prio card is hidden while it is empty or loading without data (SPEC.md §8.7), but still shows its errors,
 * and the layout editor keeps listing it in its stored place.
 */
@RunWith(AndroidJUnit4::class)
class DashboardHighPrioHiddenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val task =
        HighPrioTask(
            UUID.fromString("00000000-0000-7000-8000-000000000042"),
            "Renew the fictitious passport",
            TaskList.NEXT,
            Instant.parse("2026-11-01T08:00:00Z"),
        )
    private val empty = WidgetData.HighPrio(emptyList(), total = 0)
    private val one = WidgetData.HighPrio(listOf(task), total = 1)

    // shownWith

    @Test
    fun `high prio is hidden loaded empty and while it first loads`() {
        assertFalse(WidgetId.HIGH_PRIO.shownWith(WidgetState(empty, loading = false)))
        assertFalse(WidgetId.HIGH_PRIO.shownWith(WidgetState()))
        assertFalse(WidgetId.HIGH_PRIO.shownWith(WidgetState(data = null, loading = false)))
    }

    @Test
    fun `high prio is shown with tasks, also when only the total says there are some`() {
        assertTrue(WidgetId.HIGH_PRIO.shownWith(WidgetState(one, loading = false)))
        assertTrue(WidgetId.HIGH_PRIO.shownWith(WidgetState(WidgetData.HighPrio(emptyList(), total = 2), loading = false)))
    }

    @Test
    fun `high prio is shown on a failed or offline load, with or without earlier data`() {
        WidgetError.entries.forEach { error ->
            assertTrue("$error without data", WidgetId.HIGH_PRIO.shownWith(WidgetState(loading = false, error = error)))
            assertTrue("$error with empty data", WidgetId.HIGH_PRIO.shownWith(WidgetState(empty, loading = false, error = error)))
            assertTrue("$error with tasks", WidgetId.HIGH_PRIO.shownWith(WidgetState(one, loading = false, error = error)))
        }
    }

    @Test
    fun `during a reload high prio keeps showing earlier tasks and stays hidden when it was empty`() {
        assertTrue(WidgetId.HIGH_PRIO.shownWith(WidgetState(one, loading = true)))
        assertFalse(WidgetId.HIGH_PRIO.shownWith(WidgetState(empty, loading = true)))
    }

    @Test
    fun `every other widget is shown whatever its state`() {
        val states =
            listOf(
                WidgetState(),
                WidgetState(data = null, loading = false),
                WidgetState(loading = false, error = WidgetError.OFFLINE),
                WidgetState(WidgetData.ReadLater(emptyList(), more = false), loading = false),
            )
        WidgetId.entries.filter { it != WidgetId.HIGH_PRIO }.forEach { widget ->
            states.forEach { state -> assertTrue("$widget with $state", widget.shownWith(state)) }
        }
    }

    // Screen

    private fun show(
        state: DashboardUiState,
        actions: DashboardActions = DashboardActions(),
    ) = composeRule.setContent {
        CockpitTheme { DashboardContent(state, onRefresh = {}, onOpen = {}, actions = actions) }
    }

    @Test
    fun `an offline high prio widget without data shows its card with the error`() {
        show(
            DashboardUiState(
                widgets = listOf(WidgetId.HIGH_PRIO),
                states = mapOf(WidgetId.HIGH_PRIO to WidgetState(loading = false, error = WidgetError.OFFLINE)),
            ),
        )
        composeRule.onNodeWithTag(DashboardTags.card(WidgetId.HIGH_PRIO), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(DashboardTags.error(WidgetId.HIGH_PRIO), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a reload keeps the high prio card with its earlier task`() {
        show(DashboardUiState(widgets = listOf(WidgetId.HIGH_PRIO), states = mapOf(WidgetId.HIGH_PRIO to WidgetState(one, loading = true))))
        composeRule.onNodeWithTag(DashboardTags.card(WidgetId.HIGH_PRIO), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(DashboardTags.task(task.id), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the layout editor lists an empty high prio widget as shown, in its stored place`() {
        val moves = mutableListOf<Pair<WidgetId, Int>>()
        val layout = layoutOf(WidgetId.INBOX, WidgetId.HIGH_PRIO, WidgetId.TODAY)
        val state =
            DashboardUiState(
                widgets = layout.shown(),
                states = mapOf(WidgetId.HIGH_PRIO to WidgetState(empty, loading = false)),
                layout = layout,
                layoutLoaded = true,
                customizing = true,
            )
        show(state, DashboardActions(move = { widget, index -> moves += widget to index }))

        composeRule.onNodeWithTag(DashboardTags.card(WidgetId.HIGH_PRIO), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag(DashboardTags.LIST).performScrollToNode(hasTestTag(DashboardTags.slot(WidgetId.HIGH_PRIO)))
        composeRule.onNodeWithTag(DashboardTags.slot(WidgetId.HIGH_PRIO)).assertIsDisplayed()
        composeRule.onNodeWithTag(DashboardTags.slotVisible(WidgetId.HIGH_PRIO)).assertIsOn()
        val inbox = composeRule.onNodeWithTag(DashboardTags.slot(WidgetId.INBOX)).fetchSemanticsNode().boundsInRoot
        val highPrio = composeRule.onNodeWithTag(DashboardTags.slot(WidgetId.HIGH_PRIO)).fetchSemanticsNode().boundsInRoot
        val today = composeRule.onNodeWithTag(DashboardTags.slot(WidgetId.TODAY)).fetchSemanticsNode().boundsInRoot
        assertTrue(inbox.bottom <= highPrio.top && highPrio.bottom <= today.top)

        val actions =
            composeRule
                .onNodeWithTag(DashboardTags.slotVisible(WidgetId.HIGH_PRIO))
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
        assertEquals(listOf("Move up", "Move down"), actions.map { it.label })
        composeRule.runOnIdle { actions.single { it.label == "Move down" }.action() }
        assertEquals(listOf(WidgetId.HIGH_PRIO to 2), moves)
    }
}
