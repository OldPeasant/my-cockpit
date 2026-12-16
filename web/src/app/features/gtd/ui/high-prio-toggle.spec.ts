import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Api, getDashboardSummary, TaskResponse } from '../../../api/generated';
import { ApiError } from '../../../core/http';
import {
  canBeHighPrio,
  HIGH_PRIO_HINT_DURATION_MS,
  HIGH_PRIO_HINT_LIMIT,
  highPrioHint,
  HighPrioToggle,
  isHighPrioKey,
} from './high-prio-toggle';

function task(fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: 't1',
    title: 'Renew the fictitious permit',
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

const HINT_4 = 'You now have 4 high-prio tasks. Are they all really above everything else?';

/** A keydown as the browser sends it to `target` (no dispatch needed for `isHighPrioKey`). */
function keydown(init: KeyboardEventInit, target?: EventTarget): KeyboardEvent {
  const event = new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init });
  if (target) {
    let seen: KeyboardEvent | undefined;
    target.addEventListener('keydown', (e) => (seen = e as KeyboardEvent), { once: true });
    target.dispatchEvent(event);
    return seen!;
  }
  return event;
}

describe('highPrioHint', () => {
  it('is the sentence of SPEC.md §5.2 with the count', () => {
    expect(highPrioHint(4)).toBe(HINT_4);
    expect(highPrioHint(7)).toContain('You now have 7 high-prio tasks.');
  });
});

describe('canBeHighPrio', () => {
  it('allows open tasks of the active lists', () => {
    for (const list of ['INBOX', 'NEXT', 'WAITING', 'SCHEDULED'] as const) {
      expect(canBeHighPrio(task({ list }))).toBe(true);
    }
  });

  it('refuses Someday, a tickler and a done task', () => {
    expect(canBeHighPrio(task({ list: 'SOMEDAY' }))).toBe(false);
    expect(canBeHighPrio(task({ list: 'INBOX', ticklerDate: '2026-11-01' }))).toBe(false);
    expect(canBeHighPrio(task({ completedAt: '2026-10-20T09:00:00Z' }))).toBe(false);
  });
});

describe('isHighPrioKey', () => {
  let host: HTMLElement;

  beforeEach(() => {
    host = document.createElement('div');
    document.body.appendChild(host);
  });

  afterEach(() => host.remove());

  function inHost<T extends HTMLElement>(tag: string, setup?: (el: T) => void): T {
    const el = document.createElement(tag) as T;
    setup?.(el);
    host.appendChild(el);
    return el;
  }

  it('accepts a plain p and P outside text fields', () => {
    expect(isHighPrioKey(keydown({ key: 'p' }, host))).toBe(true);
    expect(isHighPrioKey(keydown({ key: 'P', shiftKey: true }, host))).toBe(true);
    // Checkboxes and buttons (the row's own controls) are not text fields.
    const box = inHost<HTMLInputElement>('input', (el) => (el.type = 'checkbox'));
    expect(isHighPrioKey(keydown({ key: 'p' }, box))).toBe(true);
    expect(isHighPrioKey(keydown({ key: 'p' }, inHost('button')))).toBe(true);
  });

  it('ignores P typed into inputs, textareas, selects and editable content', () => {
    const text = inHost<HTMLInputElement>('input', (el) => (el.type = 'text'));
    const search = inHost<HTMLInputElement>('input', (el) => (el.type = 'search'));
    const area = inHost('textarea');
    const select = inHost('select');
    const editable = inHost('div', (el) => (el.contentEditable = 'true'));

    for (const target of [text, search, area, select]) {
      expect(isHighPrioKey(keydown({ key: 'p' }, target))).toBe(false);
    }
    // jsdom does not compute isContentEditable; the guard is covered where the browser does.
    if (editable.isContentEditable) {
      expect(isHighPrioKey(keydown({ key: 'p' }, editable))).toBe(false);
    }
  });

  it('ignores modifiers, repeats, composition and an event already handled', () => {
    for (const modifier of ['ctrlKey', 'metaKey', 'altKey'] as const) {
      expect(isHighPrioKey(keydown({ key: 'p', [modifier]: true }, host))).toBe(false);
    }
    expect(isHighPrioKey(keydown({ key: 'p', repeat: true }, host))).toBe(false);
    expect(isHighPrioKey(keydown({ key: 'p', isComposing: true }, host))).toBe(false);

    const handled = new KeyboardEvent('keydown', { key: 'p', cancelable: true });
    handled.preventDefault();
    expect(isHighPrioKey(handled)).toBe(false);
  });

  it('ignores other keys', () => {
    for (const key of ['o', 'n', 'Enter', ' ', 'Escape']) {
      expect(isHighPrioKey(keydown({ key }, host))).toBe(false);
    }
  });
});

