import { HttpContext } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter } from '@angular/router';
import { Subject } from 'rxjs';
import {
  Api,
  ChangeEvent,
  createProject,
  createTask,
  CreateTaskRequest,
  getDashboardSummary,
  getTask,
  listChecklistItems,
  listContexts,
  listLinks,
  listProjects,
  listReminders,
  moveTask,
  ProjectResponse,
  TaskResponse,
  updateTask,
} from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { ApiError, SILENT_ERRORS } from '../../../core/http';
import { localDate } from '../data';
import { TaskDetail } from './task-detail';
import { AddableList } from './task-draft';

/** SPEC.md §5.3 "Add directly to a list": the task form in create mode. */

interface Call {
  fn: unknown;
  params: Record<string, unknown>;
  context?: HttpContext;
}

const UUID_V7 = /^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

const PROJECTS = [
  { id: 'p1', title: 'Kitchen', status: 'ACTIVE' },
  { id: 'p2', title: 'Old garden', status: 'COMPLETED' },
] as ProjectResponse[];

const settle = () => new Promise((resolve) => setTimeout(resolve));

/** A promise the test settles. */
function deferred<T>() {
  let resolve!: (value: T) => void;
  let reject!: (error: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

/** What the server answers to `POST /api/v1/tasks`. */
function createdFrom(body: CreateTaskRequest): TaskResponse {
  return {
    ...body,
    id: body.id!,
    contextIds: body.contextIds ?? [],
    position: 1,
    version: 1,
    createdAt: '2026-10-20T08:00:00Z',
    updatedAt: '2026-10-20T08:00:00Z',
  } as TaskResponse;
}

@Component({
  imports: [TaskDetail],
  template: `<app-task-detail
    [createIn]="list()"
    (created)="created.push($event)"
    (closed)="closed = closed + 1"
  />`,
})
class Host {
  readonly list = signal<AddableList>('NEXT');
  readonly created: TaskResponse[] = [];
  closed = 0;
}

describe('TaskDetail in create mode', () => {
  let calls: Call[];
  let element: HTMLElement;
  let host: Host;
  let answer: ((fn: unknown, params: Record<string, unknown>) => unknown) | undefined;

  const callsOf = (fn: unknown) => calls.filter((call) => call.fn === fn);
  const posts = () => callsOf(createTask).map((call) => call.params['body'] as CreateTaskRequest);

  async function refresh(): Promise<void> {
    for (let i = 0; i < 3; i++) {
      await settle();
      TestBed.tick();
    }
  }

  async function render(list: AddableList = 'NEXT'): Promise<void> {
    const fixture = TestBed.createComponent(Host);
    host = fixture.componentInstance;
    host.list.set(list);
    element = fixture.nativeElement;
    document.body.appendChild(element);
    fixture.detectChanges();
    await refresh();
  }

  const field = <T extends HTMLElement = HTMLInputElement>(selector: string) =>
    element.querySelector<T>(selector)!;
  const addButton = () => field<HTMLButtonElement>('button[type=submit]');
  const text = () => (element.textContent ?? '').replace(/\s+/g, ' ');
  const buttonNamed = (label: string) =>
    [...element.querySelectorAll<HTMLButtonElement>('button')].find(
      (button) =>
        button.textContent?.trim() === label || button.getAttribute('aria-label') === label,
    );
  const listOptions = () =>
    [...field<HTMLSelectElement>('#td-list').options].map((option) => option.value);

  async function type(selector: string, value: string): Promise<void> {
    const input = field<HTMLInputElement | HTMLTextAreaElement>(selector);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await refresh();
  }

  async function choose(selector: string, value: string): Promise<void> {
    const select = field<HTMLSelectElement>(selector);
    select.value = value;
    select.dispatchEvent(new Event('change'));
    await refresh();
  }

  async function add(): Promise<void> {
    addButton().click();
    await refresh();
  }

  async function key(target: HTMLElement, init: KeyboardEventInit): Promise<KeyboardEvent> {
    const event = new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init });
    target.dispatchEvent(event);
    await refresh();
    return event;
  }

  beforeEach(() => {
    calls = [];
    answer = undefined;
    const api = {
      invoke: async (fn: unknown, params: Record<string, unknown> = {}, context?: HttpContext) => {
        calls.push({ fn, params, context });
        const custom = answer?.(fn, params);
        if (custom) return custom;
        // The task being created does not exist on the server yet.
        if (fn === getTask) throw new ApiError(404, 'Not Found');
        if (fn === createTask) return createdFrom(params['body'] as CreateTaskRequest);
        if (fn === listChecklistItems) return { items: [] };
        if (fn === listContexts) return { items: [{ id: 'c1', name: '@home', position: 1 }] };
        if (fn === listProjects) return { items: PROJECTS };
        if (fn === listLinks) return { items: [] };
        if (fn === listReminders) return { items: [] };
        throw new Error('unexpected call');
      },
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: Api, useValue: api },
        {
          provide: ChangeEventsService,
          useValue: { resync$: new Subject<void>(), events$: () => new Subject<ChangeEvent>() },
        },
      ],
    });
  });

  afterEach(() => {
    element?.remove();
    vi.restoreAllMocks();
  });

  describe('opens an empty form on the view’s list', () => {
    for (const list of ['NEXT', 'WAITING', 'SCHEDULED', 'SOMEDAY'] as const) {
      it(`${list}: list preset, no title, nothing loaded or saved`, async () => {
        await render(list);

        expect(element.querySelector('form')).not.toBeNull();
        expect(field('#td-new-heading').textContent?.trim()).toBe('New task');
        expect(field<HTMLTextAreaElement>('#td-title').value).toBe('');
        expect(field<HTMLSelectElement>('#td-list').value).toBe(list);
        // The task only exists on the client until it is added.
        expect(callsOf(getTask)).toHaveLength(0);
        expect(posts()).toHaveLength(0);
        expect(addButton().textContent).toContain('Add task');
        expect(addButton().disabled).toBe(true);
      });
    }
  });

  it('offers every field of the edit form', async () => {
    await render('NEXT');

    expect(element.querySelector('#td-title')).not.toBeNull();
    expect(element.querySelector('#td-notes')).not.toBeNull();
    expect(element.querySelector('#td-list')).not.toBeNull();
    expect(element.querySelector('#td-project')).not.toBeNull();
    expect(text()).toContain('New project…');
    expect(text()).toContain('@home');
    expect(element.querySelector('app-energy-picker')).not.toBeNull();
    expect(element.querySelector('app-creativity-picker')).not.toBeNull();
    expect(element.querySelector('#td-estimate')).not.toBeNull();
    expect(element.querySelector('#td-due')).not.toBeNull();
    expect(element.querySelector('input[type=time]')).not.toBeNull();
    expect(element.querySelector('#td-repeat')).not.toBeNull();
  });

  it('hides what needs a saved task: checklist, reminders, links and the header actions', async () => {
    await render('NEXT');

    expect(element.querySelector('form')).not.toBeNull();
    expect(element.querySelector('app-task-checklist')).toBeNull();
    expect(element.querySelector('app-task-reminders')).toBeNull();
    expect(element.querySelector('app-linked-items')).toBeNull();
    expect(element.querySelector('button.complete')).toBeNull();
    expect(element.querySelector('button.delete')).toBeNull();
    expect(element.querySelector('button.to-calendar')).toBeNull();
    expect(element.querySelector('button.reference')).toBeNull();
    expect(callsOf(listChecklistItems)).toHaveLength(0);
    expect(callsOf(listReminders)).toHaveLength(0);
    expect(callsOf(listLinks)).toHaveLength(0);
  });

  it('offers every list but Tickler, and the list can be changed', async () => {
    await render('NEXT');
    expect(listOptions()).toEqual(['INBOX', 'NEXT', 'WAITING', 'SCHEDULED', 'SOMEDAY']);

    await type('#td-title', 'Learn the cello');
    await choose('#td-list', 'SOMEDAY');
    await add();

    expect(posts()).toEqual([expect.objectContaining({ list: 'SOMEDAY' })]);
  });

  it('moves focus to the title when it opens', async () => {
    await render('NEXT');
    expect(document.activeElement).toBe(field('#td-title'));
  });

  it('the dialog heading names the form for screen readers', async () => {
    await render('NEXT');
    expect(field('#td-new-heading').tagName).toBe('H2');
  });

  describe('required fields', () => {
    it('needs a title: empty or blank cannot be added', async () => {
      await render('NEXT');
      expect(addButton().disabled).toBe(true);

      await type('#td-title', '   ');
      expect(text()).toContain('Give the task a title.');
      expect(addButton().disabled).toBe(true);

      field('form').dispatchEvent(new Event('submit'));
      await refresh();
      await key(field('#td-title'), { key: 'Enter', ctrlKey: true });
      expect(posts()).toHaveLength(0);

      await type('#td-title', 'Call the plumber');
      expect(addButton().disabled).toBe(false);
    });

    it('Scheduled needs a scheduled date', async () => {
      await render('SCHEDULED');
      expect(element.querySelector('#td-scheduled')).not.toBeNull();
      await type('#td-title', 'Renew the passport');

      expect(text()).toContain('Scheduled tasks need a date.');
      expect(field('#td-scheduled').getAttribute('aria-invalid')).toBe('true');
      expect(addButton().disabled).toBe(true);
      field('form').dispatchEvent(new Event('submit'));
      await refresh();
      expect(posts()).toHaveLength(0);

      await type('#td-scheduled', '2026-11-02');
      await add();

      expect(posts()).toEqual([
        expect.objectContaining({
          title: 'Renew the passport',
          list: 'SCHEDULED',
          scheduledDate: '2026-11-02',
        }),
      ]);
    });

    it('switching to Scheduled in the form asks for the date', async () => {
      await render('NEXT');
      await type('#td-title', 'Renew the passport');
      await choose('#td-list', 'SCHEDULED');

      expect(element.querySelector('#td-scheduled')).not.toBeNull();
      expect(addButton().disabled).toBe(true);
    });
  });

  it('Waiting For waits since today and sends what it waits for', async () => {
    await render('WAITING');
    expect(field('#td-waiting-since').value).toBe(localDate());

    await type('#td-title', 'Quote for the roof');
    await type('#td-waiting', 'Roofer Ltd');
    await add();

    expect(posts()).toEqual([
      expect.objectContaining({
        title: 'Quote for the roof',
        list: 'WAITING',
        waitingForText: 'Roofer Ltd',
        waitingSince: localDate(),
      }),
    ]);
  });

  it('Add task creates exactly one task with a client UUIDv7 id, silently', async () => {
    await render('NEXT');
    await type('#td-title', '  Call the plumber ');
    await type('#td-estimate', '15');
    await type('#td-notes', 'Ask about the *boiler*');
    await choose('#td-project', 'p1');
    await add();

    expect(callsOf(createTask)).toHaveLength(1);
    const call = callsOf(createTask)[0];
    expect(call.context?.get(SILENT_ERRORS)).toBe(true);
    const body = call.params['body'] as CreateTaskRequest;
    expect(body.id).toMatch(UUID_V7);
    expect(body).toEqual({
      id: body.id,
      title: 'Call the plumber',
      list: 'NEXT',
      notesMd: 'Ask about the *boiler*',
      projectId: 'p1',
      timeEstimateMin: 15,
    });
    // Creating is not editing: no move, no patch.
    expect(callsOf(moveTask)).toHaveLength(0);
    expect(callsOf(updateTask)).toHaveLength(0);
    expect(host.created.map((task) => task.id)).toEqual([body.id]);
    expect(host.created[0].title).toBe('Call the plumber');
  });

  describe('High prio (SPEC.md §5.2)', () => {
    let snack: { open: ReturnType<typeof vi.fn> };
    let total: number;
    const box = () => field('#td-high-prio');

    beforeEach(() => {
      total = 0;
      snack = { open: vi.fn() };
      TestBed.overrideProvider(MatSnackBar, { useValue: snack });
      answer = (fn) =>
        fn === getDashboardSummary
          ? Promise.resolve({ highPrio: { total, items: [] } })
          : undefined;
    });

    async function flag(): Promise<void> {
      box().checked = true;
      box().dispatchEvent(new Event('change'));
      await refresh();
    }

    it('starts unchecked; a checked flag is sent with the new task, 3 open: no hint', async () => {
      total = 3;
      await render('NEXT');
      expect(box().checked).toBe(false);
      await type('#td-title', 'Fix the fictitious leak');
      await flag();
      await add();

      expect(posts()).toHaveLength(1);
      expect(posts()[0]).toMatchObject({ title: 'Fix the fictitious leak', highPrio: true });
      expect(callsOf(getDashboardSummary)).toHaveLength(1);
      expect(snack.open).not.toHaveBeenCalled();
    });

    it('4 open after adding a flagged task: the hint; the task is created anyway', async () => {
      total = 4;
      await render('WAITING');
      await type('#td-title', 'Fix the fictitious leak');
      await flag();
      await add();

      expect(posts()[0].highPrio).toBe(true);
      expect(host.created).toHaveLength(1);
      expect(snack.open).toHaveBeenCalledTimes(1);
      expect(snack.open.mock.calls[0][0]).toBe(
        'You now have 4 high-prio tasks. Are they all really above everything else?',
      );
    });

    it('an unflagged task is created without the flag and without counting', async () => {
      await render('NEXT');
      await type('#td-title', 'Fix the fictitious leak');
      await add();

      expect(posts()[0]).not.toHaveProperty('highPrio');
      expect(callsOf(getDashboardSummary)).toHaveLength(0);
    });

    it('cannot be set for a new Someday task', async () => {
      await render('SOMEDAY');
      expect(box().disabled).toBe(true);
      await type('#td-title', 'Learn the fictitious cello');
      await add();

      expect(posts()[0]).not.toHaveProperty('highPrio');
      expect(callsOf(getDashboardSummary)).toHaveLength(0);
    });
  });

  it('Ctrl+Enter adds the task too', async () => {
    await render('SOMEDAY');
    await type('#td-title', 'Learn the cello');
    await key(field('#td-title'), { key: 'Enter', ctrlKey: true });

    expect(posts()).toHaveLength(1);
    expect(host.created).toHaveLength(1);
  });

  it('a second Add while the first is on its way sends nothing more', async () => {
    const pending = deferred<TaskResponse>();
    answer = (fn) => (fn === createTask ? pending.promise : undefined);
    await render('NEXT');
    await type('#td-title', 'Call the plumber');

    addButton().click();
    await refresh();
    expect(addButton().disabled).toBe(true);
    expect(text()).toContain('Saving…');
    field('form').dispatchEvent(new Event('submit'));
    await key(field('#td-title'), { key: 'Enter', ctrlKey: true });

    expect(posts()).toHaveLength(1);
    pending.resolve(createdFrom(posts()[0]));
    await refresh();
    expect(host.created).toHaveLength(1);
  });

  it('a retry after a network error sends the same id, so it cannot duplicate the task', async () => {
    let failures = 1;
    answer = (fn) => {
      if (fn !== createTask || failures-- <= 0) return undefined;
      return Promise.reject(new ApiError(0, 'The server could not be reached.'));
    };
    await render('NEXT');
    await type('#td-title', 'Call the plumber');

    await add();
    expect(text()).toContain('The server could not be reached.');
    expect(host.created).toHaveLength(0);
    expect(host.closed).toBe(0);
    // The input stays for the retry.
    expect(field<HTMLTextAreaElement>('#td-title').value).toBe('Call the plumber');
    expect(addButton().disabled).toBe(false);

    await add();

    expect(posts()).toHaveLength(2);
    expect(posts()[1].id).toBe(posts()[0].id);
    expect(posts()[1]).toEqual(posts()[0]);
    expect(host.created).toHaveLength(1);
    expect(host.created[0].id).toBe(posts()[0].id);
  });

  it('an edit between the failed try and the retry keeps the id', async () => {
    let failures = 1;
    answer = (fn) => {
      if (fn !== createTask || failures-- <= 0) return undefined;
      return Promise.reject(new Error('socket hang up'));
    };
    await render('NEXT');
    await type('#td-title', 'Call the plumber');
    await add();
    expect(text()).toContain('Something went wrong. Try again.');

    await type('#td-title', 'Call the plumber today');
    await add();

    expect(posts().map((body) => body.title)).toEqual([
      'Call the plumber',
      'Call the plumber today',
    ]);
    expect(posts()[1].id).toBe(posts()[0].id);
  });

  it('shows field errors of a 400 under the field and creates nothing', async () => {
    answer = (fn) =>
      fn === createTask
        ? Promise.reject(
            new ApiError(400, 'Bad Request', undefined, undefined, undefined, [
              { field: 'title', message: 'Title is not allowed.' },
            ]),
          )
        : undefined;
    await render('NEXT');
    await type('#td-title', 'Call the plumber');
    await add();

    expect(field('#td-title-error').textContent).toContain('Title is not allowed.');
    expect(host.created).toHaveLength(0);
  });

  it('a 412 on create is not treated as an edit conflict (no reload of the task)', async () => {
    answer = (fn) =>
      fn === createTask ? Promise.reject(new ApiError(412, 'Precondition Failed')) : undefined;
    await render('NEXT');
    await type('#td-title', 'Call the plumber');
    await add();

    expect(callsOf(getTask)).toHaveLength(0);
    expect(text()).toContain('Precondition Failed');
    expect(text()).not.toContain('changed elsewhere');
  });

  describe('Cancel and Escape create nothing', () => {
    it('Cancel closes an untouched form without asking', async () => {
      const confirm = vi.spyOn(window, 'confirm');
      await render('NEXT');

      buttonNamed('Cancel')!.click();
      await refresh();

      expect(host.closed).toBe(1);
      expect(confirm).not.toHaveBeenCalled();
      expect(posts()).toHaveLength(0);
      expect(host.created).toHaveLength(0);
    });

    it('Escape closes an untouched form', async () => {
      await render('WAITING');
      const event = await key(field('#td-title'), { key: 'Escape' });

      expect(event.defaultPrevented).toBe(true);
      expect(host.closed).toBe(1);
      expect(posts()).toHaveLength(0);
    });

    it('the close button closes it too', async () => {
      await render('SOMEDAY');
      buttonNamed('Close')!.click();
      await refresh();

      expect(host.closed).toBe(1);
      expect(posts()).toHaveLength(0);
    });

    it('typed input is confirmed first; keeping it keeps the form open', async () => {
      const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
      await render('NEXT');
      await type('#td-title', 'Call the plumber');

      await key(field('#td-title'), { key: 'Escape' });
      expect(confirm).toHaveBeenCalledTimes(1);
      expect(host.closed).toBe(0);
      buttonNamed('Cancel')!.click();
      await refresh();
      expect(host.closed).toBe(0);

      confirm.mockReturnValue(true);
      await key(field('#td-title'), { key: 'Escape' });

      expect(host.closed).toBe(1);
      expect(posts()).toHaveLength(0);
      expect(host.created).toHaveLength(0);
    });

    it('Escape in the "New project…" title only cancels that field', async () => {
      await render('NEXT');
      await choose('#td-project', 'new-project');
      await key(field('#td-new-project'), { key: 'Escape' });

      expect(element.querySelector('#td-new-project')).toBeNull();
      expect(host.closed).toBe(0);
    });
  });

  describe('"New project…"', () => {
    const garage = { id: 'p9', title: 'Garage', status: 'ACTIVE' } as ProjectResponse;

    it('creates the project and assigns it; the task is created by Add task', async () => {
      answer = (fn) => (fn === createProject ? garage : undefined);
      await render('NEXT');
      await type('#td-title', 'Clear the shelves');
      await choose('#td-project', 'new-project');
      await type('#td-new-project', 'Garage');
      field<HTMLButtonElement>('.pair button.primary').click();
      await refresh();

      expect(callsOf(createProject).map((call) => call.params['body'])).toEqual([
        { title: 'Garage' },
      ]);
      expect(field<HTMLSelectElement>('#td-project').value).toBe('p9');
      expect(posts()).toHaveLength(0);

      await add();

      expect(posts()).toEqual([
        expect.objectContaining({ title: 'Clear the shelves', projectId: 'p9' }),
      ]);
    });
  });
});
