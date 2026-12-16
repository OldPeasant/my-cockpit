import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { localDate } from '../data/dates';

/** Whole calendar days from the local date of `since` (an ISO timestamp) to `today` (ISO date). */
export function highPrioDays(since: string, today: string): number {
  const [year, month, day] = localDate(new Date(since)).split('-').map(Number);
  const [toYear, toMonth, toDay] = today.split('-').map(Number);
  const days = Math.round(
    (Date.UTC(toYear, toMonth - 1, toDay) - Date.UTC(year, month - 1, day)) / 86_400_000,
  );
  return Math.max(0, days);
}

/** The badge text with the age of the flag: `High prio · today`, `· 1 day`, `· 12 days` (SPEC.md §5.3). */
export function highPrioLabel(days: number): string {
  if (days <= 0) return $localize`:@@gtd.highPrio.today:High prio · today`;
  if (days === 1) return $localize`:@@gtd.highPrio.oneDay:High prio · 1 day`;
  return $localize`:@@gtd.highPrio.days:High prio · ${days}:days: days`;
}

/**
 * The high prio flag of a task: an icon plus the text label and the age of the flag, never color
 * only (SPEC.md §5.3). Shows nothing without `since`.
 *
 * ```html
 * <app-high-prio-badge [since]="task.highPrioSince" [today]="today" />
 * ```
 */
@Component({
  selector: 'app-high-prio-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (label(); as label) {
      <span class="badge">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path
            d="M6 18.4 12 12.4l6 6 1.4-1.4L12 9.6 4.6 17zM6 12.4l6-6 6 6 1.4-1.4L12 3.6 4.6 11z"
          />
        </svg>
        {{ label }}
      </span>
    }
  `,
  styles: `
    :host {
      display: inline-flex;
    }

    .badge {
      display: inline-flex;
      align-items: center;
      gap: var(--app-space-1);
      padding: 0 var(--app-space-2) 0 var(--app-space-1);
      border-radius: var(--mat-sys-corner-full);
      background: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
      font: var(--mat-sys-label-small);
      font-weight: 600;
      line-height: 20px;
      white-space: nowrap;
    }

    svg {
      width: 14px;
      height: 14px;
      fill: currentcolor;
    }
  `,
})
export class HighPrioBadge {
  /** When the flag was set (`highPrioSince`); no badge while it is unset. */
  readonly since = input<string | null | undefined>();
  /** Today's ISO date, for the age. */
  readonly today = input(localDate());

  protected readonly label = computed(() => {
    const since = this.since();
    return since ? highPrioLabel(highPrioDays(since, this.today())) : undefined;
  });
}
