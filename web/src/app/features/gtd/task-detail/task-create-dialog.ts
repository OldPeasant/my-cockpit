import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { firstValueFrom } from 'rxjs';
import { TaskResponse } from '../../../api/generated';
import { isTypingTarget } from '../../../shell/hotkeys';
import { PageShortcuts } from '../../../shell/page-shortcuts';
import { TaskDetail } from './task-detail';
import { AddableList } from './task-draft';

export interface TaskCreateData {
  /** The list the new task starts on (it can still be changed in the form). */
  readonly list: AddableList;
}

/**
 * The task form in create mode, in a dialog. Closes with the created task, or with nothing when
 * cancelled (Cancel, the close button or Escape; unsaved input is confirmed first).
 */
@Component({
  selector: 'app-task-create-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [TaskDetail],
  template: `<app-task-detail
    [createIn]="data.list"
    (created)="ref.close($event)"
    (closed)="ref.close()"
  />`,
})
export class TaskCreateDialog {
  protected readonly data = inject<TaskCreateData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<TaskCreateDialog, TaskResponse>>(MatDialogRef);
  private readonly detail = viewChild.required(TaskDetail);

  constructor() {
    // Escape the form didn't handle (focus outside it) takes the same path as Cancel.
    this.ref
      .keydownEvents()
      .pipe(takeUntilDestroyed())
      .subscribe((event) => {
        if (event.key !== 'Escape' || event.defaultPrevented) return;
        event.preventDefault();
        this.detail().close();
      });
  }
}

/** Opens the task form in create mode on `list`; resolves to the created task, if any. */
export function openTaskCreate(
  dialog: MatDialog,
  list: AddableList,
): Promise<TaskResponse | undefined> {
  const ref = dialog.open<TaskCreateDialog, TaskCreateData, TaskResponse>(TaskCreateDialog, {
    data: { list },
    width: '960px',
    maxWidth: '95vw',
    maxHeight: '92vh',
    // The form handles Escape itself (it confirms dropping typed input); the opener restores focus.
    disableClose: true,
    restoreFocus: false,
    // The form focuses its title; Material would otherwise focus the first button (Close).
    autoFocus: false,
    ariaLabelledBy: 'td-new-heading',
  });
  return firstValueFrom(ref.afterClosed());
}

/** The button labels and accessible names per list. */
const ADD_LABELS: Readonly<
  Record<Exclude<AddableList, 'INBOX'>, { readonly text: string; readonly name: string }>
> = {
  NEXT: {
    text: $localize`:@@gtd.add.next:+ Next action`,
    name: $localize`:@@gtd.add.nextName:Add a next action`,
  },
  WAITING: {
    text: $localize`:@@gtd.add.waiting:+ Waiting for`,
    name: $localize`:@@gtd.add.waitingName:Add a task you are waiting for`,
  },
  SCHEDULED: {
    text: $localize`:@@gtd.add.scheduled:+ Scheduled`,
    name: $localize`:@@gtd.add.scheduledName:Add a scheduled task`,
  },
  SOMEDAY: {
    text: $localize`:@@gtd.add.someday:+ Someday`,
    name: $localize`:@@gtd.add.somedayName:Add a someday/maybe task`,
  },
};

/** Shown in the `?` overview while a list with the button is open. */
const ADD_SHORTCUT_TITLE = $localize`:@@gtd.add.shortcutsTitle:Task lists`;
const ADD_SHORTCUT = $localize`:@@gtd.add.shortcut:Add a task to this list`;

/** Whether a key press is the `N` hotkey: no modifier, not typing text, no dialog open. */
export function isAddHotkey(event: KeyboardEvent, dialogOpen: boolean): boolean {
  if (event.defaultPrevented || event.isComposing || event.repeat || dialogOpen) return false;
  if (event.ctrlKey || event.metaKey || event.altKey || event.shiftKey) return false;
  if (event.key.toLowerCase() !== 'n') return false;
  return !isTypingTarget(event.target);
}

/**
 * The "Add" button of a GTD list (SPEC.md §5.3 "Add directly to a list"): opens the task form in
 * create mode with the list preset, also with the `N` key. `shown` tells whether a created task
 * is visible with the view's filter; when not, a short notice says so.
 *
 * `<app-add-task-button list="NEXT" [shown]="isShown" (added)="tasks.added($event)" />`
 */
@Component({
  selector: 'app-add-task-button',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button
      #button
      type="button"
      class="add-task"
      aria-keyshortcuts="N"
      [attr.aria-label]="labels().name"
      (click)="open()"
    >
      {{ labels().text }}
    </button>
    <span class="add-notice" role="status">
      @if (hidden()) {
        <ng-container i18n="@@gtd.add.hidden">Added, hidden by the filter.</ng-container>
      }
    </span>
  `,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 0.75rem;
      flex-wrap: wrap;
    }
    .add-task {
      font: inherit;
      font-weight: 600;
      padding: 0.35rem 0.85rem;
      border-radius: 999px;
      border: 1px solid currentColor;
      background: transparent;
      color: var(--mat-sys-primary, inherit);
      cursor: pointer;
    }
    .add-task:hover {
      background: color-mix(in srgb, currentColor 8%, transparent);
    }
    .add-task:focus-visible {
      outline: 2px solid var(--mat-sys-primary, currentColor);
      outline-offset: 2px;
    }
    .add-notice {
      font-size: 0.875rem;
      opacity: 0.8;
    }
  `,
  host: { '(document:keydown)': 'onKeydown($event)' },
})
export class AddTaskButton {
  private readonly dialog = inject(MatDialog);
  private readonly button = viewChild.required<ElementRef<HTMLButtonElement>>('button');

  readonly list = input.required<Exclude<AddableList, 'INBOX'>>();
  /** Whether `task` shows in the view (its filter); default: always. */
  readonly shown = input<(task: TaskResponse) => boolean>(() => true);
  /** A task was created (to show it in the view without a reload). */
  readonly added = output<TaskResponse>();

  protected readonly labels = computed(() => ADD_LABELS[this.list()]);
  /** The last task added doesn't match the view's filter. */
  protected readonly hidden = signal(false);
  private opening = false;

  constructor() {
    inject(PageShortcuts).register({
      title: ADD_SHORTCUT_TITLE,
      shortcuts: [{ keys: ['N'], description: ADD_SHORTCUT }],
    });
  }

  protected onKeydown(event: KeyboardEvent): void {
    if (!isAddHotkey(event, this.dialog.openDialogs.length > 0)) return;
    event.preventDefault();
    void this.open();
  }

  /** Opens the form; when a task was created, shows it, then focus goes back to the button. */
  async open(): Promise<void> {
    if (this.opening) return;
    this.opening = true;
    this.hidden.set(false);
    try {
      const task = await openTaskCreate(this.dialog, this.list());
      if (task) {
        this.added.emit(task);
        this.hidden.set(!this.shown()(task));
      }
    } finally {
      this.opening = false;
      this.button().nativeElement.focus();
    }
  }
}
