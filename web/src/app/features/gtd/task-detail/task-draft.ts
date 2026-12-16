import {
  CreateTaskRequest,
  MoveTaskRequest,
  TaskPatchRequest,
  TaskResponse,
} from '../../../api/generated';
import { Creativity, Energy } from '../ui';
import {
  normalizeRule,
  presetOf,
  presetRule,
  RecurrenceMode,
  RecurrencePreset,
  recurrenceProblem,
} from './recurrence';

export type TaskListName = TaskResponse['list'];

/** Server limits (`TaskService`). */
export const MAX_TITLE_LENGTH = 500;
export const MAX_NOTES_LENGTH = 100_000;
export const MAX_ESTIMATE_MINUTES = 10_000;

/**
 * The editor's state of a task: what the form fields show, as strings where the field is a text or
 * date input (empty = not set).
 */
export interface TaskDraft {
  readonly title: string;
  readonly notesMd: string;
  /** The stored list; while {@link tickler} is chosen it is kept but overridden (moves go to INBOX). */
  readonly list: TaskListName;
  /**
   * Tickler is chosen in the List selector: the task is hidden until {@link ticklerDate}, then back in
   * the Inbox (the server clears the scheduled date and waiting-for fields then). It overrides `list`.
   */
  readonly tickler: boolean;
  /** Empty: no project. */
  readonly projectId: string;
  readonly contextIds: readonly string[];
  readonly energy?: Energy;
  readonly creativity?: Creativity;
  /** Minutes as typed; empty: no estimate. */
  readonly estimate: string;
  readonly dueDate: string;
  readonly dueTime: string;
  readonly scheduledDate: string;
  readonly ticklerDate: string;
  readonly waitingForText: string;
  readonly waitingSince: string;
  readonly repeat: RecurrencePreset;
  /** The rule of the `custom` preset as typed. */
  readonly customRule: string;
  readonly repeatMode: RecurrenceMode;
  /** The high prio flag (SPEC.md §5.2); only saved where it is allowed ({@link highPrioAllowed}). */
  readonly highPrio: boolean;
}

/** The fields that can show a validation error. */
export type DraftField =
  | 'title'
  | 'notesMd'
  | 'estimate'
  | 'dueTime'
  | 'scheduledDate'
  | 'ticklerDate'
  | 'waitingForText'
  | 'customRule';

export type DraftErrors = Partial<Record<DraftField, string>>;

/** The draft showing `task` unchanged. */
export function draftOf(task: TaskResponse): TaskDraft {
  return {
    title: task.title,
    notesMd: task.notesMd ?? '',
    list: task.list,
    tickler: !!task.ticklerDate,
    projectId: task.projectId ?? '',
    contextIds: task.contextIds,
    energy: task.energy,
    creativity: task.creativity,
    estimate: task.timeEstimateMin == null ? '' : String(task.timeEstimateMin),
    dueDate: task.dueDate ?? '',
    dueTime: (task.dueTime ?? '').slice(0, 5),
    scheduledDate: task.scheduledDate ?? '',
    ticklerDate: task.ticklerDate ?? '',
    waitingForText: task.waitingForText ?? '',
    waitingSince: task.waitingSince ?? '',
    repeat: presetOf(task.recurrenceRule),
    customRule: task.recurrenceRule ?? '',
    repeatMode: task.recurrenceMode ?? 'FIXED',
    highPrio: !!task.highPrio,
  };
}

/** What the List selector shows: a list, or `TICKLER`. */
export type ListChoice = TaskListName | 'TICKLER';

export function listChoice(draft: TaskDraft): ListChoice {
  return draft.tickler ? 'TICKLER' : draft.list;
}

/**
 * The draft change choosing `choice` in the List selector. Tickler keeps the stored list and shows
 * the task's tickler date again (empty for a new tickler); any other list clears the tickler date.
 */
export function chooseList(task: TaskResponse, choice: ListChoice): Partial<TaskDraft> {
  if (choice === 'TICKLER') return { tickler: true, ticklerDate: task.ticklerDate ?? '' };
  return { tickler: false, list: choice, ticklerDate: '' };
}

/** The list the draft saves to: INBOX for a tickler (it comes back there). */
export function effectiveList(draft: TaskDraft): TaskListName {
  return draft.tickler ? 'INBOX' : draft.list;
}

/**
 * Whether the draft's task may be high prio: not on Someday/Maybe and not in a tickler ("not now"
 * contradicts "above everything", SPEC.md §5.2; the server clears the flag on such a move). As with
 * `canBeHighPrio` (the `P` key, Inbox processing), a done `task` cannot be newly flagged; a flag it
 * already has can still be cleared.
 */
