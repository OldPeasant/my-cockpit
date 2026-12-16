import { TaskResponse } from '../../../api/generated';

/** Whether `task` is open and flagged high prio (`highPrioSince` set; SPEC.md §5.2). */
export function isOpenHighPrio(task: TaskResponse): boolean {
  return !task.completedAt && !!task.highPrioSince;
}

/** Whether `task` came to Next from Scheduled on `today` (the user's local date). */
export function isNewToday(task: TaskResponse, today: string): boolean {
  return task.list === 'NEXT' && !task.completedAt && task.releasedOn === today;
}

/**
 * The display order of the GTD list views (SPEC.md §5.3): open high-prio tasks first, oldest
 * `highPrioSince` first; then the tasks new today ({@link isNewToday}); then the rest. Within the
 * last two groups (and among high-prio tasks flagged at the same time) `tasks` keep their order, so
 * the list's normal order still applies there. Pure: filtering stays with the caller, this only
 * reorders what it gets.
 */
export function highPrioFirst(tasks: readonly TaskResponse[], today: string): TaskResponse[] {
  const rank = (task: TaskResponse): number =>
    isOpenHighPrio(task) ? 0 : isNewToday(task, today) ? 1 : 2;
  return tasks
    .map((task, index) => ({ task, index, rank: rank(task) }))
    .sort(
      (a, b) =>
        a.rank - b.rank ||
        (a.rank === 0 ? sinceMillis(a.task) - sinceMillis(b.task) : 0) ||
        a.index - b.index,
    )
    .map(({ task }) => task);
}

/** `highPrioSince` as epoch milliseconds (the timestamps may differ in offset or precision). */
function sinceMillis(task: TaskResponse): number {
  return Date.parse(task.highPrioSince!);
}
