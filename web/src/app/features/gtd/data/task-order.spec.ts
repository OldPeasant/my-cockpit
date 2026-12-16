import { TaskResponse } from '../../../api/generated';
import { highPrioFirst, isNewToday, isOpenHighPrio } from './task-order';

const TODAY = '2026-12-16';

function task(id: string, fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id,
    title: `Task ${id}`,
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 1,
    ...fields,
  };
}

const ids = (tasks: readonly TaskResponse[]): string[] => tasks.map((t) => t.id);

describe('isOpenHighPrio', () => {
  it('is true for open tasks with highPrioSince', () => {
    expect(
      isOpenHighPrio(task('a', { highPrio: true, highPrioSince: '2026-12-01T08:00:00Z' })),
    ).toBe(true);
    expect(isOpenHighPrio(task('a'))).toBe(false);
    expect(
      isOpenHighPrio(
        task('a', { highPrioSince: '2026-12-01T08:00:00Z', completedAt: '2026-12-02T08:00:00Z' }),
      ),
    ).toBe(false);
  });
});

describe('highPrioFirst', () => {
  it('keeps the order without high-prio or new tasks', () => {
    const tasks = [task('c'), task('a'), task('b')];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['c', 'a', 'b']);
  });

  it('puts open high-prio tasks first, oldest flag first', () => {
    const tasks = [
      task('plain'),
      task('young', { highPrio: true, highPrioSince: '2026-12-10T09:00:00Z' }),
      task('old', { highPrio: true, highPrioSince: '2026-11-02T09:00:00Z' }),
      task('other'),
    ];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['old', 'young', 'plain', 'other']);
  });

  it('compares flag times as instants, not as strings', () => {
    const tasks = [
      task('utc', { highPrioSince: '2026-12-10T08:30:00Z' }),
      // 08:00 UTC, earlier although its text sorts later
      task('zurich', { highPrioSince: '2026-12-10T09:00:00+01:00' }),
    ];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['zurich', 'utc']);
  });

  it('keeps list order among high-prio tasks flagged at the same time', () => {
    const since = '2026-12-10T08:00:00Z';
    const tasks = [task('b', { highPrioSince: since }), task('a', { highPrioSince: since })];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['b', 'a']);
  });

  it('orders high prio, then New today, then the rest in their order', () => {
    const tasks = [
      task('rest1'),
      task('new1', { releasedOn: TODAY }),
      task('prio', { highPrioSince: '2026-12-01T08:00:00Z' }),
      task('rest2'),
      task('new2', { releasedOn: TODAY }),
    ];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['prio', 'new1', 'new2', 'rest1', 'rest2']);
  });

  it('lists a high-prio task new today once, in the high-prio block', () => {
    const tasks = [
      task('new', { releasedOn: TODAY }),
      task('both', { releasedOn: TODAY, highPrioSince: '2026-12-15T08:00:00Z' }),
    ];
    const sorted = highPrioFirst(tasks, TODAY);
    expect(ids(sorted)).toEqual(['both', 'new']);
    expect(isNewToday(sorted[0], TODAY)).toBe(true);
  });

  it('sorts tasks released earlier like any other task', () => {
    const tasks = [task('a'), task('b', { releasedOn: '2026-12-15' })];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['a', 'b']);
  });

  it('does not lift done high-prio tasks', () => {
    const tasks = [
      task('open'),
      task('done', {
        highPrioSince: '2026-12-01T08:00:00Z',
        completedAt: '2026-12-02T08:00:00Z',
      }),
    ];
    expect(ids(highPrioFirst(tasks, TODAY))).toEqual(['open', 'done']);
  });

  it('only reorders: a high-prio task removed by a filter or preset stays out', () => {
    const home = 'c-home';
    const errands = 'c-errands';
    const tasks = [
      task('home', { contextIds: [home] }),
      task('errand', { contextIds: [errands], highPrioSince: '2026-12-01T08:00:00Z' }),
      task('home-prio', { contextIds: [home], highPrioSince: '2026-12-05T08:00:00Z' }),
    ];
    const atHome = tasks.filter((t) => t.contextIds.includes(home));
    expect(ids(highPrioFirst(atHome, TODAY))).toEqual(['home-prio', 'home']);
  });

  it('does not change its input', () => {
    const tasks = [task('a'), task('b', { highPrioSince: '2026-12-01T08:00:00Z' })];
    highPrioFirst(tasks, TODAY);
    expect(ids(tasks)).toEqual(['a', 'b']);
  });
});
