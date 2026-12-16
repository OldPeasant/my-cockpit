import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  ElementRef,
  inject,
  linkedSignal,
  signal,
  viewChild,
} from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Router, RouterLink } from '@angular/router';
import {
  ConvertToEventRequest,
  EventResponse,
  MoveTaskRequest,
  NoteResponse,
  TaskResponse,
} from '../../../api/generated';
import { isTypingTarget } from '../../../shell/hotkeys';
import { addDays, ContextStore, highPrioFirst, localDate, ProjectStore, TaskStore } from '../data';
import { askForCalendar, eventStartDay } from '../task-detail/to-calendar-dialog';
import {
  ContextChips,
  CreativityPicker,
  EnergyPicker,
  EstimatePicker,
  HighPrioToggle,
  TaskRow,
} from '../ui';
import {
  actionForKey,
  Clarification,
  clarificationOf,
  clarificationPatch,
  INBOX_ACTION_GROUPS,
  InboxAction,
  isPromptAction,
  PromptAction,
  usesProject,
} from './inbox-actions';

/** Value of the project choice "None". */
const NO_PROJECT = '';
/** Value of the project choice that creates a new project (never a project id, a UUID). */
const NEW_PROJECT = 'new';

/**
 * The Inbox (SPEC.md §5.3): the list of captured items and the processing mode, which shows one
 * item at a time with its attributes and the actions that move it out of the Inbox, all on the
 * keyboard (`P` starts processing, the action letters shown on the buttons, `Esc` goes back).
 * High prio is toggled with `P` on a focused row of the list, and in processing with the "High prio"
 * button or `P` on the current item (SPEC.md §5.3).
 */
@Component({
  selector: 'app-inbox-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, TaskRow, EnergyPicker, CreativityPicker, EstimatePicker, ContextChips],
  providers: [TaskStore],
  templateUrl: './inbox-page.html',
  styleUrls: ['./inbox-page.scss', './inbox-high-prio.scss'],
  host: { '(document:keydown)': 'onKeydown($event)' },
})
export class InboxPage {
  protected readonly tasks = inject(TaskStore);
  protected readonly contexts = inject(ContextStore);
  protected readonly projects = inject(ProjectStore);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly highPrio = inject(HighPrioToggle);

  protected readonly groups = INBOX_ACTION_GROUPS;
  protected readonly noProject = NO_PROJECT;
  protected readonly newProject = NEW_PROJECT;

  /** Whether the processing mode is shown (otherwise the list). */
  protected readonly processing = signal(false);
  /** Items whose action is running: they are no longer offered. */
  private readonly busy = signal<ReadonlySet<string>>(new Set());
  /** Items processed since the processing mode started, for the progress bar. */
  protected readonly processed = signal(0);
  /** The note the last "To reference" created, offered to open. */
  protected readonly lastNote = signal<NoteResponse | null>(null);
  /** The event the last "To calendar" created, offered to open in the calendar on its day. */
  protected readonly lastEvent = signal<MovedEvent | null>(null);
  /** The item whose "To calendar" dialog is open: the dialog owns the keys meanwhile. */
  private readonly asking = signal<string | null>(null);

  /** The Inbox: open high-prio items first, then in Inbox order ({@link highPrioFirst}). */
  protected readonly ordered = computed(() => highPrioFirst(this.tasks.items(), localDate()));
  /** The items still to process, in {@link ordered} order. */
  protected readonly queue = computed(() =>
    this.ordered().filter((task) => !this.busy().has(task.id)),
  );
  /**
   * The id of {@link current}: unlike it, it does not change when the item is refetched. While
   * processing, the item stays put as long as it is in the queue (an item flagged high prio
   * meanwhile does not replace it); only the next item is the first of the queue. Starting to
   * process and an action that failed set it explicitly ({@link startProcessing}, {@link run}).
   */
  private readonly currentId = linkedSignal<
    { readonly queue: readonly TaskResponse[]; readonly processing: boolean },
    string | undefined
  >({
    source: () => ({ queue: this.queue(), processing: this.processing() }),
    computation: ({ queue, processing }, previous) => {
      const pinned = previous?.value;
      if (processing && pinned !== undefined && queue.some((task) => task.id === pinned)) {
        return pinned;
      }
      return queue[0]?.id;
    },
  });
  /** The item being processed. */
  protected readonly current = computed<TaskResponse | undefined>(() => {
    const id = this.currentId();
    return this.queue().find((task) => task.id === id);
  });
  /** Percentage of the items processed since the processing mode started. */
  protected readonly progress = computed(() => {
    const done = this.processed();
    const total = done + this.queue().length;
    return total === 0 ? 100 : Math.round((done / total) * 100);
  });

