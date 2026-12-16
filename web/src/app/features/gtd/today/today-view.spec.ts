import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NEVER, Subject } from 'rxjs';
import {
  Api,
  completeTask,
  getDashboardSummary,
  listCalendars,
  listContexts,
  listHabits,
  listProjects,
  listTasks,
  TaskResponse,
  uncompleteTask,
  updateTask,
} from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { habit } from '../../habits/testing';
import { TaskUndo } from '../ui';
import { TASK_PAGE_SIZE } from '../data';
import { provideTodaySection, TODAY_SECTIONS, todaySectionProvider } from './today-sections';
import TodayView from './today-view';
import todayRoutes from './today.routes';

const YESTERDAY = '2026-10-19';
const TODAY = '2026-10-20';

function task(id: string, title: string, fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id,
    title,
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

const RENEW_PASSPORT = task('t-passport', 'Renew the passport', { dueDate: YESTERDAY });
const PAY_INVOICE = task('t-invoice', 'Pay the fictitious invoice', { dueDate: TODAY });
const WATER_PLANTS = task('t-plants', 'Water the plants', {
  list: 'SCHEDULED',
  scheduledDate: TODAY,
});

@Component({ selector: 'app-fake-events', template: '<h2>Calendar today</h2>' })
class FakeEvents {}

@Component({ selector: 'app-fake-habits', template: '<h2>Habits due</h2>' })
class FakeHabits {}

/** A request the test answers when it wants to. */
interface Call {
  params: Record<string, unknown>;
  resolve: (value: unknown) => void;
  reject: (error: unknown) => void;
}

type Invoke = (fn: unknown, params?: Record<string, unknown>) => Promise<unknown>;

/** Lets pending promise callbacks run. */
const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('today routes', () => {
  it('lazy-loads the Today view at the feature root, titled Today', async () => {
    const [route] = todayRoutes;
    expect(route.path).toBe('');
    expect(route.title).toBe('Today');
    expect(await route.loadComponent!()).toMatchObject({ default: TodayView });
  });

  it("registers the habits section, so the routed Today view shows today's habits", async () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 9, 22, 9, 30));
    try {
      const invoke = vi.fn<Invoke>((fn) =>
        Promise.resolve({
          items:
            fn === listHabits
              ? [habit('0192f0c4-0000-7000-8000-0000000000aa', { name: 'Stretch' })]
              : [],
        }),
      );
      TestBed.configureTestingModule({
        providers: [
          provideRouter([{ path: 'today', children: todayRoutes }]),
          { provide: Api, useValue: { invoke } },
          {
            provide: ChangeEventsService,
            useValue: { resync$: new Subject<void>(), events$: () => NEVER },
          },
        ],
      });
      const harness = await RouterTestingHarness.create();
      await harness.navigateByUrl('/today');
      for (let i = 0; i < 3; i++) {
        await settle();
        harness.detectChanges();
      }

      const root = harness.routeNativeElement!;
      const section = root.querySelector('.extension[data-section="habits"] app-today-habits');
      expect(section?.querySelector('#today-habits')?.textContent).toContain('Habits due');
      expect(section?.querySelector('.habit .name')?.textContent?.trim()).toBe('Stretch');
      expect(invoke).toHaveBeenCalledWith(listHabits, { archived: false }, expect.anything());
    } finally {
      vi.useRealTimers();
    }
  });
});

