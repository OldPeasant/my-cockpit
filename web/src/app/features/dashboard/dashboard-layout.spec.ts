import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NotificationService, provideHttp } from '../../core/http';
import { fakeSettings } from '../settings/testing';
import {
  DashboardLayout,
  DEFAULT_LAYOUT,
  LAYOUT_SETTING,
  moveWidget,
  parseLayout,
  serializeLayout,
  setVisible,
  WIDGET_IDS,
} from './dashboard-layout';

const SETTINGS = '/api/v1/settings';
const tick = (): Promise<void> => new Promise((resolve) => setTimeout(resolve));

describe('dashboard layout', () => {
  it('defaults to every widget, shown, in the default order', () => {
    expect(parseLayout(undefined)).toEqual(DEFAULT_LAYOUT);
    expect(parseLayout([])).toEqual(DEFAULT_LAYOUT);
    expect(parseLayout('today')).toEqual(DEFAULT_LAYOUT);
    expect(DEFAULT_LAYOUT.map((slot) => slot.id)).toEqual([...WIDGET_IDS]);
  });

  it('reads the stored order and hidden widgets, then appends the missing ones', () => {
    const layout = parseLayout(['pinnedNotes', 'today:hidden', 'inbox']);
    expect(layout.slice(0, 3)).toEqual([
      { id: 'pinnedNotes', visible: true },
      { id: 'today', visible: false },
      { id: 'inbox', visible: true },
    ]);
    expect(layout.slice(3).map((slot) => slot.id)).toEqual(
      WIDGET_IDS.filter((id) => !['pinnedNotes', 'today', 'inbox'].includes(id)),
    );
    expect(layout.slice(3).every((slot) => slot.visible)).toBe(true);
  });

  it('skips unknown, repeated and non-text entries', () => {
    const layout = parseLayout([
      'weather',
      'inbox',
      'inbox:hidden',
      7,
      null,
      'today:hidden:hidden',
    ]);
    expect(layout[0]).toEqual({ id: 'inbox', visible: true });
    expect(layout).toHaveLength(WIDGET_IDS.length);
    expect(layout.find((slot) => slot.id === 'today')).toEqual({ id: 'today', visible: true });
  });

  it('round-trips through the setting value', () => {
    const layout = setVisible(moveWidget(DEFAULT_LAYOUT, 'readLater', -10), 'today', false);
    const stored = serializeLayout(layout);
    expect(stored[0]).toBe('readLater');
    expect(stored).toContain('today:hidden');
    expect(parseLayout(stored)).toEqual(layout);
  });

  it('has High prio right after Today by default', () => {
    expect(WIDGET_IDS.slice(0, 3)).toEqual(['today', 'highPrio', 'inbox']);
    expect(DEFAULT_LAYOUT.find((slot) => slot.id === 'highPrio')?.visible).toBe(true);
  });

  it('adds High prio, shown, to a layout stored before it existed, keeping the stored order', () => {
    const stored = [
      'pinnedNotes',
      'today',
      'inbox:hidden',
      'upcoming',
      'waitingOverdue',
      'stalledProjects',
      'weeklyReview',
      'readLater',
    ];
    const slots = parseLayout(stored);
    expect(slots.map((slot) => slot.id)).toEqual([
      ...stored.map((s) => s.split(':')[0]),
      'highPrio',
    ]);
    expect(slots.find((slot) => slot.id === 'highPrio')?.visible).toBe(true);
    expect(slots.find((slot) => slot.id === 'inbox')?.visible).toBe(false);
  });

  it('keeps High prio hidden when the stored layout hides it', () => {
    const slots = parseLayout(['highPrio:hidden', 'today']);
    expect(slots[0]).toEqual({ id: 'highPrio', visible: false });
  });

  it('moves a widget by an offset, clamped to the ends', () => {
    const ids = (layout: { id: string }[]) => layout.map((slot) => slot.id);
    expect(ids(moveWidget(DEFAULT_LAYOUT, 'inbox', 1)).slice(0, 4)).toEqual([
      'today',
      'highPrio',
      'upcoming',
      'inbox',
    ]);
    expect(ids(moveWidget(DEFAULT_LAYOUT, 'inbox', -5))[0]).toBe('inbox');
    expect(ids(moveWidget(DEFAULT_LAYOUT, 'today', 99)).at(-1)).toBe('today');
    expect(moveWidget(DEFAULT_LAYOUT, 'today', 0)).toEqual(DEFAULT_LAYOUT);
  });

  it('leaves a layout without the widget unchanged, and never changes its input', () => {
    const partial = DEFAULT_LAYOUT.filter((slot) => slot.id !== 'inbox');
    expect(moveWidget(partial, 'inbox', 1)).toEqual(partial);
    const before = [...DEFAULT_LAYOUT];
    moveWidget(DEFAULT_LAYOUT, 'today', 3);
    setVisible(DEFAULT_LAYOUT, 'today', false);
    expect(DEFAULT_LAYOUT).toEqual(before);
  });

  it('shows or hides only the given widget, and can show it again', () => {
    const hidden = setVisible(DEFAULT_LAYOUT, 'readLater', false);
    expect(hidden.filter((slot) => !slot.visible).map((slot) => slot.id)).toEqual(['readLater']);
    expect(hidden.map((slot) => slot.id)).toEqual([...WIDGET_IDS]);
    expect(setVisible(hidden, 'readLater', true)).toEqual(DEFAULT_LAYOUT);
  });

  it('skips a bare hidden suffix and keeps a fully hidden layout hidden', () => {
    expect(parseLayout([':hidden', ''])).toEqual(DEFAULT_LAYOUT);
    const allHidden = WIDGET_IDS.map((id) => `${id}:hidden`);
    expect(parseLayout(allHidden).every((slot) => !slot.visible)).toBe(true);
    expect(serializeLayout(parseLayout(allHidden))).toEqual(allHidden);
  });
});