  /**
   * The attributes the user set inline for the current item; reset when the next item comes up.
   * Only these are saved, so a concurrent change to the other fields is kept.
   */
  private readonly changes = linkedSignal<string | undefined, Partial<Clarification>>({
    source: this.currentId,
    computation: () => ({}),
  });
  /** The attributes shown for the current item: its own, with the inline changes over them. */
  protected readonly clarification = computed<Clarification>(() => ({
    ...clarificationOf(this.current()),
    ...this.changes(),
  }));
  /**
   * Projects created by "New project…" for an item whose move then failed, by item id: a retry
   * offers that project (and reuses it for the same name) instead of creating a second one.
   */
  private readonly createdProjects = new Map<
    string,
    { readonly id: string; readonly title: string }
  >();
  /** The project chosen inline for the current item (a project id, "None" or "New project…"). */
  private readonly projectChange = linkedSignal<string | undefined, string | undefined>({
    source: this.currentId,
    computation: () => undefined,
  });
  /** The name typed for "New project…". */
  protected readonly newProjectName = linkedSignal<string | undefined, string>({
    source: this.currentId,
    computation: () => '',
  });
  /**
   * The project choice shown: the user's, else "None". The only exceptions are projects the user
   * named: the one an earlier failed attempt created, or the open one captured with `#project`.
   */
  protected readonly projectChoice = computed(() => {
    const changed = this.projectChange();
    if (changed !== undefined) return changed;
    const task = this.current();
    if (!task) return NO_PROJECT;
    // Until the projects are loaded, keep the item's own project: an action must not clear it.
    if (!this.projects.loaded()) return task.projectId ?? NO_PROJECT;
    const open = this.openProjects();
    const created = this.createdProjects.get(task.id);
    if (created && open.some((project) => project.id === created.id)) return created.id;
    return open.find((project) => project.id === task.projectId)?.id ?? NO_PROJECT;
  });
  /** Whether "New project…" is chosen without a name: the actions that use the project wait. */
  protected readonly projectIncomplete = computed(
    () => this.projectChoice() === NEW_PROJECT && this.newProjectName().trim() === '',
  );
  /** Counts actions: only the latest may set or clear {@link lastNote} and {@link lastEvent}. */
  private runSeq = 0;
  /** The action waiting for its value (a date, a person, a project), if any. */
  protected readonly prompt = linkedSignal<string | undefined, PromptAction | null>({
    source: this.currentId,
    computation: () => null,
  });
  protected readonly promptDate = signal('');
  protected readonly promptText = signal('');

  protected readonly openProjects = computed(() =>
    this.projects.items().filter((project) => project.status === 'ACTIVE'),
  );
  protected readonly tomorrow = computed(() => addDays(localDate(), 1));
  protected readonly today = computed(() => localDate());
  /** Whether the prompt has what its action needs. */
  protected readonly promptValid = computed(() => {
    const action = this.prompt();
    if (action && !this.enabled(action)) return false;
    switch (action) {
      case 'schedule':
        return this.promptDate() !== '';
      case 'tickler':
        return this.promptDate() > this.today();
      default:
        return true;
    }
  });

  private readonly promptField = viewChild<ElementRef<HTMLElement>>('promptField');

  constructor() {
    void this.tasks.load({ list: 'INBOX' });
    void this.contexts.ensureLoaded();
    void this.projects.ensureLoaded();
    effect(() => this.promptField()?.nativeElement.focus());
  }

  protected startProcessing(): void {
    this.processed.set(0);
    this.lastNote.set(null);
    this.lastEvent.set(null);
    this.processing.set(true);
    // Start with the first item, whatever was pinned before.
    this.currentId.set(this.queue()[0]?.id);
  }

