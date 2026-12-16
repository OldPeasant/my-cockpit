import { HttpContext } from '@angular/common/http';
import { DestroyRef, inject, Injectable, signal, WritableSignal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { debounceTime, merge } from 'rxjs';
import {
  Api,
  BookmarkResponse,
  DashboardTaskResponse,
  getDashboardSummary,
  getWeeklyReviewStatus,
  HabitResponse,
  listBookmarks,
  listEventOccurrences,
  listHabits,
  listMailMessages,
  listNotes,
  listProjects,
  listTasks,
  ListTasks$Params,
  NoteResponse,
  OccurrenceResponse,
  ProjectResponse,
  TaskResponse,
  WeeklyReviewStatusResponse,
} from '../../api/generated';
import { ChangeEventsService } from '../../core/events';
import { SILENT_ERRORS } from '../../core/http';
import { addDays, localDate } from '../gtd/data';
import { WidgetId } from './dashboard-layout';

/** Page size of the lists a widget counts: beyond it, the count shows as "N+". */
export const PAGE = 50;
/** How far ahead the Upcoming events widget looks. */
export const UPCOMING_DAYS = 7;

/** A number that may be cut at a page size (`more`: there are more than `count`). */
export interface Count {
  readonly count: number;
  readonly more: boolean;
}

export interface TodayData {
  /** Overdue and due-today tasks, overdue first. */
  readonly tasks: readonly TaskResponse[];
  readonly events: readonly OccurrenceResponse[];
  /** Habits due today and how many of them are done. */
  readonly habitsDue: number;
  readonly habitsDone: number;
}

export interface InboxData {
  readonly tasks: Count;
  /** Unread messages in the unified Inbox of all mail accounts. */
  readonly unreadMail: Count;
}

/** What each widget shows. */
export interface WidgetData {
  today: TodayData;
  /** Open high-prio tasks of any list, oldest flag first; `total` counts all of them. */
  highPrio: { readonly items: readonly DashboardTaskResponse[]; readonly total: number };
  inbox: InboxData;
  upcoming: readonly OccurrenceResponse[];
  waitingOverdue: readonly TaskResponse[];
  stalledProjects: readonly ProjectResponse[];
  weeklyReview: WeeklyReviewStatusResponse;
  readLater: { readonly items: readonly BookmarkResponse[]; readonly more: boolean };
  pinnedNotes: { readonly items: readonly NoteResponse[]; readonly more: boolean };
}

/** A widget's data: loading (the first time), failed, or loaded. */
export type WidgetState<T> =
  | { readonly status: 'loading' }
  | { readonly status: 'error' }
  | { readonly status: 'ready'; readonly value: T };

/**
 * The change event types (`ChangeEvent.type`) after which a widget loads again. The server sends no
 * change event for weekly reviews, so the Last weekly review widget loads again only when the page
 * opens, when it is shown again and after an SSE resync.
 */
const SOURCES: Record<WidgetId, readonly string[]> = {
  today: ['TASK', 'EVENT', 'HABIT'],
  highPrio: ['TASK'],
  inbox: ['TASK', 'MAIL_FOLDER'],
  upcoming: ['EVENT', 'CALENDAR'],
  waitingOverdue: ['TASK'],
  stalledProjects: ['PROJECT', 'TASK'],
  weeklyReview: [],
  readLater: ['BOOKMARK'],
  pinnedNotes: ['NOTE'],
};

/**
 * Loads the data of the dashboard widgets (SPEC.md §8.7), each on its own, so a failing module only
 * breaks its widget. Only the widgets that are {@link show}n load; they load again (keeping their
 * data on screen) after a change event of their types and after an SSE resync. Errors are not
 * toasted: the widget shows them.
 */
@Injectable()
export class DashboardData {
  private readonly api = inject(Api);
  private readonly states = new Map<WidgetId, WritableSignal<WidgetState<unknown>>>();
  /** The newest request per widget; older answers are dropped. */
  private readonly seq = new Map<WidgetId, number>();
  private shown = new Set<WidgetId>();

  constructor() {
    const events = inject(ChangeEventsService);
    const destroyRef = inject(DestroyRef);
    for (const [id, types] of Object.entries(SOURCES) as [WidgetId, string[]][]) {
      merge(...types.map((type) => events.events$(type)))
        .pipe(debounceTime(300), takeUntilDestroyed(destroyRef))
        .subscribe(() => this.reload(id));
    }
    events.resync$
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe(() => this.shown.forEach((id) => this.reload(id)));
  }

  /** The state of widget `id`. */
  state<K extends WidgetId>(id: K): WidgetState<WidgetData[K]> {
    return this.signal(id)() as WidgetState<WidgetData[K]>;
  }

  /**
   * Sets the shown widgets. Those not loaded yet (or failed) load now; a loaded widget shown again
   * after being hidden loads again quietly (it may have missed change events while hidden); a
   * widget whose first load is still running is left alone.
   */
  show(ids: readonly WidgetId[]): void {
    const before = this.shown;
    this.shown = new Set(ids);
    for (const id of ids) {
      const status = this.signal(id)().status;
      if (status === 'ready') {
        if (!before.has(id)) void this.load(id, true);
      } else if (status === 'error' || !this.seq.has(id)) {
        void this.load(id);
      }
    }
  }

  /** Loads widget `id`; `quietly` keeps its data on screen and ignores a failure. */
  async load(id: WidgetId, quietly = false): Promise<void> {
    const seq = (this.seq.get(id) ?? 0) + 1;
    this.seq.set(id, seq);
    const state = this.signal(id);
    if (!quietly) state.set({ status: 'loading' });
    try {
      const value = await this.fetch(id);
      if (this.seq.get(id) === seq) state.set({ status: 'ready', value });
    } catch {
      if (this.seq.get(id) === seq && !quietly) state.set({ status: 'error' });
    }
  }

  private reload(id: WidgetId): void {
    if (!this.shown.has(id)) return;
    void this.load(id, this.signal(id)().status === 'ready');
  }

  private signal(id: WidgetId): WritableSignal<WidgetState<unknown>> {
    let state = this.states.get(id);
    if (!state) {
      state = signal<WidgetState<unknown>>({ status: 'loading' });
      this.states.set(id, state);
    }
    return state;
  }

  private fetch(id: WidgetId): Promise<WidgetData[WidgetId]> {
    switch (id) {
      case 'today':
        return this.today();
      case 'highPrio':
        return this.highPrio();
      case 'inbox':
        return this.inbox();
      case 'upcoming':
        return this.events(new Date(), UPCOMING_DAYS);
      case 'waitingOverdue':
        return this.tasks({ list: 'WAITING', due: 'overdue' });
      case 'stalledProjects':
        return this.api
          .invoke(listProjects, { status: 'ACTIVE', stalled: true, limit: PAGE }, silent())
          .then((page) => page.items);
      case 'weeklyReview':
        return this.api.invoke(getWeeklyReviewStatus, {}, silent());
      case 'readLater':
        return this.api
          .invoke(listBookmarks, { readLater: true, read: false, limit: PAGE }, silent())
          .then((page) => ({ items: page.items, more: !!page.nextCursor }));
      case 'pinnedNotes':
        return this.api.invoke(listNotes, { pinned: true, limit: PAGE }, silent()).then((page) => ({
          items: page.items,
          more: !!page.nextCursor,
        }));
    }
  }

  private async today(): Promise<TodayData> {
    const midnight = new Date();
    midnight.setHours(0, 0, 0, 0);
    const [overdue, due, events, habits] = await Promise.all([
      this.tasks({ due: 'overdue' }),
      this.tasks({ due: 'today' }),
      this.events(midnight, 1),
      this.api
        .invoke(listHabits, { archived: false }, silent())
        .then((list): HabitResponse[] => list.items),
    ]);
    const ids = new Set<string>();
    const tasks = [...overdue, ...due].filter((task) => !ids.has(task.id) && ids.add(task.id));
    const habitsDue = habits.filter((habit) => habit.stats.dueToday);
    return {
      tasks,
      events,
      habitsDue: habitsDue.length,
      habitsDone: habitsDue.filter((habit) => habit.stats.doneToday).length,
    };
  }

  /** The server's dashboard summary keeps the order (oldest flag first) and filters open tasks. */
  private async highPrio(): Promise<WidgetData['highPrio']> {
    const summary = await this.api.invoke(
      getDashboardSummary,
      { sections: 'highPrio', limit: PAGE },
      silent(),
    );
    const part = summary.highPrio;
    if (!part?.available) throw new Error('High prio tasks unavailable');
    return { items: part.items, total: part.total };
  }

  private async inbox(): Promise<InboxData> {
    const [tasks, mail] = await Promise.all([
      this.api.invoke(listTasks, { list: 'INBOX', limit: PAGE }, silent()),
      this.api.invoke(listMailMessages, { limit: PAGE }, silent()),
    ]);
    const unread = (mail.items ?? []).filter((message) => !message.seen).length;
    return {
      tasks: { count: tasks.items.length, more: !!tasks.nextCursor },
      unreadMail: {
        count: unread,
        // Only a page with unread mail may have cut some off: never "0+".
        more: unread > 0 && !!mail.nextCursor,
      },
    };
  }

  private tasks(params: ListTasks$Params): Promise<TaskResponse[]> {
    return this.api
      .invoke(listTasks, { ...params, limit: PAGE }, silent())
      .then((page) => page.items);
  }

  /** The occurrences from `from` for `days` local days (from midnight), cancelled ones left out. */
  private async events(from: Date, days: number): Promise<OccurrenceResponse[]> {
    const end = new Date(`${addDays(localDate(from), days)}T00:00:00`);
    const list = await this.api.invoke(
      listEventOccurrences,
      {
        from: from.toISOString(),
        to: end.toISOString(),
      },
      silent(),
    );
    return list.items.filter((occurrence) => occurrence.status !== 'CANCELLED');
  }
}

function silent(): HttpContext {
  return new HttpContext().set(SILENT_ERRORS, true);
}
