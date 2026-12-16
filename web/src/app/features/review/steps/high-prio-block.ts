import { ChangeDetectionStrategy, Component, output } from '@angular/core';
import {
  completeTask,
  getReviewNextActions,
  TaskResponse,
  updateTask,
} from '../../../api/generated';
import { etag } from '../../gtd/data';
import { HighPrioBadge } from '../../gtd/ui';
import { StepList } from './step-list';

/**
 * The "High prio" block at the start of step 6 (SPEC.md §8.6): each open high-prio task of any list
 * with the age of its flag, and "Still high prio?" — keep, unflag, or done.
 */
@Component({
  selector: 'app-review-high-prio-block',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [HighPrioBadge],
  styleUrl: './steps.scss',
  styles: `
    .high-prio {
      margin-bottom: var(--app-space-5);
    }

    h3 {
      margin: 0 0 var(--app-space-2);
      font: var(--mat-sys-title-medium);
    }

    .meta {
      align-items: center;
    }
  `,
  template: `
    <section class="high-prio" aria-labelledby="review-high-prio-heading">
      <h3 id="review-high-prio-heading" i18n="@@review.highPrio.heading">High prio</h3>
      <p class="status" role="status">{{ status() }}</p>
      @if (loaded()) {
        <ul class="items">
          @for (task of items(); track task.id) {
            <li class="item">
              <div class="what">
                <span class="title">{{ task.title }}</span>
                <span class="meta">
                  <app-high-prio-badge [since]="task.highPrioSince" />
                  <span i18n="@@review.highPrio.question">Still high prio?</span>
                </span>
              </div>
              <div class="choices" role="group" [attr.aria-label]="task.title">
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
                  (click)="unflag(task)"
                  i18n="@@review.highPrio.unflag"
                >
                  Unflag
                </button>
                <button
                  type="button"
                  class="choice"
                  [disabled]="busy().has(task.id)"
                  (click)="done(task)"
                  i18n="@@review.next.done"
                >
                  Done
                </button>
              </div>
            </li>
          } @empty {
            <li class="empty" i18n="@@review.highPrio.empty">No high-prio tasks.</li>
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
    </section>
  `,
})
export class HighPrioBlock extends StepList<TaskResponse> {
  /** A task was completed here (it leaves the Next Actions part too). */
  readonly completed = output<string>();

  protected async fetch(): Promise<readonly TaskResponse[]> {
    const { highPrio } = await this.api.invoke(getReviewNextActions, { olderThanDays: 30 });
    return highPrio ?? [];
  }

  protected keep(task: TaskResponse): void {
    void this.decide(task, $localize`:@@review.kept:Kept “${task.title}:title:”.`);
  }

  protected unflag(task: TaskResponse): void {
    void this.decide(
      task,
      $localize`:@@review.highPrio.unflagged:“${task.title}:title:” is no longer high prio.`,
      () =>
        this.api.invoke(updateTask, {
          id: task.id,
          'If-Match': etag(task.version),
          body: { highPrio: false },
        }),
    );
  }

  protected async done(task: TaskResponse): Promise<void> {
    let completed = false;
    await this.decide(
      task,
      $localize`:@@review.next.completed:Completed “${task.title}:title:”.`,
      async () => {
        await this.api.invoke(completeTask, { id: task.id, 'If-Match': etag(task.version) });
        completed = true;
      },
    );
    if (completed) this.completed.emit(task.id);
  }
}