  protected stopProcessing(): void {
    this.processing.set(false);
  }

  protected updateClarification(change: Partial<Clarification>): void {
    this.changes.update((current) => ({ ...current, ...change }));
  }

  /** Chooses the project: an id, {@link NO_PROJECT} or {@link NEW_PROJECT}. */
  protected chooseProject(choice: string): void {
    this.projectChange.set(choice);
  }

  /** Whether `action` can run now: those that use the project wait for a new project's name. */
  protected enabled(action: InboxAction): boolean {
    return !(usesProject(action) && this.projectIncomplete());
  }

  /** Fetches the inbox again after a failed load. */
  protected retry(): void {
    void this.tasks.refresh();
  }

  protected open(task: TaskResponse): void {
    void this.router.navigate(['/tasks', task.id]);
  }

  protected complete(task: TaskResponse): void {
    this.tasks.complete(task).catch(ignore);
  }

  /** Sets or clears high prio of `task` (with the hint for more than 3), see {@link HighPrioToggle}. */
  protected togglePrio(task: TaskResponse): void {
    if (this.busy().has(task.id)) return;
    void this.highPrio.toggle(task, (t, patch) => this.tasks.update(t, patch));
  }

  /**
   * Runs `action` on the current item, or asks for its value first. Ignored while the item's high
   * prio flag is being saved: the action would write the item with a stale version (412).
   */
  protected choose(action: InboxAction): void {
    const task = this.current();
    if (!task || !this.enabled(action) || this.highPrio.isSaving(task.id)) return;
    if (action === 'calendar') {
      void this.toCalendar(task);
      return;
    }
    if (!isPromptAction(action)) {
      void this.run(action);
      return;
    }
    this.promptDate.set(action === 'schedule' || action === 'tickler' ? this.tomorrow() : '');
    this.promptText.set('');
    this.prompt.set(action);
  }

  protected confirmPrompt(event: Event): void {
    event.preventDefault();
    const action = this.prompt();
    if (action && this.promptValid()) void this.run(action);
  }

  protected cancelPrompt(): void {
    this.prompt.set(null);
  }

  /** Asks for the calendar and times, then converts `task` (if it is still the current item). */
  private async toCalendar(task: TaskResponse): Promise<void> {
    if (this.asking()) return;
    this.asking.set(task.id);
    let request: ConvertToEventRequest | undefined;
    try {
      request = await askForCalendar(this.dialog, { title: task.title });
    } finally {
      this.asking.set(null);
    }
    // Processing stopped, or the item left the Inbox (elsewhere) while the dialog was open.
    if (!request || !this.processing() || this.current()?.id !== task.id) return;
    void this.run('calendar', request);
  }

  protected onKeydown(event: KeyboardEvent): void {
    if (event.defaultPrevented || event.isComposing || event.repeat) return;
    if (event.ctrlKey || event.metaKey || event.altKey) return;
    const target = event.target;
    // Dialogs (capture, command palette) and form fields keep their keys.
    if (target instanceof Element && target.closest('.cdk-overlay-container')) return;
    if (event.key === 'Escape') {
      if (!this.processing()) return;
      event.preventDefault();
      if (this.prompt()) this.cancelPrompt();
      else this.stopProcessing();
      return;
    }
    if (isTypingTarget(target)) return;
    if (!this.processing()) {
      if (event.key.toLowerCase() === 'p' && this.tasks.items().length > 0) {
        event.preventDefault();
        this.startProcessing();
      }
      return;
    }
    if (this.prompt() || this.asking()) return;
    const current = this.current();
    if (current && event.key.toLowerCase() === 'p' && !event.repeat) {
      event.preventDefault();
      this.togglePrio(current);
      return;
    }
    const action = actionForKey(event.key);
    if (action && this.current()) {
      event.preventDefault();
      this.choose(action);
    }
  }