describe('HighPrioToggle', () => {
  let open: ReturnType<typeof vi.fn>;
  let invoke: ReturnType<typeof vi.fn>;
  let toggle: HighPrioToggle;
  /** The number of open high-prio tasks the fake server counts. */
  let total: number;

  beforeEach(() => {
    total = 0;
    open = vi.fn();
    invoke = vi.fn(async (fn: unknown) => {
      if (fn === getDashboardSummary) return { highPrio: { total, items: [] } };
      throw new Error('unexpected call');
    });
    TestBed.configureTestingModule({
      providers: [
        { provide: MatSnackBar, useValue: { open } },
        { provide: Api, useValue: { invoke } },
      ],
    });
    toggle = TestBed.inject(HighPrioToggle);
  });

  /** An `update` like `TaskStore.update`: answers the task with the patch applied. */
  const saving = () =>
    vi.fn(async (t: TaskResponse, patch: object) => ({ ...t, ...patch, version: t.version + 1 }));

  it('sets the flag with PATCH {highPrio: true} and resolves to the saved task', async () => {
    const update = saving();
    const value = task();

    const saved = await toggle.toggle(value, update);

    expect(update).toHaveBeenCalledExactlyOnceWith(value, { highPrio: true });
    expect(saved).toMatchObject({ id: 't1', highPrio: true, version: 2 });
  });

  it('clears the flag with PATCH {highPrio: false} without counting or hinting', async () => {
    const update = saving();
    total = 9;

    const saved = await toggle.toggle(task({ highPrio: true }), update);

    expect(update.mock.calls[0][1]).toEqual({ highPrio: false });
    expect(saved?.highPrio).toBe(false);
    expect(invoke).not.toHaveBeenCalled();
    expect(open).not.toHaveBeenCalled();
  });

  it('counts the open high-prio tasks with the dashboard summary after setting', async () => {
    await toggle.toggle(task(), saving());

    expect(invoke).toHaveBeenCalledExactlyOnceWith(getDashboardSummary, {
      sections: 'highPrio',
      limit: 1,
    });
  });

  it(`shows no hint with ${HIGH_PRIO_HINT_LIMIT} open high-prio tasks; the flag is set`, async () => {
    expect(HIGH_PRIO_HINT_LIMIT).toBe(3);
    total = 3;
    const update = saving();

    const saved = await toggle.toggle(task(), update);

    expect(update).toHaveBeenCalledTimes(1);
    expect(saved?.highPrio).toBe(true);
    expect(open).not.toHaveBeenCalled();
  });

  it('shows the non-blocking hint with 4 open high-prio tasks; the flag is set anyway', async () => {
    total = 4;
    const update = saving();

    const saved = await toggle.toggle(task(), update);

    expect(update).toHaveBeenCalledExactlyOnceWith(expect.anything(), { highPrio: true });
    expect(saved?.highPrio).toBe(true);
    expect(open).toHaveBeenCalledExactlyOnceWith(HINT_4, 'OK', {
      duration: HIGH_PRIO_HINT_DURATION_MS,
    });
    // Non-blocking: it goes away on its own.
    expect(HIGH_PRIO_HINT_DURATION_MS).toBeGreaterThan(0);
  });

  it('counts from the summary: well above the limit names the number', async () => {
    total = 12;
    await toggle.toggle(task(), saving());
    expect(open.mock.calls[0][0]).toContain('You now have 12 high-prio tasks.');
  });

  it('counts only after the update answered (the new flag is part of the total)', async () => {
    const order: string[] = [];
    invoke.mockImplementation(async () => {
      order.push('count');
      return { highPrio: { total: 4, items: [] } };
    });
    const update = vi.fn(async (t: TaskResponse) => {
      order.push('patch');
      return { ...t, highPrio: true };
    });

    await toggle.toggle(task(), update);

    expect(order).toEqual(['patch', 'count']);
  });

  it.each([
    ['Someday', { list: 'SOMEDAY' as const }],
    ['a tickler', { list: 'INBOX' as const, ticklerDate: '2026-11-01' }],
    ['a done task', { completedAt: '2026-10-20T09:00:00Z' }],
  ])('leaves %s alone: no PATCH, no hint', async (_name, fields) => {
    total = 4;
    const update = saving();

    await expect(toggle.toggle(task(fields), update)).resolves.toBeUndefined();

    expect(update).not.toHaveBeenCalled();
    expect(invoke).not.toHaveBeenCalled();
    expect(open).not.toHaveBeenCalled();
  });

  it('still clears a leftover flag on a done task', async () => {
    const update = saving();
    await toggle.toggle(task({ highPrio: true, completedAt: '2026-10-20T09:00:00Z' }), update);
    expect(update.mock.calls[0][1]).toEqual({ highPrio: false });
  });

  it('resolves undefined without a hint when the update fails (the store rolled back)', async () => {
    total = 4;
    const update = vi.fn().mockRejectedValue(new ApiError(412, 'Precondition Failed'));

    await expect(toggle.toggle(task(), update)).resolves.toBeUndefined();

    expect(invoke).not.toHaveBeenCalled();
    expect(open).not.toHaveBeenCalled();
  });

  describe('hintAfterSet', () => {
    it('shows nothing when the count fails', async () => {
      invoke.mockRejectedValue(new ApiError(503, 'Service Unavailable'));
      await expect(toggle.hintAfterSet()).resolves.toBeUndefined();
      expect(open).not.toHaveBeenCalled();
    });

    it('shows nothing when the summary has no high prio section', async () => {
      invoke.mockResolvedValue({});
      await toggle.hintAfterSet();
      expect(open).not.toHaveBeenCalled();
    });

    it('the flag stays set when the count fails after setting it', async () => {
      invoke.mockRejectedValue(new Error('offline'));
      const saved = await toggle.toggle(task(), saving());
      expect(saved?.highPrio).toBe(true);
    });
  });
});

describe('HighPrioToggle with the real MatSnackBar', () => {
  afterEach(() => TestBed.inject(MatSnackBar).dismiss());

  it('shows the hint text with an OK button', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: Api,
          useValue: { invoke: vi.fn().mockResolvedValue({ highPrio: { total: 4, items: [] } }) },
        },
      ],
    });

    await TestBed.inject(HighPrioToggle).hintAfterSet();
    await new Promise((resolve) => setTimeout(resolve));

    const container = document.querySelector('mat-snack-bar-container');
    expect(container?.textContent).toContain(HINT_4);
    const ok = [...(container?.querySelectorAll('button') ?? [])].find((b) =>
      b.textContent?.includes('OK'),
    );
    expect(ok).toBeDefined();
  });
});
