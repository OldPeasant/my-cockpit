import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter, Router } from '@angular/router';
import { Subject } from 'rxjs';
import {
  Api,
  ChangeEvent,
  completeTask,
  ContextResponse,
  convertTaskToEvent,
  convertTaskToNote,
  ConvertToEventRequest,
  EventResponse,
  createProject,
  getDashboardSummary,
  deleteTask,
  listContexts,
  listProjects,
  listTasks,
  moveTask,
  NoteResponse,
  ProjectResponse,
  setProjectNextStep,
  TaskResponse,
  updateTask,
} from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { addDays, localDate } from '../data';
import { InboxPage } from './inbox-page';

interface Call {
  fn: unknown;
  params: Record<string, unknown>;
}

function task(id: string, fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id,
    title: `Item ${id}`,
    list: 'INBOX',
    position: Number(id.replace(/\D/g, '')) || 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

/** The note the fake server makes of an item (`POST /tasks/{id}/convert-to-note`). */
function note(from: TaskResponse): NoteResponse {
  return {
    id: `n-${from.id}`,
    title: from.title,
    displayTitle: from.title,
    bodyMd: from.notesMd ?? '',
    tags: [],
    pinned: false,
    archived: false,
    createdAt: '2026-10-20T10:00:00Z',
    updatedAt: '2026-10-20T10:00:00Z',
    version: 1,
  };
}

/** The event the fake server makes of an item (`POST /tasks/{id}/convert-to-event`). */
function event(from: TaskResponse, body: ConvertToEventRequest): EventResponse {
  return {
    id: `e-${from.id}`,
    calendarId: body.calendarId ?? 'cal1',
    title: from.title,
    allDay: body.allDay ?? false,
    start: body.start,
    end: body.end,
    startDate: body.startDate,
    endDate: body.endDate,
    timeZone: body.timeZone,
    version: 1,
  } as EventResponse;
}

const HOME = { id: 'c1', name: '@home', position: 1 } as ContextResponse;
const KITCHEN = {
  id: 'p1',
  title: 'Renovate kitchen',
  status: 'ACTIVE',
  stalled: false,
} as ProjectResponse;

const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('InboxPage', () => {
  let calls: Call[];
  let inbox: TaskResponse[];
  let element: HTMLElement;
  let resync: Subject<void>;
  /** The "To calendar" dialogs opened, each answered by emitting on its subject. */
  let dialogs: { data: unknown; closed: Subject<ConvertToEventRequest | undefined> }[];
  /** Answers a call instead of the default fake server when it returns a promise. */
  let answer:
    ((fn: unknown, params: Record<string, unknown>) => Promise<unknown> | undefined) | undefined;

  const callsOf = (fn: unknown) => calls.filter((call) => call.fn === fn);

  async function render(items: TaskResponse[]): Promise<void> {
    inbox = items;
    const fixture = TestBed.createComponent(InboxPage);
    element = fixture.nativeElement;
    document.body.appendChild(element);
    await settle();
    fixture.detectChanges();
    await fixture.whenStable();
  }

  async function refresh(): Promise<void> {
    await settle();
    TestBed.tick();
    await settle();
    TestBed.tick();
  }

  async function press(key: string, target: EventTarget = document.body): Promise<void> {
    target.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true }));
    await refresh();
  }

  const title = () => element.querySelector('.item-title')?.textContent?.trim();
  const projectSelect = () => element.querySelector<HTMLSelectElement>('.project-choice select')!;
  const projectName = () =>
    element.querySelector<HTMLInputElement>('.project-choice input[type=text]');
  async function chooseProject(value: string, name?: string): Promise<void> {
    const select = projectSelect();
    select.value = value;
    select.dispatchEvent(new Event('change'));
    await refresh();
    if (name !== undefined) {
      const input = projectName()!;
      input.value = name;
      input.dispatchEvent(new Event('input'));
      await refresh();
    }
  }
  const left = () => element.querySelector('.left')?.textContent?.trim();
  const progress = () => element.querySelector('[role=progressbar]')?.getAttribute('aria-valuenow');
  const button = (label: string) =>
    [...element.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
      b.textContent?.includes(label),
    );

  beforeEach(() => {
    calls = [];
    answer = undefined;
    const api = {
      invoke: async (fn: unknown, params: Record<string, unknown> = {}) => {
        calls.push({ fn, params });
        const custom = answer?.(fn, params);
        if (custom) return custom;
        if (fn === listTasks) return { items: inbox };
        if (fn === listContexts) return { items: [HOME] };
        if (fn === listProjects) return { items: [KITCHEN] };
        if (fn === createProject) {
          return { id: 'p2', title: (params['body'] as { title: string }).title, status: 'ACTIVE' };
        }
        const id = params['id'] as string;
        const current = inbox.find((t) => t.id === id)!;
        if (fn === updateTask) return { ...current, ...(params['body'] as object), version: 2 };
        if (fn === moveTask) {
          return { ...current, ...(params['body'] as object), version: current.version + 1 };
        }
        if (fn === completeTask) return { ...current, completedAt: '2026-10-20T10:00:00Z' };
        if (fn === deleteTask) return undefined;
        if (fn === convertTaskToNote) return note(current);
        if (fn === convertTaskToEvent) {
          return event(current, params['body'] as ConvertToEventRequest);
        }
        throw new Error('unexpected call');
      },
    };
    resync = new Subject<void>();
    const events = {
      resync$: resync,
      events$: () => new Subject<ChangeEvent>(),
    };
    dialogs = [];
    const dialog = {
      open: (_component: unknown, config: { data: unknown }) => {
        const closed = new Subject<ConvertToEventRequest | undefined>();
        dialogs.push({ data: config.data, closed });
        return { afterClosed: () => closed };
      },
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: Api, useValue: api },
        { provide: ChangeEventsService, useValue: events },
        { provide: MatDialog, useValue: dialog },
      ],
    });
  });

  afterEach(() => element?.remove());

  it('lists the inbox and starts processing with P', async () => {
    await render([task('t1'), task('t2')]);

    expect(callsOf(listTasks)[0].params).toMatchObject({ list: 'INBOX' });
    expect(element.querySelectorAll('app-task-row').length).toBe(2);

    await press('p');
    expect(title()).toBe('Item t1');
    expect(left()).toBe('2 items left');
  });

  describe('high prio first (SPEC.md §5.3)', () => {
    const items = () => [
      task('t1', { title: 'Plain first' }),
      task('t2', { title: 'Young flag', highPrio: true, highPrioSince: '2026-12-10T08:00:00Z' }),
      task('t3', { title: 'Plain second' }),
      task('t4', { title: 'Old flag', highPrio: true, highPrioSince: '2026-11-02T08:00:00Z' }),
    ];
    const rowTitles = () =>
      [...element.querySelectorAll('app-task-row .title')].map((e) => e.textContent?.trim());

    it('lists open high-prio items first, oldest flag first, then in Inbox order', async () => {
      await render(items());

      expect(rowTitles()).toEqual(['Old flag', 'Young flag', 'Plain first', 'Plain second']);
    });

    it('shows the high prio badge with its age on the flagged rows only (web-high-prio)', async () => {
      // Noon local time, 12 calendar days ago: the age does not depend on the time zone.
      const since = `${addDays(localDate(), -12)}T12:00:00`;
      await render([
        task('t1', { title: 'Plain item' }),
        task('t2', { title: 'Flagged item', highPrio: true, highPrioSince: since }),
      ]);

      const badges = [...element.querySelectorAll('app-task-row')].map((row) =>
        row.querySelector('app-high-prio-badge')?.textContent?.trim(),
      );
      expect(badges).toEqual(['High prio · 12 days', undefined]);
      // An icon plus the text, not color only.
      expect(element.querySelector('app-high-prio-badge svg')).not.toBeNull();
    });

    it('processes the high-prio items first, in the order the list shows', async () => {
      await render(items());
      await press('p');
      expect(title()).toBe('Old flag');
      expect(left()).toBe('4 items left');

      await press('m');
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't4' });
      expect(title()).toBe('Young flag');

      await press('m');
      expect(callsOf(moveTask)[1].params).toMatchObject({ id: 't2' });
      expect(title()).toBe('Plain first');
    });

    it('keeps the item being processed when a high-prio item arrives; that one comes next', async () => {
      await render([task('t1', { title: 'Plain first' }), task('t3', { title: 'Plain second' })]);
      await press('p');
      expect(title()).toBe('Plain first');
      button('Creative')!.click();
      await refresh();

      // Another device captures a high-prio item: the store refetches the Inbox.
      inbox = [
        task('t1', { title: 'Plain first' }),
        task('t3', { title: 'Plain second' }),
        task('t5', { title: 'New flag', highPrio: true, highPrioSince: '2026-12-15T08:00:00Z' }),
      ];
      resync.next();
      await refresh();
      expect(title()).toBe('Plain first');
      expect(button('Creative')!.getAttribute('aria-pressed')).toBe('true');
      expect(left()).toBe('3 items left');

      await press('n');
      expect(callsOf(updateTask)[0].params).toMatchObject({
        id: 't1',
        body: { creativity: 'CREATIVE' },
      });
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1' });
      expect(title()).toBe('New flag');
    });

    it('keeps the item being processed when another item gets the flag', async () => {
      await render([task('t1', { title: 'Plain first' }), task('t3', { title: 'Plain second' })]);
      await press('p');

      inbox = [
        task('t1', { title: 'Plain first' }),
        task('t3', {
          title: 'Plain second',
          highPrio: true,
          highPrioSince: '2026-12-15T08:00:00Z',
          version: 2,
        }),
      ];
      resync.next();
      await refresh();
      expect(title()).toBe('Plain first');
    });

    it('starts again with the first high-prio item after processing stopped', async () => {
      await render([task('t1', { title: 'Plain first' })]);
      await press('p');
      inbox = [
        task('t1', { title: 'Plain first' }),
        task('t5', { title: 'New flag', highPrio: true, highPrioSince: '2026-12-15T08:00:00Z' }),
      ];
      resync.next();
      await refresh();
      expect(title()).toBe('Plain first');

      await press('Escape');
      await press('p');
      expect(title()).toBe('New flag');
    });

    it('goes on with the first high-prio item when the item being processed leaves elsewhere', async () => {
      await render([task('t1', { title: 'Plain first' }), task('t3', { title: 'Plain second' })]);
      await press('p');
      button('Creative')!.click();
      await refresh();

      // Another client completes the item being processed and captures a high-prio one.
      inbox = [
        task('t3', { title: 'Plain second' }),
        task('t5', { title: 'New flag', highPrio: true, highPrioSince: '2026-12-15T08:00:00Z' }),
      ];
      resync.next();
      await refresh();

      expect(title()).toBe('New flag');
      expect(left()).toBe('2 items left');
      // The inline change belonged to the item that left: it is not carried over.
      expect(button('Creative')!.getAttribute('aria-pressed')).not.toBe('true');
      await press('n');
      expect(callsOf(updateTask)).toHaveLength(0);
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't5', body: { list: 'NEXT' } });
      expect(title()).toBe('Plain second');
    });

    it('keeps a high-prio item being processed when its flag is cleared elsewhere', async () => {
      await render(items());
      await press('p');
      expect(title()).toBe('Old flag');

      inbox = [
        task('t1', { title: 'Plain first' }),
        task('t2', { title: 'Young flag', highPrio: true, highPrioSince: '2026-12-10T08:00:00Z' }),
        task('t3', { title: 'Plain second' }),
        task('t4', { title: 'Old flag', version: 2 }),
      ];
      resync.next();
      await refresh();

      expect(title()).toBe('Old flag');
      await press('m');
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't4', 'If-Match': '"2"' });
      expect(title()).toBe('Young flag');
    });

    it('brings a failed item back before a high-prio item that arrived meanwhile', async () => {
      await render([task('t1', { title: 'Plain first' }), task('t3', { title: 'Plain second' })]);
      let reject!: (error: unknown) => void;
      answer = (fn, params) =>
        fn === moveTask && params['id'] === 't1'
          ? new Promise((_, rejectMove) => (reject = rejectMove))
          : undefined;
      await press('p');
      await press('n');
      expect(title()).toBe('Plain second');

      inbox = [
        task('t1', { title: 'Plain first' }),
        task('t3', { title: 'Plain second' }),
        task('t5', { title: 'New flag', highPrio: true, highPrioSince: '2026-12-15T08:00:00Z' }),
      ];
      resync.next();
      await refresh();
      // The item on screen stays; the new high-prio item waits.
      expect(title()).toBe('Plain second');

      reject(new Error('412'));
      await refresh();
      expect(title()).toBe('Plain first');

      answer = undefined;
      await press('m');
      expect(callsOf(moveTask).at(-1)!.params).toMatchObject({
        id: 't1',
        body: { list: 'SOMEDAY' },
      });
      expect(title()).toBe('New flag');
    });
  });

  describe('high prio toggle (SPEC.md §5.2, §5.3)', () => {
    let snack: { open: ReturnType<typeof vi.fn> };
    /** The open high-prio tasks the fake dashboard counts after a flag was set. */
    let total: number;
    const prioButton = () => element.querySelector<HTMLButtonElement>('button.high-prio-toggle');
    const patches = () => callsOf(updateTask).map((call) => call.params);
    const rowTitle = (id: string) =>
      [...element.querySelectorAll<HTMLButtonElement>('app-task-row .title')].find(
        (b) => b.textContent?.trim() === `Item ${id}`,
      )!;
    const HINT = 'You now have 4 high-prio tasks. Are they all really above everything else?';

    beforeEach(() => {
      total = 0;
      snack = { open: vi.fn() };
      TestBed.overrideProvider(MatSnackBar, { useValue: snack });
      answer = (fn) =>
        fn === getDashboardSummary
          ? Promise.resolve({ highPrio: { total, items: [] } })
          : undefined;
    });

    it('P on a focused row sets the flag and does not start processing', async () => {
      await render([task('t1'), task('t2')]);
      const row = rowTitle('t2');
      row.focus();

      await press('p', row);

      expect(patches()).toEqual([{ id: 't2', 'If-Match': '"1"', body: { highPrio: true } }]);
      expect(element.querySelector('.desk')).toBeNull();
      expect(element.querySelectorAll('app-task-row').length).toBe(2);
    });

    it('P on a focused flagged row clears the flag', async () => {
      await render([task('t1', { highPrio: true, highPrioSince: '2026-12-01T08:00:00Z' })]);

      await press('P', rowTitle('t1'));

      expect(patches()[0]).toMatchObject({ id: 't1', body: { highPrio: false } });
      expect(callsOf(getDashboardSummary)).toHaveLength(0);
      expect(element.querySelector('.desk')).toBeNull();
    });

    it('P outside a row still starts processing', async () => {
      await render([task('t1')]);
      await press('p');
      expect(title()).toBe('Item t1');
      expect(callsOf(updateTask)).toHaveLength(0);
    });

    it('processing offers a High prio button (aria-pressed) that toggles the current item', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      expect(prioButton()!.textContent).toContain('High prio');
      expect(prioButton()!.getAttribute('aria-pressed')).toBe('false');

      prioButton()!.click();
      await refresh();

      expect(patches()).toEqual([{ id: 't1', 'If-Match': '"1"', body: { highPrio: true } }]);
      // The item is still being processed, now shown as high prio.
      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
      expect(prioButton()!.getAttribute('aria-pressed')).toBe('true');

      // Processing goes on with the version the PATCH returned.
      await press('n');
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
      expect(title()).toBe('Item t2');
    });

    it('P in processing toggles the current item instead of an action', async () => {
      await render([task('t1')]);
      await press('p');

      await press('p');
      expect(patches()).toEqual([{ id: 't1', 'If-Match': '"1"', body: { highPrio: true } }]);
      expect(prioButton()!.getAttribute('aria-pressed')).toBe('true');
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(title()).toBe('Item t1');
    });

    it('P in processing is ignored in a text field and while a prompt is open', async () => {
      await render([task('t1')]);
      await press('p');
      const input = document.createElement('input');
      element.appendChild(input);
      await press('p', input);
      await press('w');
      await press('p', element.querySelector<HTMLInputElement>('.prompt input')!);
      await press('p');

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(element.querySelector('.prompt')).not.toBeNull();
    });

    it('shows no hint when setting the flag makes 3 open high-prio tasks', async () => {
      total = 3;
      await render([task('t1')]);
      await press('p');
      await press('p');

      expect(patches()[0]).toMatchObject({ body: { highPrio: true } });
      expect(callsOf(getDashboardSummary)).toHaveLength(1);
      expect(snack.open).not.toHaveBeenCalled();
    });

    it('shows the hint when setting the flag makes 4; the flag is set anyway', async () => {
      total = 4;
      await render([task('t1')]);
      await press('p');
      await press('p');

      expect(patches()[0]).toMatchObject({ body: { highPrio: true } });
      expect(prioButton()!.getAttribute('aria-pressed')).toBe('true');
      expect(snack.open).toHaveBeenCalledTimes(1);
      expect(snack.open.mock.calls[0][0]).toBe(HINT);
      // Non-blocking: processing goes on.
      expect(title()).toBe('Item t1');
    });

    it('an action while the flag is being saved does not write a stale version', async () => {
      let finish!: () => void;
      answer = (fn, params) => {
        if (fn === getDashboardSummary) return Promise.resolve({ highPrio: { total, items: [] } });
        if (fn !== updateTask) return undefined;
        return new Promise((resolve) => {
          finish = () => resolve({ ...task('t1'), ...(params['body'] as object), version: 2 });
        });
      };
      await render([task('t1'), task('t2')]);
      await press('p');
      await press('p');
      await press('n');
      // A second P before the server answered sends nothing either.
      await press('p');

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(callsOf(moveTask).filter((call) => call.params['If-Match'] === '"1"')).toEqual([]);

      finish();
      await refresh();
      // Whether the early N was dropped or waited for the PATCH, Next goes out with version 2.
      if (title() === 'Item t1') await press('n');

      expect(callsOf(moveTask)).toHaveLength(1);
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
      expect(title()).toBe('Item t2');
    });

    it('a prompt confirmed while the flag is being saved does not write a stale version', async () => {
      let finish!: () => void;
      answer = (fn, params) => {
        if (fn === getDashboardSummary) return Promise.resolve({ highPrio: { total, items: [] } });
        if (fn !== updateTask) return undefined;
        return new Promise((resolve) => {
          finish = () => resolve({ ...task('t1'), ...(params['body'] as object), version: 2 });
        });
      };
      await render([task('t1')]);
      await press('p');
      await press('w');
      prioButton()!.click();
      await refresh();
      element.querySelector<HTMLFormElement>('.prompt')!.requestSubmit();
      await refresh();

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(callsOf(moveTask).filter((call) => call.params['If-Match'] === '"1"')).toEqual([]);

      finish();
      await refresh();
      const prompt = element.querySelector<HTMLFormElement>('.prompt');
      if (prompt) {
        prompt.requestSubmit();
        await refresh();
      }
      expect(callsOf(moveTask)).toHaveLength(1);
      expect(callsOf(moveTask)[0].params).toMatchObject({
        id: 't1',
        'If-Match': '"2"',
        body: { list: 'WAITING' },
      });
    });

    it('a refused PATCH leaves the item unflagged and shows no hint', async () => {
      total = 4;
      answer = (fn) => (fn === updateTask ? Promise.reject(new Error('412')) : undefined);
      await render([task('t1')]);
      await press('p');
      await press('p');

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(prioButton()!.getAttribute('aria-pressed')).toBe('false');
      expect(snack.open).not.toHaveBeenCalled();
      expect(title()).toBe('Item t1');
    });
  });

  it('shows an empty inbox without a process button', async () => {
    await render([]);
    expect(element.textContent).toContain('Your inbox is empty');
    expect(button('Process inbox')).toBeUndefined();
  });

  it.each([
    ['n', { list: 'NEXT' }],
    ['m', { list: 'SOMEDAY' }],
  ])('key %s moves the item with %o', async (key, body) => {
    await render([task('t1'), task('t2')]);
    await press('p');

    await press(key);

    expect(callsOf(moveTask)).toHaveLength(1);
    expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"1"', body });
    expect(title()).toBe('Item t2');
    expect(left()).toBe('1 item left');
  });

  it('D completes the item', async () => {
    await render([task('t1')]);
    await press('p');
    await press('d');
    expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't1' });
    expect(element.textContent).toContain('Inbox zero.');
  });

  it('X and Delete move the item to the Trash', async () => {
    await render([task('t1'), task('t2')]);
    await press('p');
    await press('x');
    await press('Delete');
    expect(callsOf(deleteTask).map((call) => call.params['id'])).toEqual(['t1', 't2']);
  });

  it('S asks for a date, Enter schedules', async () => {
    await render([task('t1')]);
    await press('p');
    await press('s');

    const date = element.querySelector<HTMLInputElement>('.prompt input[type=date]')!;
    expect(document.activeElement).toBe(date);
    expect(date.value).toBe(addDays(localDate(), 1));
    const future = addDays(localDate(), 2);
    date.value = future;
    date.dispatchEvent(new Event('input'));
    element.querySelector<HTMLFormElement>('.prompt')!.requestSubmit();
    await refresh();

    expect(callsOf(moveTask)[0].params['body']).toEqual({
      list: 'SCHEDULED',
      scheduledDate: future,
    });
  });

  it('T puts the item in a tickler and it leaves the inbox', async () => {
    await render([task('t1'), task('t2')]);
    await press('p');
    await press('t');
    const prompt = element.querySelector<HTMLFormElement>('.prompt')!;
    expect(prompt.textContent).toContain('Tickler date');
    expect(prompt.textContent).toContain(
      'Hidden until then; on that day it comes back to the Inbox.',
    );
    expect(prompt.querySelector('input')!.getAttribute('aria-describedby')).toBe(
      'inbox-tickler-hint',
    );
    prompt.requestSubmit();
    await refresh();

    expect(callsOf(moveTask)[0].params['body']).toEqual({
      list: 'INBOX',
      ticklerDate: addDays(localDate(), 1),
    });
    expect(title()).toBe('Item t2');
  });

  it('W asks for the person (optional)', async () => {
    await render([task('t1')]);
    await press('p');
    await press('w');
    const text = element.querySelector<HTMLInputElement>('.prompt input[type=text]')!;
    text.value = 'Alex Example';
    text.dispatchEvent(new Event('input'));
    element.querySelector<HTMLFormElement>('.prompt')!.requestSubmit();
    await refresh();

    expect(callsOf(moveTask)[0].params['body']).toEqual({
      list: 'WAITING',
      waitingForText: 'Alex Example',
    });
  });

  it('Next files the item under the project chosen inline', async () => {
    await render([task('t1')]);
    await press('p');
    expect(projectSelect().value).toBe('');
    await chooseProject('p1');
    await press('n');

    expect(callsOf(updateTask)[0].params['body']).toEqual({ projectId: 'p1' });
    expect(callsOf(moveTask)[0].params['body']).toEqual({ list: 'NEXT' });
  });

  it('Next can create a new project for the item', async () => {
    await render([task('t1')]);
    await press('p');
    await chooseProject('new', 'Plan the trip');
    await press('n');

    expect(callsOf(createProject)[0].params['body']).toEqual({ title: 'Plan the trip' });
    expect(callsOf(updateTask)[0].params['body']).toEqual({ projectId: 'p2' });
    expect(callsOf(moveTask)[0].params['body']).toEqual({ list: 'NEXT' });
  });

  it('makes the item the next step of a project without one', async () => {
    const stalled = { id: 'p3', title: 'Holiday', status: 'ACTIVE', stalled: true, version: 4 };
    answer = (fn) => {
      if (fn === listProjects) return Promise.resolve({ items: [KITCHEN, stalled] });
      if (fn === setProjectNextStep) return Promise.resolve({ ...stalled, stalled: false });
      return undefined;
    };
    await render([task('t1', { projectId: 'p3' })]);
    await press('p');
    // The project of the capture is preselected.
    expect(projectSelect().value).toBe('p3');
    await press('n');

    expect(callsOf(updateTask)).toHaveLength(0);
    expect(callsOf(moveTask)[0].params['body']).toEqual({ list: 'NEXT' });
    expect(callsOf(setProjectNextStep)[0].params).toMatchObject({
      id: 'p3',
      'If-Match': '"4"',
      body: { taskId: 't1' },
    });
    expect(element.textContent).toContain('Inbox zero.');
  });

  it('makes the item the next step of its new project', async () => {
    answer = (fn, params) => {
      if (fn === createProject) {
        const body = params['body'] as { title: string };
        return Promise.resolve({ id: 'p2', title: body.title, status: 'ACTIVE', stalled: true });
      }
      if (fn === setProjectNextStep) return Promise.resolve({ id: 'p2', stalled: false });
      return undefined;
    };
    await render([task('t1')]);
    await press('p');
    await chooseProject('new', 'Holiday');
    await press('n');

    expect(callsOf(setProjectNextStep)[0].params).toMatchObject({
      id: 'p2',
      body: { taskId: 't1' },
    });
  });

  it('keeps the next step of a project that has one', async () => {
    await render([task('t1')]);
    await press('p');
    await chooseProject('p1');
    await press('n');

    expect(callsOf(moveTask)).toHaveLength(1);
    expect(callsOf(setProjectNextStep)).toHaveLength(0);
  });

  it('counts the item as processed when setting the next step fails', async () => {
    const stalled = { id: 'p3', title: 'Holiday', status: 'ACTIVE', stalled: true, version: 1 };
    answer = (fn) => {
      if (fn === listProjects) return Promise.resolve({ items: [stalled] });
      if (fn === setProjectNextStep) return Promise.reject(new Error('offline'));
      return undefined;
    };
    await render([task('t1'), task('t2')]);
    await press('p');
    await chooseProject('p3');
    await press('n');

    expect(callsOf(setProjectNextStep)).toHaveLength(1);
    expect(title()).toBe('Item t2');
    expect(left()).toBe('1 item left');
  });

  it('does not preselect the captured project when it is not active', async () => {
    const onHold = { id: 'p4', title: 'Garden shed', status: 'ON_HOLD', stalled: false };
    answer = (fn) =>
      fn === listProjects ? Promise.resolve({ items: [KITCHEN, onHold] }) : undefined;
    await render([task('t1', { projectId: 'p4' })]);
    await press('p');

    const select = projectSelect();
    expect(select.value).toBe('');
    expect([...select.options].map((option) => option.value)).not.toContain('p4');
  });

  it('does not set a next step when the move into a stalled project fails', async () => {
    const stalled = { id: 'p3', title: 'Holiday', status: 'ACTIVE', stalled: true, version: 1 };
    answer = (fn) => {
      if (fn === listProjects) return Promise.resolve({ items: [stalled] });
      if (fn === moveTask) return Promise.reject(new Error('412'));
      return undefined;
    };
    await render([task('t1', { projectId: 'p3' })]);
    await press('p');
    await press('n');

    expect(callsOf(moveTask)).toHaveLength(1);
    expect(callsOf(setProjectNextStep)).toHaveLength(0);
    expect(title()).toBe('Item t1');
    expect(left()).toBe('1 item left');
  });

  it('sets only one next step when two items go into the same stalled project', async () => {
    const stalled = { id: 'p3', title: 'Holiday', status: 'ACTIVE', stalled: true, version: 1 };
    let resolveFirst!: () => void;
    answer = (fn, params) => {
      if (fn === listProjects) return Promise.resolve({ items: [stalled] });
      if (fn === setProjectNextStep) {
        const body = params['body'] as { taskId: string };
        return Promise.resolve({ ...stalled, nextTaskId: body.taskId, stalled: false, version: 2 });
      }
      if (fn === moveTask && params['id'] === 't1') {
        // The first move answers only after the second item was processed.
        return new Promise((resolve) => {
          resolveFirst = () =>
            resolve({ ...task('t1'), list: 'NEXT', projectId: 'p3', version: 2 });
        });
      }
      return undefined;
    };
    await render([task('t1'), task('t2')]);
    await press('p');
    await chooseProject('p3');
    await press('n');
    expect(title()).toBe('Item t2');
    await chooseProject('p3');
    await press('n');

    resolveFirst();
    await refresh();

    expect(callsOf(moveTask)).toHaveLength(2);
    expect(callsOf(setProjectNextStep)).toHaveLength(1);
    expect(callsOf(setProjectNextStep)[0].params).toMatchObject({
      id: 'p3',
      body: { taskId: 't2' },
    });
    expect(element.textContent).toContain('Inbox zero.');
  });

  it('Escape cancels a prompt, then leaves the processing mode', async () => {
    await render([task('t1')]);
    await press('p');
    await press('s');
    await press('Escape', element.querySelector('.prompt input')!);
    expect(element.querySelector('.prompt')).toBeNull();
    expect(callsOf(moveTask)).toHaveLength(0);

    await press('Escape');
    expect(element.querySelector('.desk')).toBeNull();
  });

  it('saves the inline attributes before the action', async () => {
    await render([task('t1')]);
    await press('p');
    button('High')!.click();
    button('Creative')!.click();
    button('15 min')!.click();
    button('@home')!.click();
    await refresh();

    await press('n');

    expect(callsOf(updateTask)[0].params).toMatchObject({
      id: 't1',
      'If-Match': '"1"',
      body: { energy: 'HIGH', creativity: 'CREATIVE', timeEstimateMin: 15, contextIds: ['c1'] },
    });
    // The move uses the version the update returned.
    expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
  });

  it('sends only the attributes changed inline, keeping a concurrent change', async () => {
    await render([task('t1', { energy: 'LOW' })]);
    await press('p');
    button('Creative')!.click();
    await refresh();

    // Another device changes the item while it is shown: the store refetches it.
    inbox = [task('t1', { energy: 'HIGH', timeEstimateMin: 30, contextIds: ['c1'], version: 2 })];
    resync.next();
    await refresh();
    expect(button('High')!.getAttribute('aria-pressed')).toBe('true');
    expect(button('Creative')!.getAttribute('aria-pressed')).toBe('true');

    await press('n');

    expect(callsOf(updateTask)).toHaveLength(1);
    expect(callsOf(updateTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
    expect(callsOf(updateTask)[0].params['body']).toEqual({ creativity: 'CREATIVE' });
  });

  it('keeps an open prompt when the item is refetched', async () => {
    await render([task('t1')]);
    await press('p');
    await press('s');
    inbox = [task('t1', { notesMd: 'Changed elsewhere', version: 2 })];
    resync.next();
    await refresh();
    expect(element.querySelector('.prompt')).not.toBeNull();
    expect(element.querySelector('.notes')?.textContent).toContain('Changed elsewhere');
  });

  it('does not send an update when nothing was changed', async () => {
    await render([task('t1', { energy: 'LOW' })]);
    await press('p');
    await press('n');
    expect(callsOf(updateTask)).toHaveLength(0);
  });

  it('ignores action keys while typing and with modifiers', async () => {
    await render([task('t1')]);
    await press('p');
    const input = document.createElement('input');
    element.appendChild(input);
    await press('n', input);
    document.body.dispatchEvent(
      new KeyboardEvent('keydown', { key: 'n', ctrlKey: true, bubbles: true }),
    );
    await refresh();
    expect(callsOf(moveTask)).toHaveLength(0);
  });

  describe('To calendar', () => {
    const moved = () => element.querySelector('.moved[role=status]');
    const TIMED: ConvertToEventRequest = {
      calendarId: 'cal1',
      allDay: false,
      start: '2026-10-22T07:00:00.000Z',
      end: '2026-10-22T08:00:00.000Z',
      timeZone: 'Europe/Zurich',
    };

    async function close(result: ConvertToEventRequest | undefined, index = 0): Promise<void> {
      dialogs[index].closed.next(result);
      dialogs[index].closed.complete();
      await refresh();
    }

    it('C asks for calendar and time, then converts the item and offers the calendar', async () => {
      await render([task('t1', { version: 4 }), task('t2')]);
      await press('p');

      await press('c');
      expect(dialogs).toHaveLength(1);
      expect(dialogs[0].data).toEqual({ title: 'Item t1' });
      expect(callsOf(convertTaskToEvent)).toHaveLength(0);

      await close(TIMED);

      expect(callsOf(convertTaskToEvent)).toHaveLength(1);
      expect(callsOf(convertTaskToEvent)[0].params).toEqual({
        id: 't1',
        'If-Match': '"4"',
        body: TIMED,
      });
      expect(title()).toBe('Item t2');
      expect(progress()).toBe('50');
      expect(moved()?.textContent).toContain('Moved to the calendar as the event “Item t1”.');
      const link = moved()?.querySelector('a');
      expect(link?.textContent?.trim()).toBe('Open calendar');
      expect(link?.getAttribute('href')).toBe('/calendar?date=2026-10-22');
    });

    it('opens the calendar on the start day of an all-day event', async () => {
      await render([task('t1')]);
      await press('p');
      button('To calendar')!.click();
      await refresh();
      await close({ allDay: true, startDate: '2026-11-03', endDate: '2026-11-04' });

      expect(moved()?.querySelector('a')?.getAttribute('href')).toBe('/calendar?date=2026-11-03');
    });

    it('keeps the item when the dialog is cancelled', async () => {
      await render([task('t1')]);
      await press('p');
      await press('c');
      await close(undefined);

      expect(callsOf(convertTaskToEvent)).toHaveLength(0);
      expect(title()).toBe('Item t1');
      expect(moved()).toBeNull();
    });

    it('ignores action keys while the dialog is open', async () => {
      await render([task('t1')]);
      await press('p');
      await press('c');
      await press('n');
      await press('c');

      expect(callsOf(moveTask)).toHaveLength(0);
      expect(dialogs).toHaveLength(1);
      await close(undefined);
      await press('c');
      expect(dialogs).toHaveLength(2);
    });

    it('brings the item back when the server refuses', async () => {
      answer = (fn) => (fn === convertTaskToEvent ? Promise.reject(new Error('409')) : undefined);
      await render([task('t1')]);
      await press('p');
      await press('c');
      await close(TIMED);

      expect(callsOf(convertTaskToEvent)).toHaveLength(1);
      expect(title()).toBe('Item t1');
      expect(progress()).toBe('0');
      expect(moved()).toBeNull();
    });

    it('does not convert when processing stopped while the dialog was open', async () => {
      await render([task('t1')]);
      await press('p');
      await press('c');
      button('Back to list')!.click();
      await refresh();
      await close(TIMED);

      expect(callsOf(convertTaskToEvent)).toHaveLength(0);
    });
  });

  describe('To reference', () => {
    const moved = () => element.querySelector('.moved[role=status]');
    const openNote = () => moved()?.querySelector<HTMLAnchorElement>('a');

    it('R converts the item to a note, it leaves the queue and the note is offered', async () => {
      await render([task('t1', { version: 3 }), task('t2')]);
      await press('p');
      expect(moved()).toBeNull();

      await press('r');

      expect(callsOf(convertTaskToNote)).toHaveLength(1);
      expect(callsOf(convertTaskToNote)[0].params).toEqual({ id: 't1', 'If-Match': '"3"' });
      expect(title()).toBe('Item t2');
      expect(left()).toBe('1 item left');
      expect(progress()).toBe('50');
      expect(moved()?.textContent).toContain('Moved to reference as the note “Item t1”.');
      expect(openNote()?.textContent?.trim()).toBe('Open note');
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');
    });

    it('runs from the enabled To reference button, marked with its shortcut', async () => {
      await render([task('t1')]);
      await press('p');
      const reference = button('To reference')!;
      expect(reference.disabled).toBe(false);
      expect(reference.getAttribute('aria-keyshortcuts')).toBe('R');

      reference.click();
      await refresh();

      expect(callsOf(convertTaskToNote)[0].params).toMatchObject({ id: 't1' });
      expect(element.textContent).toContain('Inbox zero.');
      // The note stays offered at inbox zero.
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');
    });

    it('opens the note with the Open note link', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await press('r');
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      openNote()!.click();

      expect(navigate).toHaveBeenCalled();
      expect(String(navigate.mock.calls[0][0])).toBe('/notes/n-t1');
    });

    it('does not save the inline attributes before converting', async () => {
      await render([task('t1')]);
      await press('p');
      button('High')!.click();
      await refresh();

      await press('r');

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(callsOf(convertTaskToNote)[0].params).toEqual({ id: 't1', 'If-Match': '"1"' });
    });

    it('offers the latest note after converting several items', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      await press('p');
      await press('r');
      await press('r');

      expect(callsOf(convertTaskToNote).map((call) => call.params['id'])).toEqual(['t1', 't2']);
      expect(element.querySelectorAll('.moved').length).toBe(1);
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t2');
      expect(title()).toBe('Item t3');
    });

    it('forgets the offered note when processing starts again', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await press('r');
      expect(moved()).not.toBeNull();

      await press('Escape');
      await press('p');

      expect(moved()).toBeNull();
      expect(title()).toBe('Item t2');
    });

    it('forgets the offered note once a later item gets another action, not when it fails', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      await press('p');
      await press('r');
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');

      answer = (fn) => (fn === moveTask ? Promise.reject(new Error('409')) : undefined);
      await press('n');
      // The move failed: the note link still describes the last thing that happened.
      expect(title()).toBe('Item t2');
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');

      answer = undefined;
      await press('n');

      expect(callsOf(moveTask).at(-1)!.params).toMatchObject({ id: 't2' });
      expect(title()).toBe('Item t3');
      expect(moved()).toBeNull();
    });

    it('brings a failed conversion back as the current item, without a note link', async () => {
      await render([task('t1'), task('t2')]);
      answer = (fn) => (fn === convertTaskToNote ? Promise.reject(new Error('412')) : undefined);
      await press('p');

      await press('r');

      expect(callsOf(convertTaskToNote)).toHaveLength(1);
      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
      expect(progress()).toBe('0');
      expect(moved()).toBeNull();
    });

    it('brings an item back when its conversion fails after the next item came up', async () => {
      await render([task('t1'), task('t2')]);
      let reject!: (error: unknown) => void;
      answer = (fn) =>
        fn === convertTaskToNote
          ? new Promise((_, rejectConvert) => (reject = rejectConvert))
          : undefined;
      await press('p');

      await press('r');
      // t1 is still being converted: it is out of the queue meanwhile.
      expect(title()).toBe('Item t2');
      expect(left()).toBe('1 item left');

      reject(new Error('500'));
      await refresh();

      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
      expect(moved()).toBeNull();
    });

    it('counts two overlapping conversions that answer in reverse order', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      const pending = new Map<string, () => void>();
      answer = (fn, params) =>
        fn === convertTaskToNote
          ? new Promise((resolve) =>
              pending.set(String(params['id']), () => resolve(note(task(String(params['id']))))),
            )
          : undefined;
      await press('p');

      await press('r');
      await press('r');
      expect(callsOf(convertTaskToNote).map((call) => call.params['id'])).toEqual(['t1', 't2']);
      expect(title()).toBe('Item t3');
      expect(progress()).toBe('0');

      pending.get('t2')!();
      await refresh();
      pending.get('t1')!();
      await refresh();

      expect(title()).toBe('Item t3');
      expect(left()).toBe('1 item left');
      expect(progress()).toBe('67');
      expect(element.querySelectorAll('.moved').length).toBe(1);
      // t2 was converted last: its note is offered, not the one of t1 that answered later.
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t2');
    });

    it('a slow conversion answering after a quicker later action leaves no note link', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      let finish!: () => void;
      answer = (fn, params) =>
        fn === convertTaskToNote
          ? new Promise((resolve) => (finish = () => resolve(note(task(String(params['id']))))))
          : undefined;
      await press('p');

      await press('r');
      answer = undefined;
      await press('x');
      expect(callsOf(deleteTask).map((call) => call.params['id'])).toEqual(['t2']);
      expect(moved()).toBeNull();

      finish();
      await refresh();

      // The trash of t2 was the latest action: the line stays empty.
      expect(moved()).toBeNull();
      expect(title()).toBe('Item t3');
      expect(progress()).toBe('67');
    });

    it('a slow earlier action answering after a later conversion keeps that note link', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      let finish!: () => void;
      answer = (fn, params) =>
        fn === moveTask
          ? new Promise(
              (resolve) =>
                (finish = () =>
                  resolve({ ...task(String(params['id'])), list: 'NEXT', version: 2 })),
            )
          : undefined;
      await press('p');

      await press('n');
      answer = undefined;
      await press('r');
      expect(callsOf(convertTaskToNote).map((call) => call.params['id'])).toEqual(['t2']);
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t2');

      finish();
      await refresh();

      // The conversion of t2 was the latest action: the move of t1 answering later keeps its link.
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t2');
      expect(title()).toBe('Item t3');
      expect(progress()).toBe('67');
    });

    it('a failed conversion keeps the note offered by the previous one', async () => {
      await render([task('t1'), task('t2'), task('t3')]);
      await press('p');
      await press('r');
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');

      answer = (fn) => (fn === convertTaskToNote ? Promise.reject(new Error('412')) : undefined);
      await press('r');

      expect(title()).toBe('Item t2');
      expect(openNote()?.getAttribute('href')).toBe('/notes/n-t1');
    });
  });

  it('opens a task from the list', async () => {
    await render([task('t1')]);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    element.querySelector<HTMLButtonElement>('app-task-row .title')!.click();
    expect(navigate).toHaveBeenCalledWith(['/tasks', 't1']);
  });

  it('completes an item from its list checkbox', async () => {
    await render([task('t1')]);
    element.querySelector<HTMLInputElement>('app-task-row input.check')!.click();
    await refresh();
    expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"1"' });
    expect(element.querySelectorAll('app-task-row').length).toBe(0);
  });

  describe('when the server refuses', () => {
    it('brings a failed move back as the current item, not counted as processed', async () => {
      await render([task('t1'), task('t2')]);
      answer = (fn) => (fn === moveTask ? Promise.reject(new Error('409')) : undefined);
      await press('p');

      await press('n');

      expect(callsOf(moveTask)).toHaveLength(1);
      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
      expect(progress()).toBe('0');
    });

    it('brings an item back when its move fails after the next item came up', async () => {
      await render([task('t1'), task('t2')]);
      let reject!: (error: unknown) => void;
      answer = (fn, params) =>
        fn === moveTask && params['id'] === 't1'
          ? new Promise((_, rejectMove) => (reject = rejectMove))
          : undefined;
      await press('p');

      await press('n');
      // t1 is still being moved: t2 is offered meanwhile.
      expect(title()).toBe('Item t2');
      expect(left()).toBe('1 item left');

      reject(new Error('412'));
      await refresh();

      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
      // It can be processed again, with the version it still has.
      answer = undefined;
      await press('m');
      expect(callsOf(moveTask).at(-1)!.params).toMatchObject({
        id: 't1',
        'If-Match': '"1"',
        body: { list: 'SOMEDAY' },
      });
    });

    it('does not move an item whose attributes could not be saved', async () => {
      await render([task('t1'), task('t2')]);
      answer = (fn) => (fn === updateTask ? Promise.reject(new Error('400')) : undefined);
      await press('p');
      button('High')!.click();
      await refresh();

      await press('n');

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(title()).toBe('Item t1');
      expect(left()).toBe('2 items left');
    });

    it('keeps saved attributes when only the move fails, then moves with the new version', async () => {
      await render([task('t1')]);
      answer = (fn) => (fn === moveTask ? Promise.reject(new Error('500')) : undefined);
      await press('p');
      button('High')!.click();
      await refresh();

      await press('n');
      expect(callsOf(updateTask)).toHaveLength(1);
      expect(title()).toBe('Item t1');
      expect(button('High')!.getAttribute('aria-pressed')).toBe('true');

      answer = undefined;
      await press('n');
      // The attributes are saved already: no second update, the move sends version 2.
      expect(callsOf(updateTask)).toHaveLength(1);
      expect(callsOf(moveTask).at(-1)!.params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
      expect(element.textContent).toContain('Inbox zero.');
    });

    it('keeps an item in the list when completing it from its checkbox fails', async () => {
      await render([task('t1')]);
      answer = (fn) => (fn === completeTask ? Promise.reject(new Error('412')) : undefined);
      element.querySelector<HTMLInputElement>('app-task-row input.check')!.click();
      await refresh();
      expect(callsOf(completeTask)).toHaveLength(1);
      expect(element.querySelectorAll('app-task-row').length).toBe(1);
    });

    it('offers the created project on a retry when the move after New project failed', async () => {
      await render([task('t1')]);
      answer = (fn) => (fn === moveTask ? Promise.reject(new Error('412')) : undefined);
      await press('p');
      await chooseProject('new', 'Plan the trip');
      await press('n');
      expect(callsOf(createProject)).toHaveLength(1);
      expect(title()).toBe('Item t1');

      // The retry keeps the choice (or offers the created project): no second project either way.
      answer = undefined;
      expect(['new', 'p2']).toContain(projectSelect().value);
      await press('n');

      expect(callsOf(createProject)).toHaveLength(1);
      expect(callsOf(moveTask).at(-1)!.params['body']).toEqual({ list: 'NEXT' });
      expect(callsOf(updateTask).at(-1)!.params['body']).toEqual({ projectId: 'p2' });
      expect(element.textContent).toContain('Inbox zero.');
    });

    it('does not move the item when creating its new project fails', async () => {
      await render([task('t1')]);
      answer = (fn) => (fn === createProject ? Promise.reject(new Error('400')) : undefined);
      await press('p');
      await chooseProject('new', 'Plan the trip');
      await press('n');

      expect(callsOf(createProject)).toHaveLength(1);
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(title()).toBe('Item t1');
      expect(left()).toBe('1 item left');
      expect(progress()).toBe('0');
      // No project was created, so a retry never offers a phantom id.
      expect(['new', '']).toContain(projectSelect().value);
    });

    it('brings a failed Trash back', async () => {
      await render([task('t1')]);
      answer = (fn) => (fn === deleteTask ? Promise.reject(new Error('412')) : undefined);
      await press('p');
      await press('x');
      expect(title()).toBe('Item t1');
      expect(left()).toBe('1 item left');
    });

    it('loads the inbox again with Try again after a load error', async () => {
      answer = (fn) => (fn === listTasks ? Promise.reject(new Error('503')) : undefined);
      await render([task('t1')]);
      expect(element.textContent).toContain('The inbox could not be loaded.');

      answer = undefined;
      button('Try again')!.click();
      await refresh();

      expect(callsOf(listTasks)).toHaveLength(2);
      expect(callsOf(listTasks)[1].params).toMatchObject({ list: 'INBOX' });
      expect(element.textContent).not.toContain('The inbox could not be loaded.');
      expect(element.querySelectorAll('app-task-row').length).toBe(1);
    });

    it('shows that the inbox could not be loaded, and P does nothing', async () => {
      answer = (fn) => (fn === listTasks ? Promise.reject(new Error('503')) : undefined);
      await render([task('t1')]);
      expect(element.textContent).toContain('The inbox could not be loaded.');
      await press('p');
      expect(element.querySelector('.desk')).toBeNull();
    });
  });

  describe('keyboard', () => {
    function overlayButton(): HTMLButtonElement {
      const overlay = document.createElement('div');
      overlay.className = 'cdk-overlay-container';
      const inner = document.createElement('button');
      overlay.appendChild(inner);
      document.body.appendChild(overlay);
      return inner;
    }

    afterEach(() => document.querySelectorAll('.cdk-overlay-container').forEach((o) => o.remove()));

    it('ignores keys inside dialogs (the overlay container)', async () => {
      await render([task('t1')]);
      await press('p');
      const inDialog = overlayButton();

      await press('n', inDialog);
      await press('x', inDialog);
      await press('Escape', inDialog);

      expect(callsOf(moveTask)).toHaveLength(0);
      expect(callsOf(deleteTask)).toHaveLength(0);
      expect(title()).toBe('Item t1');
    });

    it('does not start processing from a dialog or an input', async () => {
      await render([task('t1')]);
      const input = document.createElement('input');
      element.appendChild(input);

      await press('p', overlayButton());
      await press('p', input);

      expect(element.querySelector('.desk')).toBeNull();
    });

    it('accepts upper-case keys and ignores repeats and other modifiers', async () => {
      await render([task('t1'), task('t2')]);
      await press('P');
      document.body.dispatchEvent(
        new KeyboardEvent('keydown', { key: 'n', repeat: true, bubbles: true, cancelable: true }),
      );
      for (const modifier of ['altKey', 'metaKey'] as const) {
        document.body.dispatchEvent(
          new KeyboardEvent('keydown', { key: 'n', [modifier]: true, bubbles: true }),
        );
      }
      await refresh();
      expect(callsOf(moveTask)).toHaveLength(0);

      await press('N');
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', body: { list: 'NEXT' } });
    });

    it('ignores action keys in the list and Escape outside processing', async () => {
      await render([task('t1')]);
      await press('n');
      await press('x');
      await press('Escape');
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(callsOf(deleteTask)).toHaveLength(0);
      expect(element.querySelectorAll('app-task-row').length).toBe(1);
    });

    it('does not start processing an empty inbox with P', async () => {
      await render([]);
      await press('p');
      expect(element.querySelector('.desk')).toBeNull();
    });

    it('ignores action keys while a prompt is open', async () => {
      await render([task('t1')]);
      await press('p');
      await press('s');
      await press('n');
      await press('x');
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(callsOf(deleteTask)).toHaveLength(0);
      expect(element.querySelector('.prompt')).not.toBeNull();
    });

    it('marks every action button with its shortcut', async () => {
      await render([task('t1')]);
      await press('p');
      expect(button('Next')!.getAttribute('aria-keyshortcuts')).toBe('N');
      expect(button('Trash')!.getAttribute('aria-keyshortcuts')).toBe('X');
      expect(button('To calendar')!.getAttribute('aria-keyshortcuts')).toBe('C');
      expect(button('To calendar')!.disabled).toBe(false);
    });
  });

  describe('prompts', () => {
    const form = () => element.querySelector<HTMLFormElement>('.prompt')!;
    const submit = () => element.querySelector<HTMLButtonElement>('.prompt button[type=submit]')!;

    async function setDate(value: string): Promise<void> {
      const date = element.querySelector<HTMLInputElement>('.prompt input[type=date]')!;
      date.value = value;
      date.dispatchEvent(new Event('input'));
      await refresh();
    }

    it('rejects a tickler date of today or earlier', async () => {
      await render([task('t1')]);
      await press('p');
      await press('t');
      const date = element.querySelector<HTMLInputElement>('.prompt input[type=date]')!;
      expect(date.min).toBe(addDays(localDate(), 1));

      for (const value of [localDate(), addDays(localDate(), -1), '']) {
        await setDate(value);
        expect(submit().disabled).toBe(true);
        form().requestSubmit();
        await refresh();
      }
      expect(callsOf(moveTask)).toHaveLength(0);
      expect(title()).toBe('Item t1');

      await setDate(addDays(localDate(), 30));
      expect(submit().disabled).toBe(false);
      form().requestSubmit();
      await refresh();
      expect(callsOf(moveTask)[0].params['body']).toEqual({
        list: 'INBOX',
        ticklerDate: addDays(localDate(), 30),
      });
    });

    it('needs a date to schedule', async () => {
      await render([task('t1')]);
      await press('p');
      await press('s');
      await setDate('');
      expect(submit().disabled).toBe(true);
      form().requestSubmit();
      await refresh();
      expect(callsOf(moveTask)).toHaveLength(0);
    });

    it('moves to Waiting without a person when none or only blanks are given', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await press('w');
      form().requestSubmit();
      await refresh();
      await press('w');
      const text = element.querySelector<HTMLInputElement>('.prompt input[type=text]')!;
      expect(text.value).toBe('');
      text.value = '   ';
      text.dispatchEvent(new Event('input'));
      form().requestSubmit();
      await refresh();

      const bodies = callsOf(moveTask).map((call) => call.params['body'] as object);
      expect(bodies).toHaveLength(2);
      for (const body of bodies) {
        expect(JSON.parse(JSON.stringify(body))).toEqual({ list: 'WAITING' });
      }
    });

    it('needs a title for a new project and offers only active projects', async () => {
      answer = (fn) =>
        fn === listProjects
          ? Promise.resolve({
              items: [{ ...KITCHEN, id: 'p9', title: 'Old garage', status: 'COMPLETED' }],
            })
          : undefined;
      await render([task('t1')]);
      await press('p');

      const select = projectSelect();
      expect([...select.options].map((option) => option.textContent?.trim())).toEqual([
        'None',
        'New project…',
      ]);
      expect(select.value).toBe('');
      for (const value of ['', '   ']) {
        await chooseProject('new', value);
        for (const label of ['Next', 'Waiting', 'Schedule', 'Someday']) {
          expect(button(label)!.disabled).toBe(true);
        }
        expect(button('Tickler')!.disabled).toBe(false);
        await press('n');
        await press('m');
      }
      expect(callsOf(createProject)).toHaveLength(0);
      expect(callsOf(moveTask)).toHaveLength(0);
    });

    it('closes the prompt with Cancel without moving', async () => {
      await render([task('t1')]);
      await press('p');
      await press('t');
      button('Cancel')!.click();
      await refresh();
      expect(element.querySelector('.prompt')).toBeNull();
      expect(callsOf(moveTask)).toHaveLength(0);
      // The actions are back and work again.
      await press('n');
      expect(callsOf(moveTask)).toHaveLength(1);
    });
  });

  describe('inline project', () => {
    const form = () => element.querySelector<HTMLFormElement>('.prompt')!;
    const submit = () => element.querySelector<HTMLButtonElement>('.prompt button[type=submit]')!;
    /** The plain JSON sent: drops `undefined` fields, keeps `null`. */
    const bodies = (fn: unknown) =>
      callsOf(fn).map((call) => JSON.parse(JSON.stringify(call.params['body'])) as object);
    const index = (fn: unknown) => calls.findIndex((call) => call.fn === fn);

    /** Runs `action` with its key, confirming its prompt (if any) with the default value. */
    async function run(key: string): Promise<void> {
      await press(key);
      if (element.querySelector('.prompt')) {
        form().requestSubmit();
        await refresh();
      }
    }

    it.each([
      ['w', { list: 'WAITING' }],
      ['s', { list: 'SCHEDULED', scheduledDate: addDays(localDate(), 1) }],
      ['m', { list: 'SOMEDAY' }],
    ])(
      'key %s files the item under the chosen project: PATCH, then a move without it',
      async (key, body) => {
        await render([task('t1')]);
        await press('p');
        await chooseProject('p1');
        await run(key);

        expect(bodies(updateTask)).toEqual([{ projectId: 'p1' }]);
        expect(bodies(moveTask)).toEqual([body]);
        expect(index(updateTask)).toBeLessThan(index(moveTask));
        expect(element.textContent).toContain('Inbox zero.');
      },
    );

    it.each(['n', 'w', 's', 'm'])('key %s with None sends no project at all', async (key) => {
      await render([task('t1')]);
      await press('p');
      expect(projectSelect().value).toBe('');
      await run(key);

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(callsOf(moveTask)).toHaveLength(1);
      expect(bodies(moveTask)[0]).not.toHaveProperty('projectId');
    });

    it.each(['n', 'w', 's', 'm'])(
      'key %s with None clears the project captured with the item',
      async (key) => {
        await render([task('t1', { projectId: 'p1' })]);
        await press('p');
        expect(projectSelect().value).toBe('p1');
        await chooseProject('');
        await run(key);

        expect(bodies(updateTask)).toEqual([{ projectId: null }]);
        expect(callsOf(moveTask)).toHaveLength(1);
        expect(bodies(moveTask)[0]).not.toHaveProperty('projectId');
        expect(index(updateTask)).toBeLessThan(index(moveTask));
      },
    );

    it('preselects the open project captured with the item and keeps it without a PATCH', async () => {
      await render([task('t1', { projectId: 'p1' }), task('t2')]);
      await press('p');
      expect(projectSelect().value).toBe('p1');
      await press('w');
      form().requestSubmit();
      await refresh();

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(bodies(moveTask)).toEqual([{ list: 'WAITING' }]);
      // The next item has no project: the choice starts at None again.
      expect(title()).toBe('Item t2');
      expect(projectSelect().value).toBe('');
    });

    it('keeps the captured project without a PATCH while the projects are not loaded', async () => {
      answer = (fn) => (fn === listProjects ? new Promise(() => undefined) : undefined);
      await render([task('t1', { projectId: 'p1' })]);
      await press('p');
      await press('n');

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(bodies(moveTask)).toEqual([{ list: 'NEXT' }]);
    });

    it('does not carry a chosen project over to the next item', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await chooseProject('p1');
      await press('n');
      expect(title()).toBe('Item t2');
      expect(projectSelect().value).toBe('');
      await press('n');

      expect(bodies(updateTask)).toEqual([{ projectId: 'p1' }]);
      expect(callsOf(updateTask)[0].params['id']).toBe('t1');
    });

    it.each(['d', 't'])(
      'key %s keeps the project of the item, whatever the choice',
      async (key) => {
        await render([task('t1', { projectId: 'p1' }), task('t2', { projectId: 'p1' })]);
        await press('p');
        await chooseProject('');
        await run(key);
        // A different project and a blank new project change nothing either.
        await chooseProject('new', '');
        await run(key);

        expect(callsOf(updateTask)).toHaveLength(0);
        expect(callsOf(createProject)).toHaveLength(0);
        expect(element.textContent).toContain('Inbox zero.');
      },
    );

    it('Done and Tickler of an item without a project send no project', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await chooseProject('p1');
      await run('d');
      await chooseProject('p1');
      await run('t');

      expect(callsOf(updateTask)).toHaveLength(0);
      expect(callsOf(completeTask)).toHaveLength(1);
      expect(bodies(moveTask)).toEqual([{ list: 'INBOX', ticklerDate: addDays(localDate(), 1) }]);
    });

    it.each(['w', 's'])(
      'a blank new project name disables the confirm of the open prompt of key %s',
      async (key) => {
        await render([task('t1')]);
        await press('p');
        await press(key);
        expect(submit().disabled).toBe(false);

        await chooseProject('new', '  ');
        expect(submit().disabled).toBe(true);
        form().requestSubmit();
        await refresh();
        expect(callsOf(moveTask)).toHaveLength(0);
        expect(callsOf(createProject)).toHaveLength(0);

        const input = projectName()!;
        input.value = 'Garden shed';
        input.dispatchEvent(new Event('input'));
        await refresh();
        expect(submit().disabled).toBe(false);
      },
    );

    it('a blank new project name ignores the keys W and S', async () => {
      await render([task('t1')]);
      await press('p');
      await chooseProject('new', '');
      await press('w');
      await press('s');

      expect(element.querySelector('.prompt')).toBeNull();
      expect(callsOf(moveTask)).toHaveLength(0);
    });

    it('keeps the project a failed attempt created for the retry, with another item queued', async () => {
      await render([task('t1'), task('t2')]);
      answer = (fn) => (fn === moveTask ? Promise.reject(new Error('412')) : undefined);
      await press('p');
      await chooseProject('new', 'Plan the trip');
      await press('n');
      expect(callsOf(createProject)).toHaveLength(1);
      expect(title()).toBe('Item t1');

      // Either the created project or the kept "New project…" with its name: never None.
      const choice = projectSelect().value;
      expect(['new', 'p2']).toContain(choice);
      if (choice === 'new') expect(projectName()!.value).toBe('Plan the trip');
      answer = undefined;
      await press('n');

      expect(callsOf(createProject)).toHaveLength(1);
      expect(bodies(updateTask).at(-1)).toEqual({ projectId: 'p2' });
      expect(title()).toBe('Item t2');
      // t2 starts at None, not at the project created for t1.
      expect(projectSelect().value).toBe('');
    });

    it.each([
      ['w', 'Waiting'],
      ['s', 'Schedule'],
      ['m', 'Someday'],
    ])('key %s creates the new project, then files the item under it', async (key, label) => {
      await render([task('t1')]);
      await press('p');
      await chooseProject('new', ' Garden shed ');
      expect(button(label)!.disabled).toBe(false);
      await run(key);

      expect(bodies(createProject)).toEqual([{ title: 'Garden shed' }]);
      expect(bodies(updateTask)).toEqual([{ projectId: 'p2' }]);
      expect(callsOf(moveTask)).toHaveLength(1);
      expect(index(createProject)).toBeLessThan(index(updateTask));
      // Only Next makes the item the next step of a stalled project.
      expect(callsOf(setProjectNextStep)).toHaveLength(0);
    });
  });

  describe('processing', () => {
    it('runs an action from its button', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      button('Someday')!.click();
      await refresh();
      button('Do it')!.click();
      await refresh();
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't1', body: { list: 'SOMEDAY' } });
      expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't2' });
    });

    it('shows the progress and the items left until inbox zero', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      expect(progress()).toBe('0');
      await press('n');
      expect(progress()).toBe('50');
      expect(left()).toBe('1 item left');
      await press('n');
      expect(progress()).toBe('100');
      expect(left()).toBe('No items left');

      button('Back to the inbox')!.click();
      await refresh();
      expect(element.textContent).toContain('Your inbox is empty');
    });

    it('starts from the Process inbox button and goes back with Back to list', async () => {
      await render([task('t1')]);
      button('Process inbox')!.click();
      await refresh();
      expect(title()).toBe('Item t1');
      button('Back to list')!.click();
      await refresh();
      expect(element.querySelector('.desk')).toBeNull();
      expect(element.querySelectorAll('app-task-row').length).toBe(1);
    });

    it('starts each item with its own attributes, not the draft of the previous one', async () => {
      await render([task('t1'), task('t2', { energy: 'LOW' })]);
      await press('p');
      button('High')!.click();
      await refresh();
      await press('n');

      expect(title()).toBe('Item t2');
      expect(button('High')!.getAttribute('aria-pressed')).toBe('false');
      expect(button('Low')!.getAttribute('aria-pressed')).toBe('true');
      await press('n');
      expect(callsOf(updateTask).map((call) => call.params['id'])).toEqual(['t1']);
    });

    it('clears an attribute with null', async () => {
      await render([task('t1', { energy: 'LOW', contextIds: ['c1'] })]);
      await press('p');
      button('Low')!.click();
      button('@home')!.click();
      await refresh();
      await press('n');
      expect(callsOf(updateTask)[0].params['body']).toEqual({ energy: null, contextIds: [] });
    });

    it('saves the inline attributes before Do it', async () => {
      await render([task('t1')]);
      await press('p');
      button('Medium')!.click();
      button('@home')!.click();
      await refresh();

      await press('d');

      expect(callsOf(updateTask)[0].params).toMatchObject({
        id: 't1',
        'If-Match': '"1"',
        body: { energy: 'MEDIUM', contextIds: ['c1'] },
      });
      expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"2"' });
      const order = calls.map((call) => call.fn).filter((fn) => fn !== listProjects);
      expect(order.indexOf(updateTask)).toBeLessThan(order.indexOf(completeTask));
    });

    it('saves the inline attributes before a prompted action, with the prompt value', async () => {
      await render([task('t1')]);
      await press('p');
      button('Routine')!.click();
      button('15 min')!.click();
      await refresh();
      await press('s');
      // The draft survives opening the prompt.
      expect(button('Routine')!.getAttribute('aria-pressed')).toBe('true');
      element.querySelector<HTMLFormElement>('.prompt')!.requestSubmit();
      await refresh();

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(callsOf(updateTask)[0].params['body']).toEqual({
        creativity: 'ROUTINE',
        timeEstimateMin: 15,
      });
      expect(callsOf(moveTask)[0].params).toMatchObject({
        id: 't1',
        'If-Match': '"2"',
        body: { list: 'SCHEDULED', scheduledDate: addDays(localDate(), 1) },
      });
    });

    it('shows inbox zero when another device empties the inbox while processing', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      expect(progress()).toBe('0');

      inbox = [];
      resync.next();
      await refresh();

      expect(element.textContent).toContain('Inbox zero.');
      expect(left()).toBe('No items left');
      expect(progress()).toBe('100');
    });

    it('closes an open prompt when its item leaves the inbox elsewhere', async () => {
      await render([task('t1'), task('t2')]);
      await press('p');
      await press('s');
      expect(element.querySelector('.prompt')).not.toBeNull();

      inbox = [task('t2')];
      resync.next();
      await refresh();

      expect(title()).toBe('Item t2');
      expect(element.querySelector('.prompt')).toBeNull();
      await press('n');
      expect(callsOf(moveTask)).toHaveLength(1);
      expect(callsOf(moveTask)[0].params).toMatchObject({ id: 't2', body: { list: 'NEXT' } });
    });

    it('trashes without saving the draft attributes', async () => {
      await render([task('t1')]);
      await press('p');
      button('High')!.click();
      await refresh();
      await press('x');
      expect(callsOf(updateTask)).toHaveLength(0);
      expect(callsOf(deleteTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"1"' });
    });

    it('shows the notes of the item', async () => {
      await render([task('t1', { notesMd: 'Ask about the warranty' })]);
      await press('p');
      expect(element.querySelector('.notes')?.textContent).toContain('Ask about the warranty');
    });
  });
});