describe('DashboardLayout', () => {
  let layout: DashboardLayout;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttp(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: NotificationService, useValue: { error: vi.fn(), info: vi.fn() } },
      ],
    });
    layout = TestBed.inject(DashboardLayout);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function loadSettings(stored: unknown[] = []): Promise<void> {
    const loading = layout.ensureLoaded();
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush(fakeSettings({ [LAYOUT_SETTING]: stored }), { headers: { ETag: '"3"' } });
    await loading;
  }

  it('shows the default layout until the settings are loaded, then the stored one', async () => {
    expect(layout.loaded()).toBe(false);
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);

    await loadSettings(['inbox', 'today:hidden']);

    expect(layout.loaded()).toBe(true);
    expect(layout.visible()[0]).toBe('inbox');
    expect(layout.visible()).not.toContain('today');
  });

  it('saves a hidden widget in the settings with the ETag, optimistically', async () => {
    await loadSettings();

    const saved = layout.setVisible('upcoming', false);
    await tick();
    expect(layout.visible()).not.toContain('upcoming');
    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.headers.get('If-Match')).toBe('"3"');
    const stored = serializeLayout(setVisible(DEFAULT_LAYOUT, 'upcoming', false));
    expect(req.request.body).toEqual({ [LAYOUT_SETTING]: stored });
    req.flush(fakeSettings({ [LAYOUT_SETTING]: stored }), { headers: { ETag: '"4"' } });
    await saved;

    expect(layout.slots()).toEqual(parseLayout(stored));
  });

  it('saves a new order, each change building on the previous one', async () => {
    await loadSettings(['pinnedNotes']);

    const first = layout.move('highPrio', -1);
    await tick();
    const firstReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    const afterFirst = firstReq.request.body[LAYOUT_SETTING] as string[];
    expect(afterFirst.slice(0, 3)).toEqual(['pinnedNotes', 'highPrio', 'today']);
    firstReq.flush(fakeSettings({ [LAYOUT_SETTING]: afterFirst }), { headers: { ETag: '"4"' } });
    await first;

    const second = layout.move('highPrio', -1);
    await tick();
    const secondReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(secondReq.request.headers.get('If-Match')).toBe('"4"');
    expect((secondReq.request.body[LAYOUT_SETTING] as string[]).slice(0, 2)).toEqual([
      'highPrio',
      'pinnedNotes',
    ]);
    secondReq.flush(fakeSettings({ [LAYOUT_SETTING]: secondReq.request.body[LAYOUT_SETTING] }));
    await second;
  });

  it('builds quick changes on each other while a save is unanswered', async () => {
    await loadSettings();

    const saves = [
      layout.move('today', 1),
      layout.move('today', 1),
      layout.setVisible('upcoming', false),
      layout.setVisible('pinnedNotes', false),
    ];
    const order = () =>
      layout
        .slots()
        .slice(0, 3)
        .map((slot) => slot.id);
    // Every change shows at once, before any save is answered.
    expect(order()).toEqual(['highPrio', 'inbox', 'today']);
    expect(layout.visible()).not.toContain('upcoming');
    expect(layout.visible()).not.toContain('pinnedNotes');

    let etag = 3;
    const bodies: string[][] = [];
    for (let i = 0; i < saves.length; i++) {
      await tick();
      const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
      expect(req.request.headers.get('If-Match')).toBe(`"${etag}"`);
      bodies.push(req.request.body[LAYOUT_SETTING] as string[]);
      etag++;
      req.flush(fakeSettings({ [LAYOUT_SETTING]: bodies[i] }), { headers: { ETag: `"${etag}"` } });
      // Still shown while the later saves are unanswered.
      expect(order()).toEqual(['highPrio', 'inbox', 'today']);
    }
    await Promise.all(saves);

    expect(bodies[0].slice(0, 3)).toEqual(['highPrio', 'today', 'inbox']);
    expect(bodies[1].slice(0, 3)).toEqual(['highPrio', 'inbox', 'today']);
    const last = bodies[3];
    expect(last.slice(0, 4)).toEqual(['highPrio', 'inbox', 'today', 'upcoming:hidden']);
    expect(last).toContain('pinnedNotes:hidden');
    expect(layout.slots()).toEqual(parseLayout(last));
  });

  it('drops a refused change but keeps the quick changes made after it', async () => {
    await loadSettings();

    const refused = layout.setVisible('upcoming', false);
    const kept = layout.setVisible('inbox', false);
    expect(layout.visible()).not.toContain('upcoming');
    expect(layout.visible()).not.toContain('inbox');
    await tick();
    http
      .expectOne({ method: 'PATCH', url: SETTINGS })
      .flush({ title: 'Bad Request', status: 400 }, { status: 400, statusText: 'Bad Request' });
    await expect(refused).rejects.toBeTruthy();
    await tick();

    expect(layout.visible()).toContain('upcoming');
    expect(layout.visible()).not.toContain('inbox');
    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    const stored = req.request.body[LAYOUT_SETTING] as string[];
    expect(stored).toContain('upcoming');
    expect(stored).toContain('inbox:hidden');
    req.flush(fakeSettings({ [LAYOUT_SETTING]: stored }));
    await kept;
    expect(layout.slots()).toEqual(parseLayout(stored));
  });

  it('builds a change made right after a reset on the default layout', async () => {
    await loadSettings(['pinnedNotes', 'inbox:hidden']);

    const reset = layout.reset();
    const hide = layout.setVisible('today', false);
    expect(layout.visible()[0]).toBe('highPrio');
    await tick();
    const resetReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(resetReq.request.body).toEqual({ [LAYOUT_SETTING]: null });
    resetReq.flush(fakeSettings({ [LAYOUT_SETTING]: [] }));
    await reset;
    await tick();

    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.body).toEqual({
      [LAYOUT_SETTING]: serializeLayout(setVisible(DEFAULT_LAYOUT, 'today', false)),
    });
    req.flush(fakeSettings({ [LAYOUT_SETTING]: req.request.body[LAYOUT_SETTING] }));
    await hide;
  });

  it('shows a reset, and a change made after it, while the reset save is unanswered', async () => {
    await loadSettings(['pinnedNotes', 'inbox:hidden']);

    const reset = layout.reset();
    await tick();
    const resetReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(resetReq.request.body).toEqual({ [LAYOUT_SETTING]: null });
    // The reset PATCH is unanswered: the default layout shows.
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    expect(layout.visible()).toEqual([...WIDGET_IDS]);

    const hide = layout.setVisible('today', false);
    await tick();
    const hidden = setVisible(DEFAULT_LAYOUT, 'today', false);
    expect(layout.slots()).toEqual(hidden);
    expect(layout.visible()).toEqual(WIDGET_IDS.filter((id) => id !== 'today'));

    resetReq.flush(fakeSettings({ [LAYOUT_SETTING]: [] }));
    await reset;
    expect(layout.slots()).toEqual(hidden);
    await tick();

    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.body).toEqual({ [LAYOUT_SETTING]: serializeLayout(hidden) });
    expect(layout.slots()).toEqual(hidden);
    req.flush(fakeSettings({ [LAYOUT_SETTING]: req.request.body[LAYOUT_SETTING] }));
    await hide;
    expect(layout.slots()).toEqual(hidden);
  });

  it('drops a refused reset it showed, and saves the change queued behind it on the stored layout', async () => {
    const storedLayout = ['pinnedNotes', 'inbox:hidden'];
    await loadSettings(storedLayout);

    const reset = layout.reset();
    const hide = layout.setVisible('today', false);
    await tick();
    const resetReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    // While the reset PATCH is unanswered, the reset and the change after it both show.
    expect(layout.slots()).toEqual(setVisible(DEFAULT_LAYOUT, 'today', false));

    resetReq.flush(
      { title: 'Bad Request', status: 400 },
      { status: 400, statusText: 'Bad Request' },
    );
    await expect(reset).rejects.toBeTruthy();
    const expected = setVisible(parseLayout(storedLayout), 'today', false);
    expect(layout.slots()).toEqual(expected);
    await tick();

    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.body).toEqual({ [LAYOUT_SETTING]: serializeLayout(expected) });
    req.flush(fakeSettings({ [LAYOUT_SETTING]: req.request.body[LAYOUT_SETTING] }));
    await hide;
    expect(layout.slots()).toEqual(expected);
  });

  it('shows a reset queued behind an unanswered change until the reset itself is saved', async () => {
    await loadSettings(['pinnedNotes']);

    const hide = layout.setVisible('inbox', false);
    const reset = layout.reset();
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    await tick();
    const hideReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    hideReq.flush(fakeSettings({ [LAYOUT_SETTING]: hideReq.request.body[LAYOUT_SETTING] }));
    await hide;
    // The hidden Inbox is stored now, but the reset still waits for its save: it keeps showing.
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    await tick();

    const resetReq = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(resetReq.request.body).toEqual({ [LAYOUT_SETTING]: null });
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    resetReq.flush(fakeSettings({ [LAYOUT_SETTING]: [] }));
    await reset;
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
  });

  it('loads the settings before a change, so the stored layout is not overwritten', async () => {
    const saved = layout.setVisible('today', false);
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush(fakeSettings({ [LAYOUT_SETTING]: ['readLater:hidden'] }), {
        headers: { ETag: '"8"' },
      });
    await tick();
    await tick();

    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    const stored = req.request.body[LAYOUT_SETTING] as string[];
    expect(stored[0]).toBe('readLater:hidden');
    expect(stored).toContain('today:hidden');
    req.flush(fakeSettings({ [LAYOUT_SETTING]: stored }));
    await saved;
  });

  it('rolls a refused change back', async () => {
    await loadSettings();

    const saved = layout.setVisible('inbox', false);
    await tick();
    expect(layout.visible()).not.toContain('inbox');
    http
      .expectOne({ method: 'PATCH', url: SETTINGS })
      .flush({ title: 'Bad Request', status: 400 }, { status: 400, statusText: 'Bad Request' });
    await expect(saved).rejects.toBeTruthy();

    expect(layout.visible()).toContain('inbox');
  });

  it('does not load the settings again once they are loaded', async () => {
    await loadSettings(['inbox']);

    await layout.ensureLoaded();
    // http.verify() in afterEach fails on a second GET.
    expect(layout.visible()[0]).toBe('inbox');
  });

  it('fails ensureLoaded when the settings cannot be loaded, keeping the default layout', async () => {
    const loading = layout.ensureLoaded();
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush({ title: 'Boom', status: 500 }, { status: 500, statusText: 'Server Error' });

    await expect(loading).rejects.toBeTruthy();
    expect(layout.loaded()).toBe(false);
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
  });

  it('drops a change when the settings cannot be loaded, and saves the next one once they load', async () => {
    const failed = layout.setVisible('today', false);
    expect(layout.visible()).not.toContain('today');
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush({ title: 'Boom', status: 500 }, { status: 500, statusText: 'Server Error' });
    await expect(failed).rejects.toBeTruthy();

    // No PATCH was sent (http.verify() in afterEach), and the change no longer shows.
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);

    const saved = layout.setVisible('inbox', false);
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush(fakeSettings({ [LAYOUT_SETTING]: ['readLater'] }), { headers: { ETag: '"5"' } });
    await tick();
    await tick();
    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    const stored = req.request.body[LAYOUT_SETTING] as string[];
    expect(stored[0]).toBe('readLater');
    expect(stored).toContain('inbox:hidden');
    expect(stored).toContain('today');
    req.flush(fakeSettings({ [LAYOUT_SETTING]: stored }));
    await saved;
    expect(layout.slots()).toEqual(parseLayout(stored));
  });

  it('applies every change made before the settings are loaded on the stored layout', async () => {
    const saves = [layout.setVisible('today', false), layout.move('pinnedNotes', -10)];
    expect(layout.visible()[0]).toBe('pinnedNotes');
    expect(layout.visible()).not.toContain('today');
    for (const get of http.match({ method: 'GET', url: SETTINGS })) {
      get.flush(fakeSettings({ [LAYOUT_SETTING]: ['readLater:hidden'] }), {
        headers: { ETag: '"2"' },
      });
    }

    const bodies: string[][] = [];
    for (let i = 0; i < saves.length; i++) {
      await tick();
      await tick();
      const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
      bodies.push(req.request.body[LAYOUT_SETTING] as string[]);
      req.flush(fakeSettings({ [LAYOUT_SETTING]: bodies[i] }));
    }
    await Promise.all(saves);

    expect(bodies[0][0]).toBe('readLater:hidden');
    expect(bodies[0]).toContain('today:hidden');
    expect(bodies[1].slice(0, 2)).toEqual(['pinnedNotes', 'readLater:hidden']);
    expect(bodies[1]).toContain('today:hidden');
    expect(layout.slots()).toEqual(parseLayout(bodies[1]));
  });

  it('builds a queued change on the layout another device saved when the earlier save hits a 412', async () => {
    await loadSettings();

    const stale = layout.setVisible('upcoming', false);
    const next = layout.setVisible('today', false);
    await tick();
    http
      .expectOne({ method: 'PATCH', url: SETTINGS })
      .flush(
        { title: 'Precondition Failed', status: 412 },
        { status: 412, statusText: 'Precondition Failed' },
      );
    await tick();
    // The settings service reloads the server state; another device moved Read-later first.
    http
      .expectOne({ method: 'GET', url: SETTINGS })
      .flush(fakeSettings({ [LAYOUT_SETTING]: ['readLater'] }), { headers: { ETag: '"9"' } });
    await expect(stale).rejects.toBeTruthy();
    await tick();

    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.headers.get('If-Match')).toBe('"9"');
    const stored = req.request.body[LAYOUT_SETTING] as string[];
    expect(stored[0]).toBe('readLater');
    expect(stored).toContain('today:hidden');
    expect(stored).toContain('upcoming');
    req.flush(fakeSettings({ [LAYOUT_SETTING]: stored }));
    await next;
    expect(layout.slots()).toEqual(parseLayout(stored));
  });

  it('brings the stored layout back when a reset is refused', async () => {
    await loadSettings(['inbox:hidden', 'pinnedNotes']);

    const reset = layout.reset();
    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
    await tick();
    http
      .expectOne({ method: 'PATCH', url: SETTINGS })
      .flush({ title: 'Bad Request', status: 400 }, { status: 400, statusText: 'Bad Request' });
    await expect(reset).rejects.toBeTruthy();

    expect(layout.slots()).toEqual(parseLayout(['inbox:hidden', 'pinnedNotes']));
  });

  it('resets the layout to the setting default', async () => {
    await loadSettings(['inbox:hidden']);

    const reset = layout.reset();
    await tick();
    const req = http.expectOne({ method: 'PATCH', url: SETTINGS });
    expect(req.request.body).toEqual({ [LAYOUT_SETTING]: null });
    req.flush(fakeSettings({ [LAYOUT_SETTING]: [] }));
    await reset;

    expect(layout.slots()).toEqual(DEFAULT_LAYOUT);
  });
});
