package ch.sonensei.cockpit.gtd.next

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.sonensei.cockpit.R
import ch.sonensei.cockpit.gtd.data.GtdTask
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Test tag of a task's high-prio badge. */
object HighPrioTags {
    fun badge(id: UUID) = "task-high-prio-$id"
}

/** Whole days [since] (in [zone]) lies before [today]; never negative (a clock running behind counts as today). */
fun highPrioAgeDays(
    since: Instant,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): Int =
    ChronoUnit.DAYS
        .between(since.atZone(zone).toLocalDate(), today)
        .coerceIn(0, Int.MAX_VALUE.toLong())
        .toInt()

/**
 * The high-prio badge of [task] (SPEC.md §5.3 "High prio display"): an icon plus "High prio · 12 days", so it is never
 * conveyed by color only. Shows nothing when the task is not high prio.
 */
@Composable
fun HighPrioBadge(
    task: GtdTask,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val since = task.highPrioSince ?: return
    HighPrioBadge(task.id, since, today, modifier)
}

/** The high-prio badge of the task [id], flagged [since]; for lists of other task shapes (the dashboard). */
@Composable
fun HighPrioBadge(
    id: UUID,
    since: Instant,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val days = highPrioAgeDays(since, today)
    val label = stringResource(R.string.tasks_high_prio)
    val age =
        when (days) {
            0 -> stringResource(R.string.tasks_high_prio_today)
            else -> pluralStringResource(R.plurals.tasks_high_prio_days, days, days)
        }
    val text = stringResource(R.string.tasks_high_prio_badge, label, age)
    val color = MaterialTheme.colorScheme.error
    Row(
        modifier.testTag(HighPrioTags.badge(id)).clearAndSetSemantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.PriorityHigh, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.padding(start = 4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

/** A row's headline: the title of [task] and, below it, its [HighPrioBadge] when it is high prio. */
@Composable
fun TaskHeadline(
    task: GtdTask,
    today: LocalDate,
    title: @Composable () -> Unit,
) {
    if (!task.highPrio) {
        title()
        return
    }
    Column {
        title()
        HighPrioBadge(task, today, Modifier.padding(top = 2.dp))
    }
}