describe('TodayView', () => {
  let taskCalls: Call[];
  let api: { invoke: ReturnType<typeof vi.fn<Invoke>> };
  let fixture: ComponentFixture<TodayView>;
  let root: HTMLElement;

  function configure(providers: unknown[] = []): void {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        { provide: Api, useValue: api },
        {
          provide: ChangeEventsService,
          useValue: { resync$: new Subject<void>(), events$: () => NEVER },
        },
        ...(providers as []),
      ],
    });
  }

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 9, 20, 9, 30));
    taskCalls = [];
    api = {
      invoke: vi.fn<Invoke>((fn, params = {}) => {
        if (fn === listTasks) {
          return new Promise((resolve, reject) => taskCalls.push({ params, resolve, reject }));
        }
        if (fn === listProjects || fn === listContexts || fn === listCalendars)
          return Promise.resolve({ items: [] });
        if (fn === completeTask) {
          return Promise.resolve({ ...(params as object), completedAt: '2026-10-20T09:31:00Z' });
        }
        return Promise.reject(new Error(`unexpected call ${String(fn)}`));
      }),
    };
  });

  afterEach(() => vi.useRealTimers());

  async function render(): Promise<void> {
    fixture = TestBed.createComponent(TodayView);
    root = fixture.nativeElement;
    await refresh();
  }

  async function refresh(): Promise<void> {
    for (let i = 0; i < 3; i++) {
      await settle();
      fixture.detectChanges();
    }
  }

  const call = (key: 'due' | 'scheduled', value: string) =>
    taskCalls.filter((c) => c.params[key] === value).at(-1)!;

  /** Answers the three task requests (in reverse order, so the view can't rely on order). */
  async function answer(
    overdue: TaskResponse[],
    due: TaskResponse[],
    scheduled: TaskResponse[],
  ): Promise<void> {
    call('scheduled', 'today').resolve({ items: scheduled });
    call('due', 'today').resolve({ items: due });
    call('due', 'overdue').resolve({ items: overdue });
    await refresh();
  }

  const sectionIds = () =>
    [...root.querySelectorAll('section.group')].map((el) => el.getAttribute('aria-labelledby'));
  const titlesIn = (id: string) =>
    [...root.querySelectorAll(`section[aria-labelledby="today-${id}"] .title`)].map((el) =>
      el.textContent!.trim(),
    );
  const text = () => root.textContent!.replace(/\s+/g, ' ');

  it('loads overdue, due-today and scheduled tasks', async () => {
    configure();
    await render();

    expect(taskCalls.map((c) => c.params)).toEqual([
      { due: 'overdue', cursor: undefined, limit: TASK_PAGE_SIZE },
      { due: 'today', cursor: undefined, limit: TASK_PAGE_SIZE },
      { scheduled: 'today', cursor: undefined, limit: TASK_PAGE_SIZE },
    ]);
    expect(root.querySelector('h1')?.textContent?.trim()).toBe('Today');
    expect(root.querySelector('.date')?.textContent?.trim()).toBe('Tuesday, October 20, 2026');
  });

  it('shows a loading note until every section answered', async () => {
    configure();
    await render();
    expect(text()).toContain('Loading today…');

    call('due', 'overdue').resolve({ items: [RENEW_PASSPORT] });
    call('due', 'today').resolve({ items: [] });
    await refresh();
    expect(text()).toContain('Loading today…');

    call('scheduled', 'today').resolve({ items: [] });
    await refresh();
    expect(text()).not.toContain('Loading today…');
  });

  it('shows the three sections in order with their counts', async () => {
    configure();
    await render();
    await answer([RENEW_PASSPORT], [PAY_INVOICE], [WATER_PLANTS]);

    expect(sectionIds()).toEqual(['today-overdue', 'today-due', 'today-scheduled']);
    expect(titlesIn('overdue')).toEqual(['Renew the passport']);
    expect(titlesIn('due')).toEqual(['Pay the fictitious invoice']);
    expect(titlesIn('scheduled')).toEqual(['Water the plants']);
    expect(root.querySelector('#today-overdue')?.textContent?.replace(/\s+/g, ' ').trim()).toBe(
      'Overdue 1',
    );
    expect(root.querySelector('#today-due')?.textContent).toContain('Due today');
    expect(root.querySelector('#today-scheduled')?.textContent).toContain('Scheduled for today');
    expect(root.querySelector('section.group.overdue')?.getAttribute('aria-labelledby')).toBe(
      'today-overdue',
    );
  });

  it('hides sections without tasks', async () => {
    configure();
    await render();
    await answer([], [PAY_INVOICE], []);

    expect(sectionIds()).toEqual(['today-due']);
    expect(text()).not.toContain('Nothing overdue');
  });

  it('shows a task that is in two sections only once, in the first', async () => {
    const overdueAndScheduled = task('t-dentist', 'Book the dentist', {
      list: 'SCHEDULED',
      dueDate: YESTERDAY,
      scheduledDate: TODAY,
    });
    const dueAndScheduled = task('t-call', 'Call Alice Example', {
      list: 'SCHEDULED',
      dueDate: TODAY,
      scheduledDate: YESTERDAY,
      position: 2,
    });
    configure();
    await render();
    await answer(
      [overdueAndScheduled],
      [dueAndScheduled],
      [overdueAndScheduled, dueAndScheduled, WATER_PLANTS],
    );

    expect(titlesIn('overdue')).toEqual(['Book the dentist']);
    expect(titlesIn('due')).toEqual(['Call Alice Example']);
    expect(titlesIn('scheduled')).toEqual(['Water the plants']);
    expect(root.querySelectorAll('app-task-row')).toHaveLength(3);
  });

  it('lists open high-prio tasks first within each section, then the ones new today', async () => {
    const lateFlag = task('t-tax', 'File the fictitious tax form', {
      dueDate: YESTERDAY,
      highPrio: true,
      highPrioSince: '2026-10-18T08:00:00Z',
      position: 3,
    });
    const earlyFlag = task('t-fence', 'Fix the fence', {
      dueDate: YESTERDAY,
      highPrio: true,
      highPrioSince: '2026-10-02T08:00:00Z',
      position: 4,
    });
    const urgentDue = task('t-bill', 'Pay the fictitious bill', {
      dueDate: TODAY,
      highPrio: true,
      highPrioSince: '2026-10-19T08:00:00Z',
      position: 2,
    });
    const released = task('t-mail', 'Sort the old mail', { releasedOn: TODAY, position: 1 });
    const flaggedScheduled = task('t-car', 'Wash the car', {
      list: 'SCHEDULED',
      scheduledDate: TODAY,
      highPrio: true,
      highPrioSince: '2026-10-15T08:00:00Z',
      position: 5,
    });
    configure();
    await render();
    await answer(
      [RENEW_PASSPORT, lateFlag, earlyFlag],
      [PAY_INVOICE, urgentDue],
      [WATER_PLANTS, released, flaggedScheduled],
    );

    // The sections and their order stay; only the order within a section changes.
    expect(sectionIds()).toEqual(['today-overdue', 'today-due', 'today-scheduled']);
    expect(titlesIn('overdue')).toEqual([
      'Fix the fence',
      'File the fictitious tax form',
      'Renew the passport',
    ]);
    expect(titlesIn('due')).toEqual(['Pay the fictitious bill', 'Pay the fictitious invoice']);
    expect(titlesIn('scheduled')).toEqual([
      'Wash the car',
      'Sort the old mail',
      'Water the plants',
    ]);
  });

  it('does not lift a high-prio task out of the first section it is in', async () => {
    const overdueAndScheduled = task('t-fence', 'Fix the fence', {
      dueDate: YESTERDAY,
      scheduledDate: TODAY,
      list: 'SCHEDULED',
      highPrio: true,
      highPrioSince: '2026-10-02T08:00:00Z',
    });
    configure();
    await render();
    await answer(
      [RENEW_PASSPORT, overdueAndScheduled],
      [PAY_INVOICE],
      [overdueAndScheduled, WATER_PLANTS],
    );

    expect(titlesIn('overdue')).toEqual(['Fix the fence', 'Renew the passport']);
    expect(titlesIn('due')).toEqual(['Pay the fictitious invoice']);
    expect(titlesIn('scheduled')).toEqual(['Water the plants']);
    expect(root.querySelectorAll('app-task-row')).toHaveLength(4);
  });

  it('keeps tasks the server released to Next today in Scheduled for today', async () => {
    const released = task('t-mail', 'Sort the old mail', { releasedOn: TODAY, position: 0 });
    configure();
    await render();
    await answer([], [], [released, WATER_PLANTS]);

    expect(titlesIn('scheduled')).toEqual(['Sort the old mail', 'Water the plants']);
  });

  it('shows a released task that is also due today only once, under Due today', async () => {
    const releasedAndDue = task('t-call', 'Call Alice Example', {
      releasedOn: TODAY,
      dueDate: TODAY,
    });
    configure();
    await render();
    await answer([], [releasedAndDue], [releasedAndDue, WATER_PLANTS]);

    expect(titlesIn('due')).toEqual(['Call Alice Example']);
    expect(titlesIn('scheduled')).toEqual(['Water the plants']);
  });

  it('drops a released task from Scheduled for today when it is completed', async () => {
    const released = task('t-mail', 'Sort the old mail', { releasedOn: TODAY });
    configure();
    await render();
    await answer([], [], [released]);

    root
      .querySelector<HTMLInputElement>(
        'section[aria-labelledby="today-scheduled"] input[type=checkbox]',
      )!
      .click();
    await refresh();

    expect(api.invoke).toHaveBeenCalledWith(
      completeTask,
      expect.objectContaining({ id: released.id }),
    );
    expect(sectionIds()).toEqual([]);
  });

  it('says there is nothing today and links to the next actions', async () => {
    configure();
    await render();
    await answer([], [], []);

    expect(sectionIds()).toEqual([]);
    expect(text()).toContain('Nothing overdue, due or scheduled today.');
    const link = root.querySelector<HTMLAnchorElement>('.clear-day a')!;
    expect(link.textContent?.trim()).toBe('Pick a next action');
    expect(link.getAttribute('href')).toBe('/next');
  });

  it('shows an error when a section fails and retries only the failed one', async () => {
    configure();
    await render();
    call('due', 'overdue').resolve({ items: [RENEW_PASSPORT] });
    call('due', 'today').reject(new Error('503'));
    call('scheduled', 'today').resolve({ items: [] });
    await refresh();

    expect(root.querySelector('[role=alert]')?.textContent).toContain(
      "Today's tasks could not be loaded.",
    );
    const before = taskCalls.length;
    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    await refresh();

    expect(taskCalls.slice(before).map((c) => c.params['due'])).toEqual(['today']);
    taskCalls.at(-1)!.resolve({ items: [PAY_INVOICE] });
    await refresh();

    expect(root.querySelector('[role=alert]')).toBeNull();
    expect(sectionIds()).toEqual(['today-overdue', 'today-due']);
  });

  it('retries every failed section and shows the error until all have answered', async () => {
    configure();
    await render();
    call('due', 'overdue').reject(new Error('503'));
    call('due', 'today').resolve({ items: [PAY_INVOICE] });
    call('scheduled', 'today').reject(new Error('503'));
    await refresh();
    expect(root.querySelector('[role=alert]')).not.toBeNull();

    const before = taskCalls.length;
    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    await refresh();
    const retried = taskCalls.slice(before);
    expect(retried.map((c) => c.params)).toEqual([
      { due: 'overdue', cursor: undefined, limit: TASK_PAGE_SIZE },
      { scheduled: 'today', cursor: undefined, limit: TASK_PAGE_SIZE },
    ]);

    retried[0].resolve({ items: [RENEW_PASSPORT] });
    retried[1].reject(new Error('503'));
    await refresh();
    expect(root.querySelector('[role=alert]')).not.toBeNull();

    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    await refresh();
    taskCalls.at(-1)!.resolve({ items: [WATER_PLANTS] });
    await refresh();

    expect(root.querySelector('[role=alert]')).toBeNull();
    expect(sectionIds()).toEqual(['today-overdue', 'today-due', 'today-scheduled']);
  });

  it('shows open tasks of every list in the overdue and due-today sections', async () => {
    configure();
    await render();
    await answer(
      [task('t-wait', 'Chase the fictitious supplier', { list: 'WAITING', dueDate: YESTERDAY })],
      [task('t-someday', 'Return the library book', { list: 'SOMEDAY', dueDate: TODAY })],
      [],
    );

    expect(titlesIn('overdue')).toEqual(['Chase the fictitious supplier']);
    expect(titlesIn('due')).toEqual(['Return the library book']);
  });

  it('completes a task in its section', async () => {
    configure();
    await render();
    await answer([RENEW_PASSPORT], [PAY_INVOICE], []);

    root
      .querySelector<HTMLInputElement>('section[aria-labelledby="today-due"] input[type=checkbox]')!
      .click();
    await refresh();

    expect(api.invoke).toHaveBeenCalledWith(
      completeTask,
      expect.objectContaining({ id: PAY_INVOICE.id }),
    );
    expect(sectionIds()).toEqual(['today-overdue']);
  });

  describe('undo after completing', () => {
    let undo: { completed: ReturnType<typeof vi.fn>; deleted: ReturnType<typeof vi.fn> };

    beforeEach(() => {
      undo = { completed: vi.fn().mockResolvedValue(false), deleted: vi.fn() };
      const original = api.invoke.getMockImplementation()!;
      api.invoke.mockImplementation((fn: unknown, params?: Record<string, unknown>) => {
        if (fn === completeTask) {
          return Promise.resolve({
            ...PAY_INVOICE,
            completedAt: '2026-10-20T09:31:00Z',
            version: 2,
            needsNextStep: false,
          });
        }
        if (fn === uncompleteTask) return Promise.resolve({ ...PAY_INVOICE, version: 3 });
        return original(fn, params);
      });
    });

    it('offers Undo, which reopens the task into its section', async () => {
      configure([{ provide: TaskUndo, useValue: undo }]);
      await render();
      await answer([RENEW_PASSPORT], [PAY_INVOICE], []);

      root
        .querySelector<HTMLInputElement>(
          'section[aria-labelledby="today-due"] input[type=checkbox]',
        )!
        .click();
      await refresh();
      expect(sectionIds()).toEqual(['today-overdue']);
      expect(undo.completed).toHaveBeenCalledTimes(1);
      expect(undo.completed.mock.calls[0][0]).toMatchObject({ id: PAY_INVOICE.id });

      await (undo.completed.mock.calls[0][1] as () => Promise<unknown>)();
      await refresh();

      expect(api.invoke).toHaveBeenCalledWith(uncompleteTask, {
        id: PAY_INVOICE.id,
        'If-Match': '"2"',
      });
      expect(titlesIn('due')).toEqual(['Pay the fictitious invoice']);
    });

    it('offers no Undo when completing fails', async () => {
      const original = api.invoke.getMockImplementation()!;
      api.invoke.mockImplementation((fn: unknown, params?: Record<string, unknown>) =>
        fn === completeTask ? Promise.reject(new Error('409')) : original(fn, params),
      );
      configure([{ provide: TaskUndo, useValue: undo }]);
      await render();
      await answer([], [PAY_INVOICE], []);

      root.querySelector<HTMLInputElement>('section.group input[type=checkbox]')!.click();
      await refresh();

      expect(undo.completed).not.toHaveBeenCalled();
      expect(titlesIn('due')).toEqual(['Pay the fictitious invoice']);
    });
  });

  describe('P toggles high prio on the focused task (SPEC.md §5.3)', () => {
    let snack: { open: ReturnType<typeof vi.fn> };
    let total: number;

    beforeEach(() => {
      total = 0;
      snack = { open: vi.fn() };
      const original = api.invoke.getMockImplementation()!;
      api.invoke.mockImplementation((fn: unknown, params?: Record<string, unknown>) => {
        if (fn === getDashboardSummary) return Promise.resolve({ highPrio: { total, items: [] } });
        if (fn === updateTask) {
          const current = [RENEW_PASSPORT, PAY_INVOICE, WATER_PLANTS].find(
            (t) => t.id === params!['id'],
          )!;
          const body = params!['body'] as { highPrio: boolean };
          return Promise.resolve({
            ...current,
            ...body,
            highPrioSince: body.highPrio ? '2026-10-20T09:31:00Z' : undefined,
            version: current.version + 1,
          });
        }
        return original(fn, params);
      });
    });

    async function pressP(section: string, init: KeyboardEventInit = {}): Promise<void> {
      const row = root.querySelector<HTMLButtonElement>(
        `section[aria-labelledby="today-${section}"] .title`,
      )!;
      row.focus();
      row.dispatchEvent(
        new KeyboardEvent('keydown', { key: 'p', bubbles: true, cancelable: true, ...init }),
      );
      await refresh();
    }

    const patches = () => api.invoke.mock.calls.filter(([fn]) => fn === updateTask);
    const badgeIn = (section: string) =>
      root.querySelector(`section[aria-labelledby="today-${section}"] app-high-prio-badge`);

    it('sets the flag of the task in its section with PATCH {highPrio: true}', async () => {
      configure([{ provide: MatSnackBar, useValue: snack }]);
      await render();
      await answer([RENEW_PASSPORT], [PAY_INVOICE], [WATER_PLANTS]);

      await pressP('due');

      expect(patches()).toHaveLength(1);
      expect(patches()[0][1]).toMatchObject({
        id: PAY_INVOICE.id,
        'If-Match': '"1"',
        body: { highPrio: true },
      });
      expect(badgeIn('due')?.textContent).toContain('High prio');
      expect(badgeIn('overdue')).toBeNull();
    });

    it('clears a flag and ignores P with a modifier', async () => {
      configure([{ provide: MatSnackBar, useValue: snack }]);
      await render();
      const flagged = { ...RENEW_PASSPORT, highPrio: true, highPrioSince: '2026-10-01T08:00:00Z' };
      await answer([flagged], [], []);

      await pressP('overdue', { metaKey: true });
      expect(patches()).toHaveLength(0);

      await pressP('overdue');
      expect(patches()[0][1]).toMatchObject({ body: { highPrio: false } });
      expect(badgeIn('overdue')).toBeNull();
    });

    it('3 open high-prio tasks: no hint; 4: the hint, the flag set anyway', async () => {
      configure([{ provide: MatSnackBar, useValue: snack }]);
      await render();
      await answer([RENEW_PASSPORT], [PAY_INVOICE], []);

      total = 3;
      await pressP('overdue');
      expect(snack.open).not.toHaveBeenCalled();

      total = 4;
      await pressP('due');
      expect(snack.open).toHaveBeenCalledTimes(1);
      expect(snack.open.mock.calls[0][0]).toBe(
        'You now have 4 high-prio tasks. Are they all really above everything else?',
      );
      expect(badgeIn('due')).not.toBeNull();
    });
  });

  it('brings a task back into its section when completing it fails', async () => {
    const original = api.invoke.getMockImplementation()!;
    api.invoke.mockImplementation((fn: unknown, params?: Record<string, unknown>) =>
      fn === completeTask ? Promise.reject(new Error('409')) : original(fn, params),
    );
    configure();
    await render();
    await answer([RENEW_PASSPORT], [], []);

    root.querySelector<HTMLInputElement>('section.group input[type=checkbox]')!.click();
    await refresh();

    expect(titlesIn('overdue')).toEqual(['Renew the passport']);
  });

  it('opens a task on its title', async () => {
    configure();
    await render();
    await answer([RENEW_PASSPORT], [], []);

    root.querySelector<HTMLButtonElement>('section.group .title')!.click();
    await refresh();

    expect(TestBed.inject(Router).url).toBe(`/tasks/${RENEW_PASSPORT.id}`);
  });

  it("shows today's calendar events above the task sections", async () => {
    configure();
    await render();
    await answer([RENEW_PASSPORT], [], []);

    const events = root.querySelector('app-today-events');
    expect(events?.querySelector('#today-events')?.textContent).toContain('Calendar');
    const overdue = root.querySelector('section.group')!;
    expect(
      events!.compareDocumentPosition(overdue) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  describe('extension slots', () => {
    it('renders sections of other features after the task sections, ordered by order', async () => {
      configure([
        todaySectionProvider({ id: 'habits', order: 20, component: FakeHabits }),
        todaySectionProvider({ id: 'calendar', order: 10, component: FakeEvents }),
      ]);
      await render();
      await answer([RENEW_PASSPORT], [], []);

      const extensions = [...root.querySelectorAll('.extension')];
      expect(extensions.map((el) => el.getAttribute('data-section'))).toEqual([
        'calendar',
        'habits',
      ]);
      expect(extensions.map((el) => el.textContent?.trim())).toEqual([
        'Calendar today',
        'Habits due',
      ]);
      // After the task sections.
      const overdue = root.querySelector('section.group')!;
      expect(
        overdue.compareDocumentPosition(extensions[0]) & Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy();
    });

    it('renders the extension sections also while loading and on a day without tasks', async () => {
      configure([todaySectionProvider({ id: 'calendar', order: 10, component: FakeEvents })]);
      await render();
      expect(root.querySelector('app-fake-events')).not.toBeNull();

      await answer([], [], []);
      expect(text()).toContain('Nothing overdue, due or scheduled today.');
      expect(root.querySelector('app-fake-events')).not.toBeNull();
    });

    it('renders a section added with provideTodaySection (environment providers)', async () => {
      configure([provideTodaySection({ id: 'habits', order: 20, component: FakeHabits })]);
      await render();
      await answer([], [PAY_INVOICE], []);

      const extensions = [...root.querySelectorAll('.extension')];
      expect(extensions.map((el) => el.getAttribute('data-section'))).toEqual(['habits']);
      expect(extensions[0].textContent?.trim()).toBe('Habits due');
    });

    it('renders the extension sections also when the task sections fail', async () => {
      configure([todaySectionProvider({ id: 'calendar', order: 10, component: FakeEvents })]);
      await render();
      call('due', 'overdue').reject(new Error('503'));
      call('due', 'today').reject(new Error('503'));
      call('scheduled', 'today').reject(new Error('503'));
      await refresh();

      expect(root.querySelector('[role=alert]')).not.toBeNull();
      expect(root.querySelector('app-fake-events')).not.toBeNull();
    });

    it('renders no extension sections when no feature adds one', async () => {
      configure();
      await render();
      await answer([], [], []);

      expect(TestBed.inject(TODAY_SECTIONS, null)).toBeNull();
      expect(root.querySelectorAll('.extension')).toHaveLength(0);
    });
  });
});