  /**
   * Saves the inline attributes (if changed), then runs the action. The item leaves the queue at
   * once; if the server refuses, it comes back (the error is shown by the HTTP layer).
   */
  private async run(action: InboxAction, toEvent?: ConvertToEventRequest): Promise<void> {
    const task = this.current();
    // Its high prio flag is being saved: running now would write a stale version (412).
    if (!task || this.highPrio.isSaving(task.id)) return;
    const changes = this.changes();
    const value = { date: this.promptDate(), text: this.promptText().trim() };
    const project = { choice: this.projectChoice(), name: this.newProjectName().trim() };
    this.prompt.set(null);
    const seq = ++this.runSeq;
    this.busy.update((ids) => new Set(ids).add(task.id));
    let failed = false;
    try {
      let note: NoteResponse | null = null;
      let event: MovedEvent | null = null;
      if (action === 'trash') {
        await this.tasks.remove(task);
      } else if (action === 'reference') {
        // A note has no GTD attributes: the inline changes are not saved.
        note = await this.tasks.convertToNote(task);
      } else if (action === 'calendar' && toEvent) {
        // An event has no GTD attributes either: the inline changes are not saved.
        event = movedEvent(await this.tasks.convertToEvent(task, toEvent));
      } else {
        const projectId = usesProject(action)
          ? await this.projectFor(task, project.choice, project.name)
          : task.projectId;
        const clarification = { ...clarificationOf(task), ...changes, projectId };
        const patch = clarificationPatch(task, clarification);
        const base = Object.keys(patch).length ? await this.tasks.update(task, patch) : task;
        await this.apply(action, base, value);
        // A project without a next step (e.g. a new one) gets the item as its next step. The item
        // has moved even when that fails: the project then stays stalled and the HTTP layer says why.
        const target = action === 'next' && projectId ? this.projects.find(projectId) : undefined;
        if (target?.stalled) await this.projects.setNextStep(target, task.id).catch(ignore);
      }
      this.createdProjects.delete(task.id);
      // The "Moved to ..." status describes only the latest action, whatever answers last.
      if (seq === this.runSeq) {
        this.lastNote.set(note);
        this.lastEvent.set(event);
      }
      this.processed.update((count) => count + 1);
    } catch {
      // Rolled back by the store; the HTTP layer shows the error.
      failed = true;
    } finally {
      this.busy.update((ids) => {
        const rest = new Set(ids);
        rest.delete(task.id);
        return rest;
      });
    }
    // The item comes back as the one being processed, so it can be processed again.
    if (failed && this.processing() && this.queue().some((item) => item.id === task.id)) {
      this.currentId.set(task.id);
    }
  }

  /**
   * The project id for the chosen project: `undefined` for "None"; "New project…" creates the
   * project, unless an earlier failed attempt for `task` already created one with this name.
   */
  private async projectFor(
    task: TaskResponse,
    choice: string,
    name: string,
  ): Promise<string | undefined> {
    if (choice === NO_PROJECT) return undefined;
    if (choice !== NEW_PROJECT) return choice;
    const created = this.createdProjects.get(task.id);
    if (created?.title === name) return created.id;
    const id = (await this.projects.create({ title: name })).id;
    this.createdProjects.set(task.id, { id, title: name });
    return id;
  }

  private async apply(
    action: InboxAction,
    task: TaskResponse,
    value: { date: string; text: string },
  ): Promise<void> {
    const move = (body: MoveTaskRequest) => this.tasks.move(task, body);
    switch (action) {
      case 'done':
        await this.tasks.complete(task);
        return;
      case 'next':
        await move({ list: 'NEXT' });
        return;
      case 'someday':
        await move({ list: 'SOMEDAY' });
        return;
      case 'waiting':
        await move({ list: 'WAITING', waitingForText: value.text || undefined });
        return;
      case 'schedule':
        await move({ list: 'SCHEDULED', scheduledDate: value.date });
        return;
      case 'tickler':
        await move({ list: 'INBOX', ticklerDate: value.date });
        return;
      default:
        return;
    }
  }
}

/** An event created from an inbox item, as the status line shows it. */
interface MovedEvent {
  readonly title: string;
  /** The day (`yyyy-MM-dd`) it starts on, on its own clocks: the calendar opens there. */
  readonly date: string;
}

function movedEvent(event: EventResponse): MovedEvent {
  return { title: event.title, date: eventStartDay(event) };
}

function ignore(): void {
  // The store rolled the change back; the HTTP layer shows the error.
}