export function highPrioAllowed(
  draft: TaskDraft,
  task?: Pick<TaskResponse, 'completedAt' | 'highPrio'> | null,
): boolean {
  if (draft.tickler || draft.list === 'SOMEDAY') return false;
  return !task?.completedAt || !!task.highPrio;
}

/** The rule the draft saves, `null` for none. */
export function draftRule(draft: TaskDraft): string | null {
  if (draft.repeat === 'none') return null;
  if (draft.repeat === 'custom') return normalizeRule(draft.customRule) || null;
  return presetRule(draft.repeat);
}

/** What is wrong with `draft` (empty when it can be saved). `today` is the local date. */
export function validateDraft(task: TaskResponse, draft: TaskDraft, today: string): DraftErrors {
  const errors: DraftErrors = {};
  const title = draft.title.trim();
  if (!title) errors.title = $localize`:@@taskDetail.error.titleRequired:Give the task a title.`;
  else if (title.length > MAX_TITLE_LENGTH) {
    errors.title = $localize`:@@taskDetail.error.titleLength:Keep the title under ${MAX_TITLE_LENGTH}:max: characters.`;
  }
  if (draft.notesMd.length > MAX_NOTES_LENGTH) {
    errors.notesMd = $localize`:@@taskDetail.error.notesLength:Notes can have at most ${MAX_NOTES_LENGTH}:max: characters.`;
  }
  const estimate = draft.estimate.trim();
  if (estimate && (!/^\d+$/.test(estimate) || Number(estimate) > MAX_ESTIMATE_MINUTES)) {
    errors.estimate = $localize`:@@taskDetail.error.estimate:Enter whole minutes from 0 to ${MAX_ESTIMATE_MINUTES}:max:.`;
  }
  if (draft.dueTime && !draft.dueDate) {
    errors.dueTime = $localize`:@@taskDetail.error.dueTime:A due time needs a due date.`;
  }
  if (!draft.tickler && draft.list === 'SCHEDULED' && !draft.scheduledDate) {
    errors.scheduledDate = $localize`:@@taskDetail.error.scheduled:Scheduled tasks need a date.`;
  }
  if (draft.tickler && !draft.ticklerDate) {
    errors.ticklerDate = $localize`:@@taskDetail.error.ticklerRequired:Pick the date it comes back.`;
  } else if (
    draft.tickler &&
    draft.ticklerDate !== (task.ticklerDate ?? '') &&
    draft.ticklerDate <= today
  ) {
    errors.ticklerDate = $localize`:@@taskDetail.error.tickler:Pick a date after today.`;
  }
  if (
    !draft.tickler &&
    draft.list === 'WAITING' &&
    draft.waitingForText.trim().length > MAX_TITLE_LENGTH
  ) {
    errors.waitingForText = $localize`:@@taskDetail.error.waitingLength:Keep this under ${MAX_TITLE_LENGTH}:max: characters.`;
  }
  if (draft.repeat === 'custom') {
    const problem = recurrenceProblem(draft.customRule);
    if (problem) errors.customRule = problem;
  }
  return errors;
}

/**
 * The `/move` the draft needs: when its list or tickler differ from `task`. List, scheduled date
 * and tickler are sent together, because a move sets all three; the waiting-for fields are kept by
 * the server and patched afterwards. A tickler moves to INBOX with its date; an unchanged tickler
 * doesn't move, whatever list the task is stored on (the tickler wins, as on the server).
 */
export function moveFor(task: TaskResponse, draft: TaskDraft): MoveTaskRequest | undefined {
  const ticklerDate = draft.tickler ? draft.ticklerDate : '';
  if (ticklerDate !== (task.ticklerDate ?? '')) {
    return draft.tickler ? { list: 'INBOX', ticklerDate } : listMove(draft);
  }
  if (draft.tickler || draft.list === task.list) return undefined;
  return listMove(draft);
}

function listMove(draft: TaskDraft): MoveTaskRequest {
  const body: MoveTaskRequest = { list: draft.list };
  if (draft.list === 'SCHEDULED') body.scheduledDate = draft.scheduledDate;
  return body;
}

/**
 * The PATCH turning `base` (the task, after a move if any) into the draft: only changed fields,
 * `null` for cleared ones. List-bound fields are only sent while the task is on their list.
 */
