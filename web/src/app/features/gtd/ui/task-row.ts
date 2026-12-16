import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { ContextResponse, ProjectResponse, TaskResponse } from '../../../api/generated';
import { localDate } from '../data/dates';
import { HighPrioBadge } from './high-prio-badge';
import { isHighPrioKey } from './high-prio-toggle';
import { energyLabel, estimateLabel } from './labels';

/** How a due date relates to today. */
type DueState = 'overdue' | 'today' | 'later';

/**
 * One task in a list: a completion checkbox, the title (opens the task), the high prio badge and
 * chips for its contexts, energy, estimate, due date and project. Purely presentational: the view passes the
 * contexts and projects (e.g. `contextStore.byId()`) and handles the outputs. `P` while the row has
 * focus (its checkbox or title) asks to toggle high prio (`togglePrio`).
 *
 * ```html
 * <app-task-row [task]="task" [contexts]="contexts.byId()" [projects]="projects.byId()"
 *               (toggleDone)="store.complete($event)" (open)="openDetail($event)" />
 * ```
 */
@Component({
  selector: 'app-task-row',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, HighPrioBadge],
  templateUrl: './task-row.html',
  styleUrl: './task-row.scss',
  host: { '(keydown)': 'onKeydown($event)' },
})
export class TaskRow {
  readonly task = input.required<TaskResponse>();
  /** Contexts by id, to show the task's context names. */
  readonly contexts = input<ReadonlyMap<string, ContextResponse>>(new Map());
  /** Projects by id, to show the task's project title. */
  readonly projects = input<ReadonlyMap<string, ProjectResponse>>(new Map());
  /** Whether to show the project chip (off inside a project's own view). */
  readonly showProject = input(true);
  /** Today's ISO date, for overdue/today due dates. */
  readonly today = input(localDate());

  /** The checkbox was clicked: complete the task, or reopen it when it is done. */
  readonly toggleDone = output<TaskResponse>();
  /** The title was clicked. */
  readonly open = output<TaskResponse>();
  /** `P` was pressed while the row had focus: set or clear high prio (SPEC.md §5.3). */
  readonly togglePrio = output<TaskResponse>();

  protected readonly done = computed(() => Boolean(this.task().completedAt));
  protected readonly taskContexts = computed(() =>
    this.task()
      .contextIds.map((id) => this.contexts().get(id))
      .filter((context): context is ContextResponse => context !== undefined),
  );
  protected readonly project = computed(() => {
    const id = this.task().projectId;
    return id && this.showProject() ? this.projects().get(id) : undefined;
  });
  protected readonly energy = computed(() => {
    const energy = this.task().energy;
    return energy ? energyLabel(energy) : undefined;
  });
  protected readonly estimate = computed(() => {
    const minutes = this.task().timeEstimateMin;
    return minutes == null ? undefined : estimateLabel(minutes);
  });
  protected readonly due = computed((): DueState | undefined => {
    const due = this.task().dueDate;
    if (!due) return undefined;
    if (this.done()) return 'later';
    if (due < this.today()) return 'overdue';
    return due === this.today() ? 'today' : 'later';
  });

  protected onKeydown(event: KeyboardEvent): void {
    if (!isHighPrioKey(event)) return;
    // Handled here: page shortcuts (e.g. the Inbox's `P` = process) must not run as well.
    event.preventDefault();
    this.togglePrio.emit(this.task());
  }

  protected completeLabel(title: string): string {
    return $localize`:@@gtd.row.complete:Complete “${title}:title:”`;
  }

  protected reopenLabel(title: string): string {
    return $localize`:@@gtd.row.reopen:Reopen “${title}:title:”`;
  }
}
