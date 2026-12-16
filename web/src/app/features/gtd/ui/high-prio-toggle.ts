import { inject, Injectable, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Api, getDashboardSummary, TaskPatchRequest, TaskResponse } from '../../../api/generated';
import { isTypingTarget } from '../../../shell/hotkeys';

/** More open high-prio tasks than this make the hint appear (SPEC.md §5.2). */
export const HIGH_PRIO_HINT_LIMIT = 3;

/** How long the hint stays (ms). */
export const HIGH_PRIO_HINT_DURATION_MS = 8000;

/** The hint shown when `count` open tasks are high prio now. */
export function highPrioHint(count: number): string {
  return $localize`:@@gtd.highPrio.hint:You now have ${count}:count: high-prio tasks. Are they all really above everything else?`;
}

/**
 * Whether a key press is the `P` shortcut toggling high prio (SPEC.md §5.3): a plain `p`, not
 * typed into a text field and not already handled.
 */
export function isHighPrioKey(event: KeyboardEvent): boolean {
  if (event.defaultPrevented || event.isComposing || event.repeat) return false;
  if (event.ctrlKey || event.metaKey || event.altKey) return false;
  return event.key.toLowerCase() === 'p' && !isTypingTarget(event.target);
}

/** The lists a task may not be high prio on: "not now" contradicts "above everything". */
export function canBeHighPrio(task: Pick<TaskResponse, 'list' | 'ticklerDate' | 'completedAt'>) {
  return task.list !== 'SOMEDAY' && !task.ticklerDate && !task.completedAt;
}

/**
 * Sets or clears the high prio flag of a task (`PATCH highPrio`) and, when setting it makes more
 * than {@link HIGH_PRIO_HINT_LIMIT} open high-prio tasks, shows the non-blocking hint (the flag
 * is set anyway). Used by task detail, Inbox processing and the `P` key in the lists.
 *
 * ```ts
 * await this.highPrio.toggle(task, (t, patch) => this.store.update(t, patch));
 * ```
 */
@Injectable({ providedIn: 'root' })
export class HighPrioToggle {
  private readonly snackBar = inject(MatSnackBar);
  private readonly api = inject(Api);
  /** The ids of the tasks whose flag is being saved right now. */
  private readonly saving = signal<ReadonlySet<string>>(new Set());

  /**
   * Whether the flag of the task `id` is being saved right now. Another write on that task would
   * send a stale version (412), so callers don't start one meanwhile (e.g. Inbox processing).
   */
  isSaving(id: string): boolean {
    return this.saving().has(id);
  }

  /**
   * Flips the flag of `task` with `update` (e.g. `TaskStore.update`). A task that cannot be high
   * prio (Someday, tickler, done) is left alone, and so is a task whose flag is still being saved
   * (a second `P` before the server answered). Resolves to the saved task, or `undefined` when
   * nothing changed or the update failed (the store rolled back; the HTTP layer shows the error).
   */
  async toggle(
    task: TaskResponse,
    update: (task: TaskResponse, patch: TaskPatchRequest) => Promise<TaskResponse>,
  ): Promise<TaskResponse | undefined> {
    const on = !task.highPrio;
    if (this.isSaving(task.id)) return undefined;
    if (on && !canBeHighPrio(task)) return undefined;
    this.saving.update((ids) => new Set(ids).add(task.id));
    let saved: TaskResponse;
    try {
      saved = await update(task, { highPrio: on });
    } catch {
      return undefined;
    } finally {
      this.saving.update((ids) => {
        const rest = new Set(ids);
        rest.delete(task.id);
        return rest;
      });
    }
    if (on) await this.hintAfterSet();
    return saved;
  }

  /**
   * Call after a task became high prio: counts the open high-prio tasks (all lists) and shows the
   * hint when there are more than {@link HIGH_PRIO_HINT_LIMIT}. A failed count shows nothing.
   */
  async hintAfterSet(): Promise<void> {
    let count: number;
    try {
      const summary = await this.api.invoke(getDashboardSummary, {
        sections: 'highPrio',
        limit: 1,
      });
      count = summary.highPrio?.total ?? 0;
    } catch {
      return;
    }
    if (count <= HIGH_PRIO_HINT_LIMIT) return;
    this.snackBar.open(highPrioHint(count), $localize`:@@gtd.highPrio.hintOk:OK`, {
      duration: HIGH_PRIO_HINT_DURATION_MS,
    });
  }
}
