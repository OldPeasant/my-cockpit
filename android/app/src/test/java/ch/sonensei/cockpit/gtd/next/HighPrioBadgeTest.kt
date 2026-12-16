package ch.sonensei.cockpit.gtd.next

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** The high-prio badge itself, its label and age, and its place under the title of a Next/Today row (and-high-prio-badge). */
@RunWith(AndroidJUnit4::class)
class HighPrioBadgeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val today = LocalDate.of(2026, 10, 20)

    /** Noon of the day [days] before [today] in the device zone, the zone the badge counts days in. */
    private fun since(days: Long): Instant =
        today
            .minusDays(days)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()

    private val plain = GtdTask(id(1), "Water the plants", TaskList.NEXT, 0, 1)

    private fun flagged(days: Long) = GtdTask(id(2), "File the tax return", TaskList.NEXT, 1, 1, highPrioSince = since(days))

    private fun badge(task: GtdTask) = composeRule.onNodeWithTag(HighPrioTags.badge(task.id), useUnmergedTree = true)

    private fun showBadge(task: GtdTask) = composeRule.setContent { CockpitTheme { HighPrioBadge(task, today) } }

    @Test
    fun `a high-prio task shows the label and its age in days`() {
        val task = flagged(12)
        showBadge(task)
        badge(task).assertIsDisplayed().assertContentDescriptionEquals("High prio · 12 days")
    }

    @Test
    fun `one day old reads 1 day, singular`() {
        val task = flagged(1)
        showBadge(task)
        badge(task).assertContentDescriptionEquals("High prio · 1 day")
    }

    @Test
    fun `flagged today reads today`() {
        val task = flagged(0)
        showBadge(task)
        badge(task).assertContentDescriptionEquals("High prio · today")
    }

    @Test
    fun `a flag dated in the future (clock behind) reads today, never a negative age`() {
        val task = flagged(-3)
        showBadge(task)
        badge(task).assertContentDescriptionEquals("High prio · today")
    }

    @Test
    fun `a task that is not high prio shows no badge`() {
        showBadge(plain)
        badge(plain).assertDoesNotExist()
        composeRule.onNodeWithText("High prio", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "de")
    fun `German label and plural`() {
        val task = flagged(12)
        val one = flagged(1).copy(id = id(3))
        val fresh = flagged(0).copy(id = id(4))
        composeRule.setContent {
            CockpitTheme {
                Column {
                    HighPrioBadge(task, today)
                    HighPrioBadge(one, today)
                    HighPrioBadge(fresh, today)
                }
            }
        }
        badge(task).assertContentDescriptionEquals("Hohe Priorität · 12 Tage")
        badge(one).assertContentDescriptionEquals("Hohe Priorität · 1 Tag")
        badge(fresh).assertContentDescriptionEquals("Hohe Priorität · seit heute")
    }

    @Test
    fun `TaskHeadline shows only the title for a normal task and title plus badge for a high-prio one`() {
        val task = flagged(12)
        composeRule.setContent {
            CockpitTheme {
                Column {
                    TaskHeadline(plain, today) { Text(plain.title) }
                    TaskHeadline(task, today) { Text(task.title) }
                }
            }
        }
        composeRule.onNodeWithText(plain.title).assertIsDisplayed()
        badge(plain).assertDoesNotExist()
        composeRule.onNodeWithText(task.title).assertIsDisplayed()
        badge(task).assertIsDisplayed()
    }

    @Test
    fun `a Next row shows the badge under the title, counted from the row's today`() {
        val task = flagged(12)
        composeRule.setContent {
            CockpitTheme { TaskRow(task, emptyMap(), today, readOnly = false, onComplete = {}) }
        }
        badge(task).assertIsDisplayed().assertContentDescriptionEquals("High prio · 12 days")
        val title = composeRule.onNodeWithText(task.title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val badgeBounds = badge(task).fetchSemanticsNode().boundsInRoot
        assertTrue("badge below the title: $badgeBounds / $title", badgeBounds.top >= title.bottom - 1f)
        val row = composeRule.onNodeWithTag(TaskListTags.row(task.id)).fetchSemanticsNode().boundsInRoot
        assertTrue("badge inside the row: $badgeBounds in $row", badgeBounds.bottom <= row.bottom + 1f)
    }

    @Test
    fun `a Next row of a normal task shows no badge`() {
        composeRule.setContent {
            CockpitTheme { TaskRow(plain, emptyMap(), today, readOnly = false, onComplete = {}) }
        }
        composeRule.onNodeWithTag(TaskListTags.row(plain.id)).assertIsDisplayed()
        badge(plain).assertDoesNotExist()
    }

    @Test
    fun `the badge tag is per task`() {
        assertEquals("task-high-prio-${id(7)}", HighPrioTags.badge(id(7)))
    }
}
