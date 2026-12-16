import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Api, TaskResponse } from '../../../api/generated';
import { draftOf, highPrioAllowed, patchFor } from '../task-detail/task-draft';
import { HighPrioToggle } from './high-prio-toggle';

function task(fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: 't1',
    title: 'Water the fictitious plants',
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

describe('HighPrioToggle overlapping writes (CR-2)', () => {
  let toggle: HighPrioToggle;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: MatSnackBar, useValue: { open: vi.fn() } },
        {
          provide: Api,
          useValue: { invoke: vi.fn().mockResolvedValue({ highPrio: { total: 1, items: [] } }) },
        },
      ],
    });
    toggle = TestBed.inject(HighPrioToggle);
  });

  it('ignores a second toggle of the same task while the first is saved', async () => {
    let answer!: (saved: TaskResponse) => void;
    const update = vi.fn(
      () =>
        new Promise<TaskResponse>((resolve) => {
          answer = resolve;
        }),
    );
    const first = toggle.toggle(task(), update);
    expect(toggle.isSaving('t1')).toBe(true);
    expect(await toggle.toggle(task(), update)).toBeUndefined();
    expect(update).toHaveBeenCalledTimes(1);

    answer(task({ highPrio: true, version: 2 }));
    expect((await first)?.highPrio).toBe(true);
    expect(toggle.isSaving('t1')).toBe(false);
  });

  it('lets another task toggle meanwhile, and the same task again after a failure', async () => {
    let fail!: (error: unknown) => void;
    const update = vi.fn(
      (t: TaskResponse) =>
        new Promise<TaskResponse>((resolve, reject) => {
          if (t.id === 't1') fail = reject;
          else resolve({ ...t, highPrio: true });
        }),
    );
    const first = toggle.toggle(task(), update);
    expect((await toggle.toggle(task({ id: 't2' }), update))?.highPrio).toBe(true);

    fail(new Error('412'));
    expect(await first).toBeUndefined();
    expect(toggle.isSaving('t1')).toBe(false);
    const retry = vi.fn().mockResolvedValue(task({ highPrio: true }));
    expect((await toggle.toggle(task(), retry))?.highPrio).toBe(true);
  });
});

describe('highPrioAllowed for a done task (CR-3)', () => {
  const done = '2026-10-20T09:00:00Z';

  it('refuses newly flagging a done task, like canBeHighPrio', () => {
    const base = task({ completedAt: done });
    const draft = { ...draftOf(base), highPrio: true };
    expect(highPrioAllowed(draft, base)).toBe(false);
    expect(patchFor(base, draft)).toEqual({});
  });

  it('still allows clearing the flag of a done task', () => {
    const base = task({ completedAt: done, highPrio: true });
    expect(highPrioAllowed(draftOf(base), base)).toBe(true);
    expect(patchFor(base, { ...draftOf(base), highPrio: false })).toEqual({ highPrio: false });
    expect(patchFor(base, draftOf(base))).toEqual({});
  });

  it('allows flagging an open task', () => {
    const base = task();
    expect(highPrioAllowed(draftOf(base), base)).toBe(true);
    expect(patchFor(base, { ...draftOf(base), highPrio: true })).toEqual({ highPrio: true });
  });
});
