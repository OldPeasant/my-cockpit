import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, signal, viewChild } from '@angular/core';
import {
  completeTask,
  deleteTask,
  getReviewNextActions,
  moveTask,
  TaskResponse,
} from '../../../api/generated';
import { etag } from '../../gtd/data';
import { HighPrioBlock } from './high-prio-block';
import { StepList } from './step-list';

/** A next action of the step, `stale` when it was not changed for more than 30 days. */
export type ReviewNextAction = TaskResponse & { readonly stale: boolean };

/**
 * Step 6: first the "High prio" block ({@link HighPrioBlock}), then every open next action, stale ones (> 30 days unchanged) first and marked — done, keep,
 * someday, or delete. One load feeds both parts; a task in both stays in sync.
 */
@Component({
  selector: 'app-review-next-actions-step',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, HighPrioBlock],
  styleUrl: './steps.scss',
  template: `
    <app-review-high-prio-block
      [tasks]="highPrio()"
      [failed]="failed()"
      (retry)="load()"
      (completed)="drop($event)"
      (unflagged)="unflagged($event)"
    />
    <p class="status" role="status">{{ status() }}</p>
    @if (loaded()) {
      <ul class="items">
        @for (task of items(); track task.id) {
          <li class="item" [class.stale]="task.stale">
            <div class="what">
              <span class="title">{{ task.title }}</span>
              @if (task.stale) {
                <span class="meta">
                  <span class="flag" i18n="@@review.next.staleFlag">Stale</span>
                  <span i18n="@@review.next.unchangedSince"
                    >unchanged since {{ task.updatedAt | date: 'mediumDate' }}</span
                  >
                </span>
              }
            </div>
            <div class="choices" role="group" [attr.aria-label]="task.title">
              <button
                type="button"
                class="choice"
                [disabled]="busy().has(task.id)"
                (click)="done(task)"
                i18n="@@review.next.done"
              >
                Done
              </button>
              <button
                type="button"
                class="choice"
                [disabled]="busy().has(task.id)"
                (click)="keep(task)"
                i18n="@@review.keep"
              >
                Keep
              </button>
              <button
                type="button"
                class="choice"
                [disabled]="busy().has(task.id)"
                (click)="someday(task)"
                i18n="@@review.toSomeday"
              >
                Someday
              </button>
              <button
                type="button"
                class="choice danger"
                [disabled]="busy().has(task.id)"
                (click)="remove(task)"
                i18n="@@review.delete"
              >
                Delete
              </button>
            </div>
          </li>
        } @empty {
          <li class="empty" i18n="@@review.next.empty">No next actions.</li>
        }
      </ul>
    } @else if (failed()) {
      <div role="alert">
        <p class="empty" i18n="@@review.loadError">This step could not be loaded.</p>
        <button type="button" class="choice" (click)="load()" i18n="@@review.retry">
          Try again
        </button>
      </div>
    } @else {
      <p class="empty" i18n="@@review.loading">Loading…</p>
    }
  `,
})
export class NextActionsStep extends StepList<ReviewNextAction> {
  /** The tasks of the High prio block, from the same load as the next actions. */
  protected readonly highPrio = signal<readonly TaskResponse[] | undefined>(undefined);
  private readonly block = viewChild.required(HighPrioBlock);

  protected async fetch(): Promise<ReviewNextAction[]> {
    const { items, highPrio } = await this.api.invoke(getReviewNextActions, { olderThanDays: 30 });
    this.highPrio.set(highPrio ?? []);
    return items.map(({ task, stale }) => ({ ...task, stale }));
  }

  /** Keeps the copy of a task unflagged in the High prio block current (its new version). */
  protected unflagged(task: TaskResponse): void {
    const current = this.items().find((item) => item.id === task.id);
    if (current) this.replace({ ...task, stale: current.stale });
  }

  /** Runs `action` on `task`; when the task leaves the list, it leaves the High prio block too. */
  private async leave(task: ReviewNextAction, status: string, action: () => Promise<unknown>) {
    let removed = false;
    await this.decide(task, status, async () => {
      await action();
      removed = true;
    });
    if (removed) this.block().drop(task.id);
  }

  protected done(task: ReviewNextAction): void {
    void this.leave(
      task,
      $localize`:@@review.next.completed:Completed “${task.title}:title:”.`,
      () => this.api.invoke(completeTask, { id: task.id, 'If-Match': etag(task.version) }),
    );
  }

  protected keep(task: ReviewNextAction): void {
    void this.decide(task, $localize`:@@review.kept:Kept “${task.title}:title:”.`);
  }

  protected someday(task: ReviewNextAction): void {
    void this.leave(
      task,
      $localize`:@@review.movedSomeday:Moved “${task.title}:title:” to Someday.`,
      () =>
        this.api.invoke(moveTask, {
          id: task.id,
          'If-Match': etag(task.version),
          body: { list: 'SOMEDAY' },
        }),
    );
  }

  protected remove(task: ReviewNextAction): void {
    void this.leave(
      task,
      $localize`:@@review.deleted:Moved “${task.title}:title:” to the trash.`,
      () => this.api.invoke(deleteTask, { id: task.id, 'If-Match': etag(task.version) }),
    );
  }
}
