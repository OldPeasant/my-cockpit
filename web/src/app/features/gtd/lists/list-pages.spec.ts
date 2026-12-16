import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter, Router } from '@angular/router';
import { Subject } from 'rxjs';
import {
  Api,
  ChangeEvent,
  completeTask,
  createTask,
  getContact,
  getDashboardSummary,
  listContexts,
  listProjects,
  listTasks,
  moveTask,
  TaskResponse,
  uncompleteTask,
  updateTask,
} from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { addDays, localDate } from '../data';
import { TaskUndo } from '../ui';
import { LogbookPage } from './logbook-page';
import { ScheduledPage } from './scheduled-page';
import { SomedayPage } from './someday-page';
import { WaitingPage } from './waiting-page';

interface Call {
  fn: unknown;
  params: Record<string, unknown>;
}

function task(id: string, fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id,
    title: `Task ${id}`,
    list: 'WAITING',
    position: Number(id.replace(/\D/g, '')) || 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

const settle = () => new Promise((resolve) => setTimeout(resolve));
const today = localDate();

describe('GTD list pages', () => {
  let calls: Call[];
  let items: TaskResponse[];
  let element: HTMLElement;
  /** Makes the next call of `fn` fail. */
  let failing: unknown;
  let listFails: boolean;
  /** Calls of `held.fn` wait until the test calls `held.release()`. */
  let held: { fn: unknown; until: Promise<void>; release: () => void } | undefined;

  function hold(fn: unknown): void {
    let release!: () => void;
    const until = new Promise<void>((resolve) => (release = resolve));
    held = { fn, until, release };
  }

  const callsOf = (fn: unknown) => calls.filter((call) => call.fn === fn);
  const titles = () =>
    [...element.querySelectorAll('app-task-row .title')].map((e) => e.textContent?.trim());
  const headings = () =>
    [...element.querySelectorAll('.day-head')].map((e) =>
      e.textContent?.replace(/\s+/g, ' ').trim(),
    );
  const button = (label: string) =>
    [...element.querySelectorAll<HTMLButtonElement>('button')].find(
      (b) => b.getAttribute('aria-label') === label || b.textContent?.trim() === label,
    );

  async function render(
    component: Type<unknown>,
    tasks: TaskResponse[],
  ): Promise<ComponentFixture<unknown>> {
    items = tasks;
    const fixture = TestBed.createComponent(component);
    element = fixture.nativeElement;
    document.body.appendChild(element);
    await settle();
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  async function refresh(): Promise<void> {
    await settle();
    TestBed.tick();
    await settle();
    TestBed.tick();
  }

  async function click(target: HTMLElement | undefined): Promise<void> {
    expect(target).toBeDefined();
    target!.click();
    await refresh();
  }

  /** The open high-prio tasks the fake dashboard counts. */
  let highPrioTotal: number;

  beforeEach(() => {
    calls = [];
    failing = undefined;
    listFails = false;
    held = undefined;
    highPrioTotal = 0;
    const api = {
      invoke: async (fn: unknown, params: Record<string, unknown> = {}) => {
        calls.push({ fn, params });
        if (held && fn === held.fn) await held.until;
        if (fn === failing) {
          failing = undefined;
          throw new Error('refused');
        }
        if (fn === listTasks) {
          if (listFails) throw new Error('offline');
          return { items };
        }
        if (fn === listContexts || fn === listProjects) return { items: [] };
        if (fn === getContact) {
          if (params['id'] === 'c-anna') return { emails: [{ address: 'anna@example.test' }] };
          if (params['id'] === 'c-none') return { emails: [] };
          throw new Error('not found');
        }
        if (fn === createTask) {
          return task('new', { ...(params['body'] as object), list: 'NEXT' });
        }
        if (fn === getDashboardSummary) return { highPrio: { total: highPrioTotal, items: [] } };
        const current = items.find((t) => t.id === params['id'])!;
        if (fn === moveTask) return { ...current, ...(params['body'] as object), version: 2 };
        if (fn === updateTask) {
          const body = params['body'] as { highPrio?: boolean };
          // Like the server: setting the flag stores when, clearing it drops that time.
          const since =
            body.highPrio === undefined
              ? {}
              : { highPrioSince: body.highPrio ? '2026-12-16T08:00:00Z' : undefined };
          return { ...current, ...body, ...since, version: current.version + 1 };
        }
        if (fn === completeTask) return { ...current, completedAt: new Date().toISOString() };
        if (fn === uncompleteTask) return { ...current, completedAt: undefined, version: 2 };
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

  afterEach(() => element?.remove());

  describe('Waiting For', () => {
    const waiting = () => [
      task('t1', { title: 'Invoice', waitingSince: addDays(today, -2) }),
      task('t2', { title: 'Lease', waitingSince: addDays(today, -10), waitingForText: 'Alex' }),
      task('t3', { title: 'Parcel' }),
      task('t4', { title: 'Quote', waitingSince: today }),
    ];

    it('loads the WAITING list sorted by waitingSince, oldest first', async () => {
      await render(WaitingPage, waiting());

      expect(callsOf(listTasks)[0].params).toMatchObject({ list: 'WAITING' });
      expect(titles()).toEqual(['Lease', 'Invoice', 'Quote', 'Parcel']);
    });

    it('lists open high-prio tasks first, oldest flag first, then longest waiting first', async () => {
      await render(WaitingPage, [
        ...waiting(),
        task('t5', {
          title: 'Urgent reply',
          waitingSince: today,
          highPrio: true,
          highPrioSince: '2026-12-10T08:00:00Z',
        }),
        task('t6', {
          title: 'Older flag',
          waitingSince: addDays(today, -1),
          highPrio: true,
          highPrioSince: '2026-11-20T08:00:00Z',
        }),
      ]);

      expect(titles()).toEqual([
        'Older flag',
        'Urgent reply',
        'Lease',
        'Invoice',
        'Quote',
        'Parcel',
      ]);
    });

    it('shows how long each task waits and accents waits over a week', async () => {
      await render(WaitingPage, waiting());

      const ages = [...element.querySelectorAll('.age')];
      expect(ages.map((a) => a.textContent?.trim())).toEqual(['10 days', '2 days', 'Today']);
      expect(ages.map((a) => a.classList.contains('long'))).toEqual([true, false, false]);
      expect(element.querySelector('.who')?.textContent?.trim()).toBe('for Alex');
    });

    it('follow up creates a next action and keeps the waiting task', async () => {
      await render(WaitingPage, waiting());

      await click(button('Follow up on “Lease”'));

      expect(callsOf(createTask)[0].params['body']).toEqual({
        title: 'Follow up with Alex: Lease',
        list: 'NEXT',
        projectId: undefined,
      });
      expect(titles()).toContain('Lease');
      expect(titles()).not.toContain('Follow up with Alex: Lease');
      expect(element.querySelector('p.status[role=status]')?.textContent?.trim()).toBe(
        'Added “Follow up with Alex: Lease” to Next.',
      );
    });

    it('announces nothing when the follow up fails', async () => {
      await render(WaitingPage, waiting());
      failing = createTask;

      await click(button('Follow up on “Lease”'));

      expect(element.querySelector('p.status[role=status]')?.textContent?.trim()).toBe('');
      expect(button('Follow up on “Lease”')?.disabled).toBe(false);
    });

    it('shows an empty state', async () => {
      await render(WaitingPage, []);
      expect(element.textContent).toContain('Nothing to wait for.');
    });

    it('accents a wait only once it is longer than a week', async () => {
      await render(WaitingPage, [
        task('t1', { title: 'Eight', waitingSince: addDays(today, -8) }),
        task('t2', { title: 'Seven', waitingSince: addDays(today, -7) }),
        task('t3', { title: 'One', waitingSince: addDays(today, -1) }),
        task('t4', { title: 'Future', waitingSince: addDays(today, 3) }),
      ]);

      const ages = [...element.querySelectorAll('.age')];
      expect(ages.map((a) => a.textContent?.trim())).toEqual([
        '8 days',
        '7 days',
        '1 day',
        'Today',
      ]);
      expect(ages.map((a) => a.classList.contains('long'))).toEqual([true, false, false, false]);
    });

    it('follow up keeps the project of the waiting task', async () => {
      await render(WaitingPage, [
        task('t1', { title: 'Contract', waitingSince: today, projectId: 'p-fictional' }),
      ]);

      await click(button('Follow up on “Contract”'));

      expect(callsOf(createTask)[0].params['body']).toEqual({
        title: 'Follow up: Contract',
        list: 'NEXT',
        projectId: 'p-fictional',
      });
    });

    it('creates only one follow up while one is running', async () => {
      await render(WaitingPage, waiting());
      hold(createTask);

      await click(button('Follow up on “Lease”'));
      expect(button('Follow up on “Lease”')?.disabled).toBe(true);
      // A second click on the (re-enabled by force) button is ignored while the first runs.
      button('Follow up on “Lease”')!.disabled = false;
      await click(button('Follow up on “Lease”'));
      expect(button('Follow up on “Invoice”')?.disabled).toBe(false);

      held!.release();
      await refresh();

      expect(callsOf(createTask)).toHaveLength(1);
      expect(button('Follow up on “Lease”')?.disabled).toBe(false);
      expect(element.querySelector('p.status[role=status]')?.textContent?.trim()).toBe(
        'Added “Follow up with Alex: Lease” to Next.',
      );
    });

    it('shows a loading state until the list arrives', async () => {
      hold(listTasks);
      items = waiting();
      const fixture = TestBed.createComponent(WaitingPage);
      element = fixture.nativeElement;
      document.body.appendChild(element);
      await settle();
      fixture.detectChanges();

      expect(element.textContent).toContain('Loading…');
      expect(titles()).toEqual([]);

      held!.release();
      await refresh();
      expect(element.textContent).not.toContain('Loading…');
      expect(titles()).toHaveLength(4);
    });

    it('shows a load error with a retry', async () => {
      listFails = true;
      await render(WaitingPage, waiting());
      expect(element.querySelector('[role=alert]')?.textContent).toContain(
        'The list could not be loaded.',
      );

      listFails = false;
      await click(button('Try again'));
      expect(titles()).toHaveLength(4);
    });

    it('completes a task from its checkbox', async () => {
      await render(WaitingPage, waiting());

      await click(element.querySelector<HTMLElement>('[aria-label="Complete “Lease”"]')!);

      expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't2', 'If-Match': '"1"' });
      expect(titles()).not.toContain('Lease');
    });

    it('opens a task from its title', async () => {
      await render(WaitingPage, waiting());
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

      await click(element.querySelector<HTMLElement>('app-task-row .title')!);

      expect(navigate).toHaveBeenCalledWith(['/tasks', 't2']);
    });

    describe('Draft email', () => {
      async function draftFor(fields: Partial<TaskResponse>) {
        await render(WaitingPage, [task('t1', { title: 'Lease papers', ...fields })]);
        const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        await click(button('Draft an email about “Lease papers”'));
        return navigate;
      }

      it('opens compose to the linked contact’s first address with the task as subject', async () => {
        const navigate = await draftFor({
          waitingForContactId: 'c-anna',
          waitingForText: 'Bob <bob@example.test>',
        });

        expect(callsOf(getContact)[0].params).toMatchObject({ id: 'c-anna' });
        expect(navigate).toHaveBeenCalledWith(['/mail/compose'], {
          queryParams: { to: 'anna@example.test', subject: 'Lease papers' },
        });
      });

      it('falls back to the address in the waiting-for text when the contact has no email', async () => {
        const navigate = await draftFor({
          waitingForContactId: 'c-none',
          waitingForText: 'Bob <bob@example.test>',
        });

        expect(navigate).toHaveBeenCalledWith(['/mail/compose'], {
          queryParams: { to: 'bob@example.test', subject: 'Lease papers' },
        });
      });

      it('falls back to the waiting-for text when the contact cannot be loaded', async () => {
        const navigate = await draftFor({
          waitingForContactId: 'c-gone',
          waitingForText: 'bob@example.test',
        });

        expect(navigate).toHaveBeenCalledWith(['/mail/compose'], {
          queryParams: { to: 'bob@example.test', subject: 'Lease papers' },
        });
      });

      it('does not open compose when the page was left while the contact was loading', async () => {
        hold(getContact);
        const fixture = await render(WaitingPage, [
          task('t1', { title: 'Lease papers', waitingForContactId: 'c-anna' }),
        ]);
        const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        await click(button('Draft an email about “Lease papers”'));

        fixture.destroy();
        held!.release();
        await refresh();

        expect(navigate).not.toHaveBeenCalled();
      });

      it('opens compose once when Draft email is clicked again during the lookup', async () => {
        hold(getContact);
        await render(WaitingPage, [
          task('t1', { title: 'Lease papers', waitingForContactId: 'c-anna' }),
        ]);
        const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        await click(button('Draft an email about “Lease papers”'));
        await click(button('Draft an email about “Lease papers”'));

        held!.release();
        await refresh();

        expect(callsOf(getContact)).toHaveLength(2);
        expect(navigate).toHaveBeenCalledTimes(1);
        expect(navigate).toHaveBeenCalledWith(['/mail/compose'], {
          queryParams: { to: 'anna@example.test', subject: 'Lease papers' },
        });
      });

      it('leaves To empty for a plain name and asks for no contact without a link', async () => {
        const navigate = await draftFor({ waitingForText: 'Alex' });

        expect(callsOf(getContact)).toEqual([]);
        expect(navigate).toHaveBeenCalledWith(['/mail/compose'], {
          queryParams: { subject: 'Lease papers' },
        });
      });
    });
  });

  describe('undo after completing', () => {
    let undo: { completed: ReturnType<typeof vi.fn>; deleted: ReturnType<typeof vi.fn> };
    const reopenFromSnackbar = () => (undo.completed.mock.calls[0][1] as () => Promise<unknown>)();

    beforeEach(() => {
      undo = { completed: vi.fn().mockResolvedValue(false), deleted: vi.fn() };
      TestBed.overrideProvider(TaskUndo, { useValue: undo });
    });

    it.each([
      ['Waiting For', WaitingPage, task('t1', { title: 'Lease papers', list: 'WAITING' })],
      ['Someday', SomedayPage, task('t1', { title: 'Lease papers', list: 'SOMEDAY' })],
      [
        'Scheduled',
        ScheduledPage,
        task('t1', { title: 'Lease papers', list: 'SCHEDULED', scheduledDate: today }),
      ],
    ] as const)(
      '%s offers Undo, which reopens the task',
      async (_name, page: Type<unknown>, row) => {
        await render(page, [row]);

        await click(element.querySelector<HTMLElement>('[aria-label="Complete “Lease papers”"]')!);

        expect(undo.completed).toHaveBeenCalledTimes(1);
        expect(undo.completed.mock.calls[0][0]).toMatchObject({ id: 't1', title: 'Lease papers' });
        expect(titles()).not.toContain('Lease papers');

        await reopenFromSnackbar();
        await refresh();

        expect(callsOf(uncompleteTask)).toHaveLength(1);
        expect(callsOf(uncompleteTask)[0].params).toMatchObject({ id: 't1' });
        expect(titles()).toContain('Lease papers');
      },
    );

    it('offers no Undo when completing fails', async () => {
      await render(WaitingPage, [task('t1', { title: 'Lease papers' })]);
      failing = completeTask;

      await click(element.querySelector<HTMLElement>('[aria-label="Complete “Lease papers”"]')!);

      expect(undo.completed).not.toHaveBeenCalled();
      expect(titles()).toContain('Lease papers');
    });

    it('offers no Undo when reopening from the Logbook', async () => {
      await render(LogbookPage, [
        task('t1', { title: 'Paid rent', list: 'NEXT', completedAt: new Date().toISOString() }),
      ]);

      await click(element.querySelector<HTMLElement>('[aria-label="Reopen “Paid rent”"]')!);

      expect(callsOf(uncompleteTask)).toHaveLength(1);
      expect(undo.completed).not.toHaveBeenCalled();
    });
  });

  describe('P toggles high prio on the focused task (SPEC.md §5.3)', () => {
    let snack: { open: ReturnType<typeof vi.fn> };
    const HINT = 'You now have 4 high-prio tasks. Are they all really above everything else?';

    beforeEach(() => {
      snack = { open: vi.fn() };
      TestBed.overrideProvider(MatSnackBar, { useValue: snack });
    });

    const rowTitle = (title: string) =>
      [...element.querySelectorAll<HTMLButtonElement>('app-task-row .title')].find(
        (b) => b.textContent?.trim() === title,
      )!;

    async function press(target: HTMLElement, init: KeyboardEventInit = { key: 'p' }) {
      target.focus();
      target.dispatchEvent(
        new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init }),
      );
      await refresh();
    }

    const pages = [
      ['Waiting For', WaitingPage, { list: 'WAITING', waitingSince: today }],
      ['Scheduled', ScheduledPage, { list: 'SCHEDULED', scheduledDate: today }],
    ] as const;

    for (const [name, page, fields] of pages) {
      it(`${name}: P sets the flag with PATCH {highPrio: true} and lists the task first`, async () => {
        await render(page, [
          task('t1', { title: 'First errand', ...fields }),
          task('t2', { title: 'Second errand', ...fields }),
        ]);

        await press(rowTitle('Second errand'));

        expect(callsOf(updateTask).map((c) => c.params)).toEqual([
          { id: 't2', 'If-Match': '"1"', body: { highPrio: true } },
        ]);
        expect(titles()[0]).toBe('Second errand');
        expect(
          [...element.querySelectorAll('app-task-row')][0].querySelector('app-high-prio-badge'),
        ).not.toBeNull();
      });

      it(`${name}: P on a flagged task clears it`, async () => {
        await render(page, [
          task('t1', {
            title: 'Flagged errand',
            ...fields,
            highPrio: true,
            highPrioSince: '2026-12-01T08:00:00Z',
          }),
        ]);

        await press(rowTitle('Flagged errand'));

        expect(callsOf(updateTask)[0].params).toMatchObject({ body: { highPrio: false } });
        expect(callsOf(getDashboardSummary)).toHaveLength(0);
      });
    }

    it('P from the row checkbox works too; with a modifier or in an input it does nothing', async () => {
      await render(WaitingPage, [task('t1', { title: 'Lease papers', waitingSince: today })]);
      const check = element.querySelector<HTMLInputElement>('app-task-row input[type=checkbox]')!;
      await press(check, { key: 'p', ctrlKey: true });
      const input = document.createElement('input');
      element.appendChild(input);
      await press(input);
      expect(callsOf(updateTask)).toHaveLength(0);

      await press(check);

      expect(callsOf(updateTask)).toHaveLength(1);
      // Not completed by the key.
      expect(callsOf(completeTask)).toHaveLength(0);
    });

    it('shows no hint when the flag makes 3 open high-prio tasks', async () => {
      highPrioTotal = 3;
      await render(WaitingPage, [task('t1', { title: 'Lease papers', waitingSince: today })]);
      await press(rowTitle('Lease papers'));

      expect(callsOf(getDashboardSummary)).toHaveLength(1);
      expect(snack.open).not.toHaveBeenCalled();
    });

    it('shows the hint when the flag makes 4; the flag is set anyway', async () => {
      highPrioTotal = 4;
      await render(WaitingPage, [task('t1', { title: 'Lease papers', waitingSince: today })]);
      await press(rowTitle('Lease papers'));

      expect(callsOf(updateTask)[0].params).toMatchObject({ body: { highPrio: true } });
      expect(snack.open).toHaveBeenCalledTimes(1);
      expect(snack.open.mock.calls[0][0]).toBe(HINT);
      expect(element.querySelector('app-high-prio-badge')).not.toBeNull();
    });

    it('sends one PATCH when P is pressed again while the first is running', async () => {
      await render(WaitingPage, [task('t1', { title: 'Lease papers', waitingSince: today })]);
      hold(updateTask);

      await press(rowTitle('Lease papers'));
      await press(rowTitle('Lease papers'));
      held!.release();
      await refresh();

      expect(callsOf(updateTask)).toHaveLength(1);
    });

    it('keeps the task unflagged when the PATCH fails', async () => {
      await render(WaitingPage, [task('t1', { title: 'Lease papers', waitingSince: today })]);
      failing = updateTask;

      await press(rowTitle('Lease papers'));

      expect(callsOf(updateTask)).toHaveLength(1);
      expect(element.querySelector('app-high-prio-badge')).toBeNull();
      expect(snack.open).not.toHaveBeenCalled();
    });
  });

  describe('Someday', () => {
    const someday = () => [
      task('t2', { title: 'Learn Italian', list: 'SOMEDAY' }),
      task('t1', { title: 'Sail to Elba', list: 'SOMEDAY' }),
    ];

    it('loads the SOMEDAY list in list order', async () => {
      await render(SomedayPage, someday());

      expect(callsOf(listTasks)[0].params).toMatchObject({ list: 'SOMEDAY' });
      expect(titles()).toEqual(['Sail to Elba', 'Learn Italian']);
    });

    it('activate moves the task to Next and out of the list', async () => {
      await render(SomedayPage, someday());

      await click(button('Activate “Learn Italian”'));

      expect(callsOf(moveTask)[0].params).toMatchObject({
        id: 't2',
        'If-Match': '"1"',
        body: { list: 'NEXT' },
      });
      expect(titles()).toEqual(['Sail to Elba']);
    });

    it('brings the task back when activating fails', async () => {
      await render(SomedayPage, someday());
      failing = moveTask;

      await click(button('Activate “Learn Italian”'));

      expect(titles()).toEqual(['Sail to Elba', 'Learn Italian']);
      expect(button('Activate “Learn Italian”')?.disabled).toBe(false);
    });

    it('shows an empty state', async () => {
      await render(SomedayPage, []);
      expect(element.textContent).toContain('No someday ideas.');
    });

    it('completes a someday task from its checkbox', async () => {
      await render(SomedayPage, someday());

      await click(element.querySelector<HTMLElement>('[aria-label="Complete “Sail to Elba”"]')!);

      expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't1' });
      expect(titles()).toEqual(['Learn Italian']);
    });

    it('moves the task only once on a double activate', async () => {
      await render(SomedayPage, someday());
      hold(moveTask);
      const activate = button('Activate “Sail to Elba”')!;

      activate.click();
      activate.click();
      held!.release();
      await refresh();

      expect(callsOf(moveTask)).toHaveLength(1);
      expect(titles()).toEqual(['Learn Italian']);
    });
  });

  describe('Scheduled', () => {
    it('loads the SCHEDULED list grouped by date, earliest first', async () => {
      const later = addDays(today, 5);
      await render(ScheduledPage, [
        task('t3', { title: 'Renew passport', list: 'SCHEDULED', scheduledDate: later }),
        task('t1', { title: 'Book dentist', list: 'SCHEDULED', scheduledDate: addDays(today, 1) }),
        task('t2', { title: 'Water plants', list: 'SCHEDULED', scheduledDate: today }),
        task('t4', { title: 'Call bank', list: 'SCHEDULED', scheduledDate: later }),
      ]);

      expect(callsOf(listTasks)[0].params).toMatchObject({ list: 'SCHEDULED' });
      const [y, m, d] = later.split('-').map(Number);
      const laterLabel = new Date(y, m - 1, d).toLocaleDateString('en-US', {
        weekday: 'long',
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      });
      expect(headings()).toEqual(['Today', 'Tomorrow', laterLabel]);
      const groups = [...element.querySelectorAll('.day')].map((day) =>
        [...day.querySelectorAll('app-task-row .title')].map((e) => e.textContent?.trim()),
      );
      expect(groups).toEqual([['Water plants'], ['Book dentist'], ['Renew passport', 'Call bank']]);
    });

    it('lists open high-prio tasks first within their date group, keeping the dates', async () => {
      const later = addDays(today, 5);
      await render(ScheduledPage, [
        task('t1', { title: 'Book dentist', list: 'SCHEDULED', scheduledDate: later }),
        task('t2', { title: 'Water plants', list: 'SCHEDULED', scheduledDate: today }),
        task('t3', {
          title: 'Pay fictitious fine',
          list: 'SCHEDULED',
          scheduledDate: later,
          highPrio: true,
          highPrioSince: '2026-12-01T08:00:00Z',
        }),
        task('t4', { title: 'Call bank', list: 'SCHEDULED', scheduledDate: later }),
      ]);

      expect(headings()[0]).toBe('Today');
      expect(headings()).toHaveLength(2);
      const groups = [...element.querySelectorAll('.day')].map((day) =>
        [...day.querySelectorAll('app-task-row .title')].map((e) => e.textContent?.trim()),
      );
      expect(groups).toEqual([
        ['Water plants'],
        ['Pay fictitious fine', 'Book dentist', 'Call bank'],
      ]);
    });

    it('shows an empty state', async () => {
      await render(ScheduledPage, []);
      expect(element.textContent).toContain('Nothing scheduled.');
    });

    it('heads past dates with Yesterday and undated tasks with No date', async () => {
      await render(ScheduledPage, [
        task('t1', { title: 'Undated', list: 'SCHEDULED' }),
        task('t2', { title: 'Missed', list: 'SCHEDULED', scheduledDate: addDays(today, -1) }),
      ]);

      expect(headings()).toEqual(['Yesterday', 'No date']);
      expect(titles()).toEqual(['Missed', 'Undated']);
    });

    it('completes a scheduled task from its checkbox', async () => {
      await render(ScheduledPage, [
        task('t1', { title: 'Book dentist', list: 'SCHEDULED', scheduledDate: today }),
      ]);

      await click(element.querySelector<HTMLElement>('[aria-label="Complete “Book dentist”"]')!);

      expect(callsOf(completeTask)[0].params).toMatchObject({ id: 't1' });
      expect(element.textContent).toContain('Nothing scheduled.');
    });
  });

  describe('Logbook', () => {
    const at = (daysAgo: number, hour: number) => {
      const date = new Date();
      date.setDate(date.getDate() - daysAgo);
      date.setHours(hour, 0, 0, 0);
      return date.toISOString();
    };
    const done = () => [
      task('t1', { title: 'Paid rent', list: 'NEXT', completedAt: at(1, 9) }),
      task('t2', { title: 'Filed taxes', list: 'NEXT', completedAt: at(0, 8) }),
      task('t3', { title: 'Fixed bike', list: 'NEXT', completedAt: at(0, 7) }),
      task('t4', { title: 'Old thing', list: 'SOMEDAY', completedAt: at(9, 12) }),
    ];

    it('loads completed tasks of all lists grouped by day, newest first', async () => {
      await render(LogbookPage, done());

      const params = callsOf(listTasks)[0].params;
      expect(params).toMatchObject({ completed: true });
      expect(params['list']).toBeUndefined();
      expect(headings().slice(0, 2)).toEqual(['Today', 'Yesterday']);
      expect(headings()).toHaveLength(3);
      expect(titles()).toEqual(['Filed taxes', 'Fixed bike', 'Paid rent', 'Old thing']);
    });

    it('uncompletes a task from its checkbox and drops it from the logbook', async () => {
      await render(LogbookPage, done());

      await click(element.querySelector<HTMLElement>('[aria-label="Reopen “Paid rent”"]')!);

      expect(callsOf(uncompleteTask)[0].params).toMatchObject({ id: 't1', 'If-Match': '"1"' });
      expect(titles()).not.toContain('Paid rent');
    });

    it('keeps the task when uncompleting fails', async () => {
      await render(LogbookPage, done());
      failing = uncompleteTask;

      await click(element.querySelector<HTMLElement>('[aria-label="Reopen “Paid rent”"]')!);

      expect(titles()).toContain('Paid rent');
    });

    it('shows the high prio badge with its age on a done high prio task', async () => {
      await render(LogbookPage, [
        task('t1', {
          title: 'Paid rent',
          list: 'NEXT',
          completedAt: at(0, 8),
          highPrio: true,
          highPrioSince: at(5, 12),
        }),
        task('t2', { title: 'Fixed bike', list: 'NEXT', completedAt: at(0, 7) }),
      ]);

      const badges = [...element.querySelectorAll('app-task-row')].map((row) =>
        row.querySelector('app-high-prio-badge')?.textContent?.trim(),
      );
      expect(badges).toEqual(['High prio · 5 days', undefined]);
    });

    it('shows an empty state', async () => {
      await render(LogbookPage, []);
      expect(element.textContent).toContain('Nothing done yet.');
    });

    it('heads older days with their full date', async () => {
      await render(LogbookPage, done());

      const old = new Date(done()[3].completedAt!).toLocaleDateString('en-US', {
        weekday: 'long',
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      });
      expect(headings()[2]).toBe(old);
    });

    it('shows done tasks with a checked checkbox', async () => {
      await render(LogbookPage, done());

      const boxes = [...element.querySelectorAll<HTMLInputElement>('input[type=checkbox]')];
      expect(boxes).toHaveLength(4);
      expect(boxes.every((box) => box.checked)).toBe(true);
    });
  });

  describe.each([
    ['Someday', SomedayPage, { list: 'SOMEDAY' }],
    ['Scheduled', ScheduledPage, { list: 'SCHEDULED', scheduledDate: today }],
    ['Logbook', LogbookPage, { list: 'NEXT', completedAt: '2026-10-01T09:00:00Z' }],
  ] as const)('%s shared behavior', (_name, page, fields: Partial<TaskResponse>) => {
    it('shows a loading state until the list arrives', async () => {
      hold(listTasks);
      items = [task('t1', { title: 'Fictional item', ...fields })];
      const fixture = TestBed.createComponent<unknown>(page);
      element = fixture.nativeElement;
      document.body.appendChild(element);
      await settle();
      fixture.detectChanges();

      expect(element.textContent).toContain('Loading…');

      held!.release();
      await refresh();
      expect(element.textContent).not.toContain('Loading…');
      expect(titles()).toEqual(['Fictional item']);
    });

    it('opens a task from its title', async () => {
      await render(page, [task('t1', { title: 'Fictional item', ...fields })]);
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

      await click(element.querySelector<HTMLElement>('app-task-row .title')!);

      expect(navigate).toHaveBeenCalledWith(['/tasks', 't1']);
    });

    it('shows an error with a retry that loads the list', async () => {
      listFails = true;
      await render(page, [task('t1', { title: 'Fictional item', ...fields })]);
      expect(element.querySelector('[role=alert]')?.textContent).toContain(
        'The list could not be loaded.',
      );
      expect(titles()).toEqual([]);

      listFails = false;
      await click(button('Try again'));

      expect(element.querySelector('[role=alert]')).toBeNull();
      expect(titles()).toEqual(['Fictional item']);
      expect(callsOf(listTasks)).toHaveLength(2);
    });
  });

  describe('Add directly to the list (SPEC.md §5.3)', () => {
    /** The task forms opened, each answered by the test through its subject. */
    let forms: { list: string; closed: Subject<TaskResponse | undefined> }[];

    beforeEach(() => {
      forms = [];
      TestBed.overrideProvider(MatDialog, {
        useValue: {
          openDialogs: [],
          open: (_component: unknown, config: { data: { list: string } }) => {
            const closed = new Subject<TaskResponse | undefined>();
            forms.push({ list: config.data.list, closed });
            return { afterClosed: () => closed };
          },
        },
      });
    });

    async function answer(result: TaskResponse | undefined): Promise<void> {
      forms[0].closed.next(result);
      forms[0].closed.complete();
      await refresh();
    }

    const notice = () => element.querySelector('.add-notice')?.textContent?.trim();

    const pages = [
      { name: 'Waiting For', page: WaitingPage, list: 'WAITING', label: '+ Waiting for' },
      { name: 'Scheduled', page: ScheduledPage, list: 'SCHEDULED', label: '+ Scheduled' },
      { name: 'Someday', page: SomedayPage, list: 'SOMEDAY', label: '+ Someday' },
    ] as const;

    for (const { name, page, list, label } of pages) {
      describe(name, () => {
        const fields: Partial<TaskResponse> =
          list === 'SCHEDULED' ? { list, scheduledDate: addDays(today, 3) } : { list };

        it(`has a named "${label}" button that opens the form on ${list}`, async () => {
          await render(page, [task('t1', { title: 'Fictional item', ...fields })]);
          const add = element.querySelector<HTMLButtonElement>('button.add-task')!;
          expect(add.textContent?.trim()).toBe(label);
          expect(add.getAttribute('aria-label')).toBeTruthy();

          await click(add);

          expect(forms.map((form) => form.list)).toEqual([list]);
        });

        it('N opens the form on the list', async () => {
          await render(page, []);
          document.body.dispatchEvent(
            new KeyboardEvent('keydown', { key: 'n', bubbles: true, cancelable: true }),
          );
          await refresh();

          expect(forms.map((form) => form.list)).toEqual([list]);
        });

        it('shows the created task without a reload', async () => {
          await render(page, [task('t1', { title: 'Fictional item', ...fields })]);
          await click(element.querySelector<HTMLButtonElement>('button.add-task')!);
          await answer(task('t9', { title: 'Freshly added', ...fields }));

          expect(titles()).toContain('Freshly added');
          expect(titles()).toContain('Fictional item');
          expect(callsOf(listTasks)).toHaveLength(1);
          expect(notice()).toBe('');
        });

        it('a task saved to another list in the form is not shown here, and says so', async () => {
          await render(page, []);
          await click(element.querySelector<HTMLButtonElement>('button.add-task')!);
          await answer(task('t9', { title: 'Moved elsewhere', list: 'INBOX' }));

          expect(titles()).not.toContain('Moved elsewhere');
          expect(notice()).toBe('Added, hidden by the filter.');
        });

        it('cancelling the form changes nothing', async () => {
          await render(page, []);
          await click(element.querySelector<HTMLButtonElement>('button.add-task')!);
          await answer(undefined);

          expect(titles()).toEqual([]);
          expect(callsOf(createTask)).toHaveLength(0);
          expect(notice()).toBe('');
        });
      });
    }

    it('the Logbook has no Add button', async () => {
      await render(LogbookPage, []);
      expect(element.querySelector('app-add-task-button')).toBeNull();
    });
  });
});
