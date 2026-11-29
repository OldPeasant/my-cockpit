package ch.sonensei.cockpit.gtd.task

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.LocalFabClearance
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The create form ([TaskCreateRoute]) and the list screens' "Add" button ([AddToListFrame]). */
@RunWith(AndroidJUnit4::class)
class TaskCreateContentTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val unrelated = GtdTask(UUID.fromString("00000000-0000-7000-8000-000000000001"), "Unrelated", TaskList.NEXT, 0, version = 1)
    private val source = FakeTaskDetailSource(TaskDetail(unrelated))
    private val vm = TaskDetailViewModel(source, flowOf(emptyList()), flowOf(emptyList()), flowOf(null))
    private var closed = 0

    private fun form(list: TaskList) {
        composeRule.setContent { CockpitTheme { TaskCreateRoute(list, close = { closed++ }, viewModel = vm) } }
        composeRule.waitForIdle()
    }

    @Test
    fun `the create form shows the fields and none of an existing task's actions`() {
        form(TaskList.NEXT)
        composeRule.onNodeWithText("New task").assertIsDisplayed()
        composeRule.onNodeWithTag(TaskDetailTags.TITLE_INPUT).assertExists()
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).assertIsDisplayed()
        composeRule.onNodeWithTag(TaskDetailTags.CANCEL).assertIsDisplayed()
        composeRule.onNodeWithTag(TaskDetailListTags.list(TaskList.NEXT)).assertExists()
        listOf(
            TaskDetailTags.COMPLETE,
            TaskDetailTags.REOPEN,
            TaskDetailTags.DELETE,
            TaskDetailTags.MORE,
            TaskDetailTags.EDIT,
            TaskDetailTags.ADD_ITEM_INPUT,
            TaskDetailTags.TO_REFERENCE,
            TaskDetailTags.TO_CALENDAR,
            TaskDetailTags.LOADING,
            TaskDetailListTags.TICKLER,
        ).forEach { composeRule.onNodeWithTag(it).assertDoesNotExist() }
        assertTrue(vm.uiState.value.creating)
    }

    @Test
    fun `cancel closes the form and creates nothing`() {
        form(TaskList.SOMEDAY)
        composeRule.onNodeWithTag(TaskDetailTags.CANCEL).performClick()
        composeRule.waitForIdle()
        assertEquals(1, closed)
        assertTrue(source.creates.isEmpty())
    }

    @Test
    fun `saving creates the task on the preset list and closes the form`() {
        form(TaskList.SOMEDAY)
        composeRule.onNodeWithTag(TaskDetailTags.TITLE_INPUT).performTextReplacement("Learn the cello")
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        composeRule.waitForIdle()
        val (_, draft) = source.creates.single()
        assertEquals("Learn the cello", draft.title)
        assertEquals(TaskList.SOMEDAY, draft.targetList)
        assertEquals(1, closed)
    }

    @Test
    fun `offline saving keeps the form open and says so`() {
        source.createResult = TaskResult.Offline
        form(TaskList.NEXT)
        composeRule.onNodeWithTag(TaskDetailTags.TITLE_INPUT).performTextReplacement("Call the plumber")
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("new tasks can only be saved online", substring = true).assertIsDisplayed()
        assertEquals(0, closed)
        assertEquals(
            "Call the plumber",
            vm.uiState.value.draft!!
                .title,
        )
    }

    @Test
    fun `the Add button names its list and gives the content the clearance of both buttons`() {
        val labels =
            mapOf(
                TaskList.NEXT to "Add next action",
                TaskList.WAITING to "Add waiting for",
                TaskList.SCHEDULED to "Add scheduled task",
                TaskList.SOMEDAY to "Add someday idea",
            )
        var clearance: Dp = 0.dp
        var adds = 0
        val current = mutableStateOf(TaskList.NEXT)
        composeRule.setContent {
            CockpitTheme {
                CompositionLocalProvider(LocalFabClearance provides 80.dp) {
                    AddToListFrame(current.value, onAdd = { adds++ }) { clearance = LocalFabClearance.current }
                }
            }
        }
        labels.forEach { (list, label) ->
            current.value = list
            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription(label).assertIsDisplayed()
        }
        assertEquals(152.dp, clearance)
        composeRule.onNodeWithTag(TaskCreateTags.FAB).performClick()
        assertEquals(1, adds)
    }

    @Test
    fun `AddToList outside a Hilt activity shows the button but opens nothing`() {
        composeRule.setContent { CockpitTheme { AddToList(TaskList.WAITING) {} } }
        composeRule.onNodeWithContentDescription("Add waiting for").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TaskCreateTags.DIALOG).assertDoesNotExist()
    }
}
