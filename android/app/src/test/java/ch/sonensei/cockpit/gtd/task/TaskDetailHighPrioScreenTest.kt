package ch.sonensei.cockpit.gtd.task

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.Locale
import java.util.UUID

/** The high prio switch on the task form and create form, and the "more than 3" snackbar (SPEC.md §5.2). */
@RunWith(AndroidJUnit4::class)
class TaskDetailHighPrioScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val since = Instant.parse("2026-11-02T08:30:00Z")
    private val plain = GtdTask(id(1), "Renew the passport", TaskList.NEXT, 0, version = 3)
    private val flagged = plain.copy(highPrioSince = since)
    private val hint4 = "You now have 4 high-prio tasks. Are they all really above everything else?"

    private fun switch() = composeRule.onNodeWithTag(TaskDetailTags.HIGH_PRIO_SWITCH).performScrollTo()

    private fun editing(
        task: GtdTask,
        count: Int? = null,
        answer: GtdTask? = null,
    ): Pair<FakeTaskDetailSource, TaskDetailViewModel> {
        val source = FakeTaskDetailSource(TaskDetail(task))
        answer?.let { source.updateResult = TaskResult.Ok(it) }
        val vm = TaskDetailViewModel(source, flowOf(emptyList()), flowOf(emptyList()), flowOf(null), highPrioCount = { count })
        vm.open(task.id)
        composeRule.setContent {
            CockpitTheme {
                val state = vm.uiState.collectAsStateWithLifecycle().value
                TaskDetailContent(state, TaskDetailCallbacks.of(vm))
            }
        }
        composeRule.onNodeWithTag(TaskDetailTags.EDIT).performClick()
        composeRule.waitForIdle()
        return source to vm
    }

    @Test
    fun `the switch shows the task's flag and toggling it saves highPrio with PATCH`() {
        val (source, _) = editing(plain, count = 4, answer = flagged.copy(version = 4))

        switch()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertIsOff()
            .performClick()
        switch().assertIsOn()
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        composeRule.waitForIdle()

        val (sent, patch) = source.updates.single()
        assertEquals(3L, sent.version)
        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(true))), patch)
        composeRule.onNodeWithText(hint4).assertIsDisplayed()
    }

    @Test
    fun `a flagged task opens with the switch on, and switching it off sends false without a hint`() {
        val (source, _) = editing(flagged, count = 9, answer = plain.copy(version = 4))

        switch().assertIsOn().performClick()
        switch().assertIsOff()
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        composeRule.waitForIdle()

        assertEquals(JsonObject(mapOf("highPrio" to JsonPrimitive(false))), source.updates.single().second)
        composeRule.onNodeWithText("high-prio tasks", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a save the server refuses at highPrio shows its problem at the switch`() {
        val (source, _) = editing(plain, count = 9)
        source.updateResult = TaskResult.Invalid(mapOf("highPrio" to REFUSED_TEXT), "Validation failed")

        switch().performClick()
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        composeRule.waitForIdle()

        // The form stays open: without the problem text the refused save would fail without any visible reason.
        switch().assertIsOn()
        composeRule.onNodeWithText(REFUSED_TEXT).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `on Someday the switch is off and cannot be used`() {
        editing(flagged)

        composeRule.onNodeWithTag(TaskDetailListTags.list(TaskList.SOMEDAY)).performScrollTo().performClick()
        composeRule.waitForIdle()

        switch().assertIsOff().assertIsNotEnabled()
    }

    @Test
    fun `a Someday task opens with the switch disabled`() {
        editing(plain.copy(list = TaskList.SOMEDAY))

        switch().assertIsOff().assertIsNotEnabled()
    }

    // --- create form ---

    private var closed = 0

    private fun createForm(
        count: Int?,
        created: GtdTask,
    ): FakeTaskDetailSource {
        val source = FakeTaskDetailSource(TaskDetail(plain))
        source.createResult = TaskResult.Ok(created)
        val vm = TaskDetailViewModel(source, flowOf(emptyList()), flowOf(emptyList()), flowOf(null), highPrioCount = { count })
        composeRule.setContent { CockpitTheme { TaskCreateRoute(TaskList.NEXT, close = { closed++ }, viewModel = vm) } }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TaskDetailTags.TITLE_INPUT).performTextReplacement("Book the dentist")
        switch().assertIsOff().performClick()
        composeRule.onNodeWithTag(TaskDetailTags.SAVE).performClick()
        return source
    }

    @Test
    fun `the create form sends the flag and shows the hint before it closes`() {
        val created = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1, highPrioSince = since)
        val source = createForm(count = 4, created = created)
        composeRule.waitForIdle()

        val (newId, draft) = source.creates.single()
        assertEquals(true, draft.createRequest(newId).highPrio)
        composeRule.onNodeWithText(hint4).assertIsDisplayed()
        assertEquals(0, closed)

        // The snackbar is long (as in the Inbox) and non-blocking: it outlasts a short one, and once it is gone, the form closes.
        composeRule.mainClock.advanceTimeBy(SHORT_SNACKBAR_GONE_MS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(hint4).assertIsDisplayed()
        assertEquals(0, closed)
        composeRule.mainClock.advanceTimeBy(SNACKBAR_GONE_MS)
        composeRule.waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun `the hint can be dismissed, which closes the create form at once`() {
        val created = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1, highPrioSince = since)
        createForm(count = 4, created = created)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(hint4).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(hint4).assertDoesNotExist()
        assertEquals(1, closed)
    }

    @Test
    fun `the create form without a hint closes at once`() {
        val created = GtdTask(id(7), "Book the dentist", TaskList.NEXT, 0, version = 1, highPrioSince = since)
        createForm(count = 3, created = created)
        composeRule.waitForIdle()

        assertEquals(1, closed)
        composeRule.onNodeWithText("high-prio tasks", substring = true).assertDoesNotExist()
    }

    // --- strings ---

    @Test
    fun `the hint names the count in English and German`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val english = localized(context, Locale.ENGLISH).resources
        val german = localized(context, Locale.GERMAN).resources

        assertEquals(hint4, english.getQuantityString(R.plurals.tasks_high_prio_hint, 4, 4))
        assertEquals(
            "Du hast jetzt 4 Aufgaben mit hoher Priorität. Stehen wirklich alle über allem anderen?",
            german.getQuantityString(R.plurals.tasks_high_prio_hint, 4, 4),
        )
        assertTrue(english.getQuantityString(R.plurals.tasks_high_prio_hint, 12, 12).startsWith("You now have 12 high-prio tasks."))
        assertEquals("High prio", english.getString(R.string.tasks_high_prio))
        assertEquals("Hohe Priorität", german.getString(R.string.tasks_high_prio))
    }

    private fun localized(
        context: Context,
        locale: Locale,
    ): Context = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })

    private companion object {
        /** Longer than a short snackbar (4 s) stays. */
        const val SHORT_SNACKBAR_GONE_MS = 6_000L

        /** Longer than a long snackbar (10 s) stays. */
        const val SNACKBAR_GONE_MS = 15_000L

        /** The server's field error for highPrio (wording of the server's TaskService). */
        const val REFUSED_TEXT = "is not allowed on the SOMEDAY list or in a tickler"
    }
}
