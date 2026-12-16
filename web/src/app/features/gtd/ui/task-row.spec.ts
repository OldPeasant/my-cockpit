import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ContextResponse, ProjectResponse, TaskResponse } from '../../../api/generated';
import { TaskRow } from './task-row';

const TODAY = '2026-10-20';

function task(fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: 't1',
    title: 'Call the plumber',
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

const HOME = { id: 'c1', name: '@home', color: '#ff0000', position: 1 } as ContextResponse;
const PHONE = { id: 'c2', name: '@phone', position: 2 } as ContextResponse;
const PROJECT = { id: 'p1', title: 'Renovate kitchen' } as ProjectResponse;

describe('TaskRow', () => {
  let fixture: ComponentFixture<TaskRow>;
  let element: HTMLElement;

  function render(value: TaskResponse, inputs: Record<string, unknown> = {}): void {
    fixture = TestBed.createComponent(TaskRow);
    fixture.componentRef.setInput('task', value);
    fixture.componentRef.setInput('today', TODAY);
    fixture.componentRef.setInput('contexts', new Map([HOME, PHONE].map((c) => [c.id, c])));
    fixture.componentRef.setInput('projects', new Map([[PROJECT.id, PROJECT]]));
    for (const [name, input] of Object.entries(inputs)) fixture.componentRef.setInput(name, input);
    fixture.detectChanges();
    element = fixture.nativeElement;
  }

  const chips = () =>
    [...element.querySelectorAll('.chip')].map((chip) => chip.textContent!.trim());

  it('shows the title, an unchecked checkbox and no chips for a bare task', () => {
    render(task());

    expect(element.querySelector('.title')?.textContent?.trim()).toBe('Call the plumber');
    const check = element.querySelector<HTMLInputElement>('input[type=checkbox]')!;
    expect(check.checked).toBe(false);
    expect(check.getAttribute('aria-label')).toBe('Complete “Call the plumber”');
    expect(chips()).toEqual([]);
  });

  it('shows chips for contexts, energy, estimate, due date and project', () => {
    render(
      task({
        contextIds: ['c2', 'c1', 'unknown'],
        energy: 'HIGH',
        timeEstimateMin: 90,
        dueDate: '2026-10-25',
        projectId: 'p1',
      }),
    );

    expect(chips()).toEqual([
      '@phone',
      '@home',
      'High energy',
      '1 h 30 min',
      'Due Oct 25',
      'Renovate kitchen',
    ]);
    expect(element.querySelector<HTMLElement>('.chip.context .dot')?.style.background).toBe('');
  });

  it('marks overdue and today due dates', () => {
    render(task({ dueDate: '2026-10-19' }));
    expect(element.querySelector('.chip.due.overdue')?.textContent?.trim()).toBe(
      'Overdue · Oct 19',
    );

    render(task({ dueDate: TODAY }));
    expect(element.querySelector('.chip.due.today')?.textContent?.trim()).toBe('Due today');
  });

  it('shows a done task checked, struck through and never overdue', () => {
    render(task({ completedAt: '2026-10-20T09:00:00Z', dueDate: '2026-10-01' }));

    const check = element.querySelector<HTMLInputElement>('input[type=checkbox]')!;
    expect(check.checked).toBe(true);
    expect(check.getAttribute('aria-label')).toBe('Reopen “Call the plumber”');
    expect(element.querySelector('.row.done')).not.toBeNull();
    expect(element.querySelector('.chip.due.overdue')).toBeNull();
  });

  it('colors the context dot and omits a project that is not known', () => {
    render(task({ contextIds: ['c1'], projectId: 'gone', timeEstimateMin: 0 }));

    expect(element.querySelector<HTMLElement>('.chip.context .dot')?.style.background).toContain(
      'rgb(255, 0, 0)',
    );
    expect(chips()).toEqual(['@home', '0 min']);
  });

  it('shows the high prio badge with its age first, also for a done task (Logbook)', () => {
    const since = new Date(2026, 9, 8, 9).toISOString();
    render(task({ highPrio: true, highPrioSince: since, contextIds: ['c1'] }));
    const badge = () => element.querySelector('.high-prio app-high-prio-badge');
    expect(badge()?.textContent?.trim()).toBe('High prio · 12 days');
    expect(element.querySelector('.chips li')?.classList).toContain('high-prio');

    render(task({ highPrio: true, highPrioSince: since, completedAt: '2026-10-19T10:00:00Z' }));
    expect(badge()?.textContent?.trim()).toBe('High prio · 12 days');
  });

  it('shows no high prio badge while the flag is off', () => {
    render(task({ highPrio: false }));
    expect(element.querySelector('app-high-prio-badge')).toBeNull();
  });

  it('shows no badge for a leftover flag time without the flag, nor a flag without its time', () => {
    render(task({ highPrio: false, highPrioSince: new Date(2026, 9, 8, 9).toISOString() }));
    expect(element.querySelector('app-high-prio-badge')).toBeNull();
    expect(element.querySelector('.chips li.high-prio')).toBeNull();

    render(task({ highPrio: true }));
    expect(element.querySelector('.chips li.high-prio')).toBeNull();
  });

  it('counts the badge age to the today of the row and shows the text, not only a color', () => {
    const since = new Date(2026, 9, 19, 18).toISOString();
    render(task({ highPrio: true, highPrioSince: since }));
    expect(element.querySelector('app-high-prio-badge')?.textContent?.trim()).toBe(
      'High prio · 1 day',
    );

    render(task({ highPrio: true, highPrioSince: since }), { today: '2026-10-19' });
    expect(element.querySelector('app-high-prio-badge')?.textContent?.trim()).toBe(
      'High prio · today',
    );
    expect(element.querySelector('app-high-prio-badge svg[aria-hidden="true"]')).not.toBeNull();
  });

  it('hides the project chip when showProject is off', () => {
    render(task({ projectId: 'p1' }), { showProject: false });
    expect(chips()).toEqual([]);
  });

  it('emits toggle from the checkbox without changing it, and open from the title', () => {
    const value = task();
    render(value);
    const toggled: TaskResponse[] = [];
    const opened: TaskResponse[] = [];
    fixture.componentInstance.toggleDone.subscribe((t) => toggled.push(t));
    fixture.componentInstance.open.subscribe((t) => opened.push(t));

    const check = element.querySelector<HTMLInputElement>('input[type=checkbox]')!;
    check.click();
    element.querySelector<HTMLButtonElement>('.title')!.click();

    expect(toggled).toEqual([value]);
    expect(opened).toEqual([value]);
    expect(check.checked).toBe(false);
  });

  describe('P key (SPEC.md §5.3)', () => {
    let prio: TaskResponse[];
    let toggled: TaskResponse[];
    let opened: TaskResponse[];

    function renderWatched(value: TaskResponse): void {
      render(value);
      document.body.appendChild(element);
      prio = [];
      toggled = [];
      opened = [];
      fixture.componentInstance.togglePrio.subscribe((t) => prio.push(t));
      fixture.componentInstance.toggleDone.subscribe((t) => toggled.push(t));
      fixture.componentInstance.open.subscribe((t) => opened.push(t));
    }

    afterEach(() => element?.remove());

    function press(target: HTMLElement, init: KeyboardEventInit): KeyboardEvent {
      const event = new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init });
      target.dispatchEvent(event);
      return event;
    }

    it('emits togglePrio with the task on P from the focused title or checkbox, and handles it', () => {
      const value = task();
      renderWatched(value);
      const title = element.querySelector<HTMLButtonElement>('.title')!;
      const check = element.querySelector<HTMLInputElement>('input[type=checkbox]')!;

      title.focus();
      const fromTitle = press(title, { key: 'p' });
      const fromCheck = press(check, { key: 'P', shiftKey: true });

      expect(prio).toEqual([value, value]);
      // Handled: page shortcuts (the Inbox's P = process) see defaultPrevented.
      expect(fromTitle.defaultPrevented).toBe(true);
      expect(fromCheck.defaultPrevented).toBe(true);
      // P neither completes nor opens the task.
      expect(toggled).toEqual([]);
      expect(opened).toEqual([]);
      expect(check.checked).toBe(false);
    });

    it('ignores P typed into an input or a textarea inside the row', () => {
      renderWatched(task());
      const row = element.querySelector('.row') ?? element;
      const input = document.createElement('input');
      input.type = 'text';
      const area = document.createElement('textarea');
      row.append(input, area);

      const inInput = press(input, { key: 'p' });
      const inArea = press(area, { key: 'p' });

      expect(prio).toEqual([]);
      expect(inInput.defaultPrevented).toBe(false);
      expect(inArea.defaultPrevented).toBe(false);
    });

    it('ignores P with a modifier, a repeat, and other keys', () => {
      renderWatched(task());
      const title = element.querySelector<HTMLButtonElement>('.title')!;

      for (const init of [
        { key: 'p', ctrlKey: true },
        { key: 'p', metaKey: true },
        { key: 'p', altKey: true },
        { key: 'p', repeat: true },
        { key: 'o' },
        { key: 'Enter' },
      ]) {
        expect(press(title, init).defaultPrevented).toBe(false);
      }
      expect(prio).toEqual([]);
    });

    it('emits the current task after the input changed', () => {
      renderWatched(task());
      const flagged = task({ highPrio: true, highPrioSince: '2026-10-19T08:00:00Z', version: 2 });
      fixture.componentRef.setInput('task', flagged);
      fixture.detectChanges();

      press(element.querySelector<HTMLButtonElement>('.title')!, { key: 'p' });

      expect(prio).toEqual([flagged]);
    });
  });
});