export function patchFor(base: TaskResponse, draft: TaskDraft): TaskPatchRequest {
  const patch: Record<string, unknown> = {};
  const set = (key: keyof TaskPatchRequest, value: unknown, current: unknown) => {
    if ((value ?? null) !== (current ?? null)) patch[key] = value ?? null;
  };
  const text = (value: string) => value || null;
  const title = draft.title.trim();
  if (title !== base.title) patch['title'] = title;
  set('notesMd', text(draft.notesMd), base.notesMd);
  set('projectId', text(draft.projectId), base.projectId);
  if (!sameIds(draft.contextIds, base.contextIds)) patch['contextIds'] = [...draft.contextIds];
  set('energy', draft.energy, base.energy);
  set('creativity', draft.creativity, base.creativity);
  const estimate = draft.estimate.trim();
  set('timeEstimateMin', estimate ? Number(estimate) : null, base.timeEstimateMin);
  set('dueDate', text(draft.dueDate), base.dueDate);
  if (text(draft.dueTime) !== (base.dueTime?.slice(0, 5) ?? null)) {
    patch['dueTime'] = text(draft.dueTime);
  }
  const list = effectiveList(draft);
  if (base.list === 'SCHEDULED' && list === 'SCHEDULED') {
    set('scheduledDate', text(draft.scheduledDate), base.scheduledDate);
  }
  if (base.list === 'WAITING' && list === 'WAITING') {
    set('waitingForText', text(draft.waitingForText.trim()), base.waitingForText);
    if (draft.waitingSince) set('waitingSince', draft.waitingSince, base.waitingSince);
  }
  const highPrio = draft.highPrio && highPrioAllowed(draft, base);
  if (highPrio !== !!base.highPrio) patch['highPrio'] = highPrio;
  const rule = draftRule(draft);
  set('recurrenceRule', rule, base.recurrenceRule);
  set('recurrenceMode', rule ? draft.repeatMode : null, base.recurrenceMode);
  return patch as TaskPatchRequest;
}

/** Whether saving `draft` would change `task`. */
export function hasChanges(task: TaskResponse, draft: TaskDraft): boolean {
  return moveFor(task, draft) !== undefined || Object.keys(patchFor(task, draft)).length > 0;
}

function sameIds(a: readonly string[], b: readonly string[]): boolean {
  return a.length === b.length && a.every((id, index) => id === b[index]);
}

/** The lists a task can be added to directly (SPEC.md §5.3 "Add directly to a list"). */
export type AddableList = 'INBOX' | 'NEXT' | 'WAITING' | 'SCHEDULED' | 'SOMEDAY';

/**
 * The not yet saved task the form starts from in create mode: no title, on `list`, waiting since
 * `today` when that is Waiting For. Its version is 0; it only exists on the client.
 */
export function blankTask(id: string, list: AddableList, today: string): TaskResponse {
  return {
    id,
    title: '',
    list,
    contextIds: [],
    position: 0,
    version: 0,
    createdAt: '',
    updatedAt: '',
    waitingSince: list === 'WAITING' ? today : undefined,
  } as TaskResponse;
}

/**
 * The `POST /api/v1/tasks` creating `draft` with the client id `id` (a retry with the same id
 * doesn't create a second task). List-bound fields are only sent for their list.
 */
export function createRequest(id: string, draft: TaskDraft): CreateTaskRequest {
  const list = effectiveList(draft) as AddableList;
  const body: CreateTaskRequest = { id, title: draft.title.trim(), list };
  if (draft.notesMd) body.notesMd = draft.notesMd;
  if (draft.projectId) body.projectId = draft.projectId;
  if (draft.contextIds.length) body.contextIds = [...draft.contextIds];
  if (draft.energy) body.energy = draft.energy;
  if (draft.creativity) body.creativity = draft.creativity;
  const estimate = draft.estimate.trim();
  if (estimate) body.timeEstimateMin = Number(estimate);
  if (draft.dueDate) body.dueDate = draft.dueDate;
  if (draft.dueDate && draft.dueTime) body.dueTime = draft.dueTime;
  if (list === 'SCHEDULED') body.scheduledDate = draft.scheduledDate;
  if (list === 'WAITING') {
    const waitingFor = draft.waitingForText.trim();
    if (waitingFor) body.waitingForText = waitingFor;
    if (draft.waitingSince) body.waitingSince = draft.waitingSince;
  }
  if (draft.highPrio && highPrioAllowed(draft)) body.highPrio = true;
  const rule = draftRule(draft);
  if (rule) {
    body.recurrenceRule = rule;
    body.recurrenceMode = draft.repeatMode;
  }
  return body;
}
