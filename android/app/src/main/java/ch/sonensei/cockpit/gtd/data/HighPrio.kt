package ch.sonensei.cockpit.gtd.data

import ch.sonensei.cockpit.core.network.generated.apis.DashboardApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** More open high-prio tasks than this make the clients show a non-blocking hint (SPEC.md §5.2). */
const val HIGH_PRIO_HINT_THRESHOLD = 3

/**
 * [tasks] with the high-prio ones first, oldest `highPrioSince` first (SPEC.md §5.3); the rest keep their order (the
 * sort is stable), so a list sorted by "New today" before stays sorted that way after them.
 */
fun highPrioFirst(tasks: List<GtdTask>): List<GtdTask> = tasks.sortedWith(compareBy(nullsLast()) { it.highPrioSince })

/**
 * The number of open high-prio tasks the "more than 3" hint names (SPEC.md §5.2), if it should be shown: after setting
 * the flag, [count] is asked and a value above [HIGH_PRIO_HINT_THRESHOLD] is returned; `null` means no hint.
 */
suspend fun highPrioHint(count: suspend () -> Int?): Int? = count()?.takeIf { it > HIGH_PRIO_HINT_THRESHOLD }

/** Counts the open high-prio tasks of any list, for the hint after setting the flag. */
fun interface HighPrioCounter {
    /** The count, or `null` when it cannot be had (offline, an error): then no hint is shown. */
    suspend fun openHighPrioCount(): Int?
}

/** [HighPrioCounter] through the dashboard summary's `highPrio` section, whose `total` counts all of them. */
@Singleton
class DashboardHighPrioCounter
    @Inject
    constructor(
        private val api: DashboardApi,
    ) : HighPrioCounter {
        override suspend fun openHighPrioCount(): Int? =
            try {
                body(api.getDashboardSummary(limit = 1, sections = "highPrio")).highPrio?.total
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best effort: the hint is only a nudge, a failure to count must not turn a saved change into an error.
                null
            }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class HighPrioModule {
    @Binds
    abstract fun counter(counter: DashboardHighPrioCounter): HighPrioCounter

    companion object {
        @Provides
        fun dashboardApi(retrofit: Retrofit): DashboardApi = retrofit.create(DashboardApi::class.java)
    }
}
