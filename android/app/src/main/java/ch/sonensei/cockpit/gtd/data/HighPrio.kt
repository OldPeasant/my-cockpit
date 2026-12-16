package ch.sonensei.cockpit.gtd.data

/** More open high-prio tasks than this make the clients show a non-blocking hint (SPEC.md §5.2). */
const val HIGH_PRIO_HINT_THRESHOLD = 3

/**
 * [tasks] with the high-prio ones first, oldest `highPrioSince` first (SPEC.md §5.3); the rest keep their order (the
 * sort is stable), so a list sorted by "New today" before stays sorted that way after them.
 */
fun highPrioFirst(tasks: List<GtdTask>): List<GtdTask> = tasks.sortedWith(compareBy(nullsLast()) { it.highPrioSince })
