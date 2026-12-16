import { TaskResponse } from '../../../api/generated';
import {
  blankTask,
  chooseList,
  createRequest,
  draftOf,
  draftRule,
  effectiveList,
  hasChanges,
  highPrioAllowed,
  listChoice,
  moveFor,
  patchFor,
  TaskDraft,
  validateDraft,
} from './task-draft';

const TODAY = '2026-10-20';

function task(fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: 't1',
    title: 'Call the plumber',
    list: 'NEXT',
    position: 1,
    contextIds: ['c1'],
    createdAt: '2026-10-01T08:00:00Z',
    updatedAt: '2026-10-01T08:00:00Z',
    version: 3,
    ...fields,
  };
}

function edited(base: TaskResponse, change: Partial<TaskDraft>): TaskDraft {
  return { ...draftOf(base), ...change };
}

describe('draftOf', () => {
  it('shows a task unchanged', () => {
    const t = task({
      dueTime: '09:30:00',
      timeEstimateMin: 15,
      recurrenceRule: 'FREQ=DAILY',
      recurrenceMode: 'FIXED',
    });
    const draft = draftOf(t);
    expect(draft).toMatchObject({
      title: 'Call the plumber',
      dueTime: '09:30',
      estimate: '15',
      repeat: 'daily',
      repeatMode: 'FIXED',
      projectId: '',
    });
    expect(hasChanges(t, draft)).toBe(false);
    expect(patchFor(t, draft)).toEqual({});
  });
});

describe('high prio in the form (SPEC.md §5.2)', () => {
  const flagged = (fields: Partial<TaskResponse> = {}) =>
    task({ highPrio: true, highPrioSince: '2026-10-10T08:00:00Z', ...fields });

  it('the draft carries the flag; a task without it is off', () => {
    expect(draftOf(task()).highPrio).toBe(false);
    expect(draftOf(task({ highPrio: false })).highPrio).toBe(false);
    expect(draftOf(flagged()).highPrio).toBe(true);
    expect(hasChanges(flagged(), draftOf(flagged()))).toBe(false);
  });

  it('setting the flag patches {highPrio: true}, clearing it {highPrio: false}', () => {
    expect(patchFor(task(), edited(task(), { highPrio: true }))).toEqual({ highPrio: true });
    expect(patchFor(flagged(), edited(flagged(), { highPrio: false }))).toEqual({
      highPrio: false,
    });
    expect(hasChanges(task(), edited(task(), { highPrio: true }))).toBe(true);
  });

  it('sends the flag together with other changes', () => {
    expect(
      patchFor(task(), edited(task(), { highPrio: true, title: 'Call the plumber now' })),
    ).toEqual({ title: 'Call the plumber now', highPrio: true });
  });

  it('is allowed on the active lists, not on Someday or with a tickler', () => {
    for (const list of ['INBOX', 'NEXT', 'WAITING', 'SCHEDULED'] as const) {
      expect(highPrioAllowed(draftOf(task({ list })))).toBe(true);
    }
    expect(highPrioAllowed(draftOf(task({ list: 'SOMEDAY' })))).toBe(false);
    expect(highPrioAllowed(edited(task(), { tickler: true, ticklerDate: '2026-11-01' }))).toBe(
      false,
    );
  });

  it('never sets the flag on a task going to Someday or into a tickler', () => {
    const toSomeday = patchFor(task(), edited(task(), { list: 'SOMEDAY', highPrio: true }));
    expect(toSomeday.highPrio).toBeUndefined();
    const tickled = patchFor(
      task(),
      edited(task(), { tickler: true, ticklerDate: '2026-11-01', highPrio: true }),
    );
    expect(tickled.highPrio).toBeUndefined();
  });

  it('does not newly flag a done task (only open tasks may be high prio)', () => {
    const done = task({ completedAt: '2026-10-19T09:00:00Z' });
    expect(patchFor(done, edited(done, { highPrio: true })).highPrio).toBeUndefined();
  });

  it('can still clear the flag a done task kept (Logbook)', () => {
    const done = flagged({ completedAt: '2026-10-19T09:00:00Z' });
    expect(patchFor(done, edited(done, { highPrio: false }))).toEqual({ highPrio: false });
    expect(patchFor(done, draftOf(done))).toEqual({});
  });

  describe('createRequest', () => {
    const ID = '01890a5d-ac96-774b-bcce-b302099a8057';

    it('sends highPrio: true only when set and allowed', () => {
      const next = edited(blankTask(ID, 'NEXT', TODAY), { title: 'Fix the leak', highPrio: true });
      expect(createRequest(ID, next)).toEqual({
        id: ID,
        title: 'Fix the leak',
        list: 'NEXT',
        highPrio: true,
      });

      const plain = edited(blankTask(ID, 'NEXT', TODAY), { title: 'Fix the leak' });
      expect(createRequest(ID, plain)).not.toHaveProperty('highPrio');

      const someday = edited(blankTask(ID, 'SOMEDAY', TODAY), { title: 'Learn', highPrio: true });
      expect(createRequest(ID, someday)).not.toHaveProperty('highPrio');
    });

    it('a blank task starts without the flag', () => {
      expect(draftOf(blankTask(ID, 'NEXT', TODAY)).highPrio).toBe(false);
    });
  });
});

describe('validateDraft', () => {
  const t = task();
  const errors = (change: Partial<TaskDraft>, base = t) =>
    validateDraft(base, edited(base, change), TODAY);

  it('accepts the unchanged task', () => {
    expect(errors({})).toEqual({});
  });

  it('requires a title and limits its length', () => {
    expect(errors({ title: '   ' }).title).toContain('title');
    expect(errors({ title: 'x'.repeat(501) }).title).toContain('500');
    expect(errors({ title: 'x'.repeat(500) }).title).toBeUndefined();
  });

  it('limits the notes', () => {
    expect(errors({ notesMd: 'x'.repeat(100_001) }).notesMd).toBeDefined();
  });

  it.each(['-5', '1.5', 'abc', '10001'])('rejects the estimate %s', (estimate) => {
    expect(errors({ estimate }).estimate).toBeDefined();
  });

  it.each(['', '0', '45', '10000'])('accepts the estimate "%s"', (estimate) => {
    expect(errors({ estimate }).estimate).toBeUndefined();
  });

  it('needs a due date for a due time', () => {
    expect(errors({ dueTime: '10:00' }).dueTime).toBeDefined();
    expect(errors({ dueTime: '10:00', dueDate: TODAY }).dueTime).toBeUndefined();
  });

  it('needs a date for the scheduled list', () => {
    expect(errors({ list: 'SCHEDULED' }).scheduledDate).toBeDefined();
    expect(
      errors({ list: 'SCHEDULED', scheduledDate: '2026-11-01' }).scheduledDate,
    ).toBeUndefined();
  });

  it('needs a new tickler date after today, but keeps an unchanged one', () => {
    expect(errors({ tickler: true, ticklerDate: TODAY }).ticklerDate).toBe(
      'Pick a date after today.',
    );
    expect(errors({ tickler: true, ticklerDate: '2026-10-21' }).ticklerDate).toBeUndefined();
    const old = task({ ticklerDate: '2026-10-19' });
    expect(errors({}, old).ticklerDate).toBeUndefined();
  });

  it('needs a date when Tickler is chosen', () => {
    expect(errors({ tickler: true, ticklerDate: '' }).ticklerDate).toBe(
      'Pick the date it comes back.',
    );
  });

  it('does not ask for the scheduled date or check waiting-for while Tickler overrides the list', () => {
    const scheduled = task({ list: 'SCHEDULED', scheduledDate: '2026-11-01' });
    expect(
      errors({ tickler: true, ticklerDate: '2026-10-25', scheduledDate: '' }, scheduled),
    ).toEqual({});
    expect(
      errors({
        list: 'WAITING',
        tickler: true,
        ticklerDate: '2026-10-25',
        waitingForText: 'x'.repeat(501),
      }),
    ).toEqual({});
  });

  it('limits waiting-for on the waiting list', () => {
    expect(
      errors({ list: 'WAITING', waitingForText: 'x'.repeat(501) }).waitingForText,
    ).toBeDefined();
  });

  it('checks a custom rule only', () => {
    expect(errors({ repeat: 'custom', customRule: 'FREQ=HOURLY' }).customRule).toBeDefined();
    expect(errors({ repeat: 'custom', customRule: 'FREQ=WEEKLY;BYDAY=TU' })).toEqual({});
    expect(errors({ repeat: 'weekly', customRule: 'garbage' })).toEqual({});
  });
});

describe('draftRule', () => {
  const t = task();
  it('is null for none, the preset rule, or the normalized custom rule', () => {
    expect(draftRule(edited(t, { repeat: 'none', customRule: 'FREQ=DAILY' }))).toBeNull();
    expect(draftRule(edited(t, { repeat: 'monthly' }))).toBe('FREQ=MONTHLY');
    expect(draftRule(edited(t, { repeat: 'custom', customRule: ' freq=daily ' }))).toBe(
      'FREQ=DAILY',
    );
    expect(draftRule(edited(t, { repeat: 'custom', customRule: ' ' }))).toBeNull();
  });
});

describe('moveFor', () => {
  it('is not needed while list and tickler stay', () => {
    const t = task();
    expect(moveFor(t, edited(t, { title: 'Other' }))).toBeUndefined();
  });

  it('moves to the scheduled list with its date', () => {
    const t = task();
    expect(
      moveFor(t, edited(t, { ...chooseList(t, 'SCHEDULED'), scheduledDate: '2026-11-05' })),
    ).toEqual({ list: 'SCHEDULED', scheduledDate: '2026-11-05' });
  });

  it('saves a chosen tickler as INBOX with its date, from any list', () => {
    const t = task({ list: 'SCHEDULED', scheduledDate: '2026-11-05' });
    expect(
      moveFor(t, edited(t, { ...chooseList(t, 'TICKLER'), ticklerDate: '2026-10-25' })),
    ).toEqual({ list: 'INBOX', ticklerDate: '2026-10-25' });
  });

  it('moves a tickler to a new date', () => {
    const t = task({ list: 'INBOX', ticklerDate: '2026-10-25' });
    expect(moveFor(t, edited(t, { ticklerDate: '2026-10-30' }))).toEqual({
      list: 'INBOX',
      ticklerDate: '2026-10-30',
    });
  });

  it('clears the tickler when another list is chosen, also the stored one', () => {
    const tickled = task({ ticklerDate: '2026-10-25' });
    expect(moveFor(tickled, edited(tickled, chooseList(tickled, 'NEXT')))).toEqual({
      list: 'NEXT',
    });
    expect(
      moveFor(
        tickled,
        edited(tickled, { ...chooseList(tickled, 'SCHEDULED'), scheduledDate: '2026-11-05' }),
      ),
    ).toEqual({ list: 'SCHEDULED', scheduledDate: '2026-11-05' });
  });

  it('does not move an unchanged tickler, whatever list it is stored on', () => {
    const t = task({ list: 'NEXT', ticklerDate: '2026-10-25' });
    const draft = draftOf(t);
    expect(listChoice(draft)).toBe('TICKLER');
    expect(draft.ticklerDate).toBe('2026-10-25');
    expect(moveFor(t, draft)).toBeUndefined();
    expect(hasChanges(t, draft)).toBe(false);
  });
});

describe('chooseList', () => {
  it("restores the task's tickler date when Tickler is chosen again", () => {
    const t = task({ ticklerDate: '2026-10-25' });
    const away = edited(t, chooseList(t, 'WAITING'));
    expect(away).toMatchObject({ tickler: false, list: 'WAITING', ticklerDate: '' });
    expect(edited(t, { ...away, ...chooseList(t, 'TICKLER') })).toMatchObject({
      tickler: true,
      ticklerDate: '2026-10-25',
    });
    expect(chooseList(task(), 'TICKLER')).toEqual({ tickler: true, ticklerDate: '' });
  });
});

describe('patchFor', () => {
  it('sends only changed fields and null for cleared ones', () => {
    const t = task({
      notesMd: 'old',
      energy: 'LOW',
      timeEstimateMin: 30,
      dueDate: TODAY,
      dueTime: '09:00:00',
      projectId: 'p1',
    });
    const patch = patchFor(
      t,
      edited(t, {
        title: '  Call the plumber again ',
        notesMd: '',
        energy: undefined,
        creativity: 'CREATIVE',
        estimate: '45',
        dueTime: '',
        projectId: '',
        contextIds: ['c1', 'c2'],
      }),
    );
    expect(patch).toEqual({
      title: 'Call the plumber again',
      notesMd: null,
      energy: null,
      creativity: 'CREATIVE',
      timeEstimateMin: 45,
      dueTime: null,
      projectId: null,
      contextIds: ['c1', 'c2'],
    });
  });

  it('sets and clears the recurrence with its mode', () => {
    const t = task();
    expect(patchFor(t, edited(t, { repeat: 'weekly', repeatMode: 'AFTER_COMPLETION' }))).toEqual({
      recurrenceRule: 'FREQ=WEEKLY',
      recurrenceMode: 'AFTER_COMPLETION',
    });
    const recurring = task({ recurrenceRule: 'FREQ=WEEKLY', recurrenceMode: 'FIXED' });
    expect(patchFor(recurring, edited(recurring, { repeat: 'none' }))).toEqual({
      recurrenceRule: null,
      recurrenceMode: null,
    });
    expect(patchFor(recurring, edited(recurring, { repeatMode: 'AFTER_COMPLETION' }))).toEqual({
      recurrenceMode: 'AFTER_COMPLETION',
    });
  });

  it('patches waiting-for and scheduled date only on their list', () => {
    const waiting = task({ list: 'WAITING', waitingForText: 'Anna', waitingSince: '2026-10-01' });
    expect(
      patchFor(waiting, edited(waiting, { waitingForText: 'Ben ', waitingSince: '2026-10-02' })),
    ).toEqual({ waitingForText: 'Ben', waitingSince: '2026-10-02' });
    // Leaving WAITING: the move clears these fields, the patch must not send them.
    expect(patchFor(waiting, edited(waiting, { list: 'NEXT', waitingForText: 'X' }))).toEqual({});

    const scheduled = task({ list: 'SCHEDULED', scheduledDate: '2026-11-01' });
    expect(patchFor(scheduled, edited(scheduled, { scheduledDate: '2026-11-02' }))).toEqual({
      scheduledDate: '2026-11-02',
    });
  });

  it('does not patch waiting-for or the scheduled date while Tickler overrides the stored list', () => {
    // The tickler move goes to INBOX; the server clears these fields, the patch must not resend them.
    const waiting = task({ list: 'WAITING', waitingForText: 'Anna', waitingSince: '2026-10-01' });
    const tickledWaiting = edited(waiting, {
      ...chooseList(waiting, 'TICKLER'),
      ticklerDate: '2026-10-25',
      waitingForText: 'Ben',
      waitingSince: '2026-10-02',
    });
    expect(effectiveList(tickledWaiting)).toBe('INBOX');
    expect(tickledWaiting.list).toBe('WAITING');
    expect(patchFor(waiting, tickledWaiting)).toEqual({});
    expect(moveFor(waiting, tickledWaiting)).toEqual({ list: 'INBOX', ticklerDate: '2026-10-25' });

    const scheduled = task({ list: 'SCHEDULED', scheduledDate: '2026-11-01' });
    const tickledScheduled = edited(scheduled, {
      ...chooseList(scheduled, 'TICKLER'),
      ticklerDate: '2026-10-25',
      scheduledDate: '2026-11-02',
    });
    expect(patchFor(scheduled, tickledScheduled)).toEqual({});
    expect(moveFor(scheduled, tickledScheduled)).toEqual({
      list: 'INBOX',
      ticklerDate: '2026-10-25',
    });
  });

  it('still patches other fields of an unchanged tickler without moving it', () => {
    const t = task({ list: 'WAITING', waitingForText: 'Anna', ticklerDate: '2026-10-25' });
    const draft = edited(t, { title: 'Call the plumber today' });
    expect(moveFor(t, draft)).toBeUndefined();
    expect(patchFor(t, draft)).toEqual({ title: 'Call the plumber today' });
  });
});

describe('listChoice / effectiveList', () => {
  it('shows and saves the stored list without a tickler, Tickler / INBOX with one', () => {
    for (const list of ['INBOX', 'NEXT', 'WAITING', 'SCHEDULED', 'SOMEDAY'] as const) {
      const plain = draftOf(task({ list }));
      expect(listChoice(plain)).toBe(list);
      expect(effectiveList(plain)).toBe(list);
      const tickled = draftOf(task({ list, ticklerDate: '2026-10-25' }));
      expect(listChoice(tickled)).toBe('TICKLER');
      expect(effectiveList(tickled)).toBe('INBOX');
    }
  });

  it('choosing Tickler keeps the stored list in the draft', () => {
    const t = task({ list: 'SCHEDULED', scheduledDate: '2026-11-01' });
    const draft = edited(t, chooseList(t, 'TICKLER'));
    expect(draft).toMatchObject({ list: 'SCHEDULED', scheduledDate: '2026-11-01', tickler: true });
    // Back to Scheduled: the date is still there, and no move is needed.
    const back = { ...draft, ...chooseList(t, 'SCHEDULED') };
    expect(moveFor(t, back)).toBeUndefined();
    expect(hasChanges(t, back)).toBe(false);
  });
});

describe('blankTask (create mode)', () => {
  const ID = '01890a5d-ac96-774b-bcce-b302099a8057';

  it('starts untitled on the list, version 0, without fields of other lists', () => {
    for (const list of ['INBOX', 'NEXT', 'SCHEDULED', 'SOMEDAY'] as const) {
      const blank = blankTask(ID, list, TODAY);
      expect(blank).toMatchObject({ id: ID, title: '', list, contextIds: [], version: 0 });
      expect(blank.waitingSince).toBeUndefined();
      expect(blank.scheduledDate).toBeUndefined();
      expect(blank.ticklerDate).toBeUndefined();
    }
  });

  it('a Waiting For task waits since today', () => {
    expect(blankTask(ID, 'WAITING', TODAY).waitingSince).toBe(TODAY);
    expect(draftOf(blankTask(ID, 'WAITING', TODAY)).waitingSince).toBe(TODAY);
  });

  it('an untouched blank form has no changes and needs a title', () => {
    const blank = blankTask(ID, 'NEXT', TODAY);
    const draft = draftOf(blank);
    expect(hasChanges(blank, draft)).toBe(false);
    expect(validateDraft(blank, draft, TODAY).title).toBe('Give the task a title.');
  });

  it('a blank Scheduled task needs a scheduled date', () => {
    const blank = blankTask(ID, 'SCHEDULED', TODAY);
    const draft = edited(blank, { title: 'Renew the passport' });
    expect(validateDraft(blank, draft, TODAY)).toEqual({
      scheduledDate: 'Scheduled tasks need a date.',
    });
    expect(validateDraft(blank, { ...draft, scheduledDate: '2026-11-02' }, TODAY)).toEqual({});
  });
});

describe('createRequest', () => {
  const ID = '01890a5d-ac96-774b-bcce-b302099a8057';
  const draftOn = (list: 'NEXT' | 'WAITING' | 'SCHEDULED' | 'SOMEDAY', change = {}) =>
    edited(blankTask(ID, list, TODAY), change);

  it('sends the client id, the trimmed title and the list, nothing empty', () => {
    expect(createRequest(ID, draftOn('NEXT', { title: '  Call the plumber  ' }))).toEqual({
      id: ID,
      title: 'Call the plumber',
      list: 'NEXT',
    });
    expect(createRequest(ID, draftOn('SOMEDAY', { title: 'Learn the cello' }))).toEqual({
      id: ID,
      title: 'Learn the cello',
      list: 'SOMEDAY',
    });
  });

  it('sends every field of the form that is set', () => {
    const body = createRequest(
      ID,
      draftOn('NEXT', {
        title: 'Paint the fence',
        notesMd: 'White, *two* coats',
        projectId: 'p1',
        contextIds: ['c1', 'c2'],
        energy: 'HIGH',
        creativity: 'LOW',
        estimate: ' 45 ',
        dueDate: '2026-11-03',
        dueTime: '17:30',
        repeat: 'weekly',
        repeatMode: 'AFTER_COMPLETION',
      }),
    );
    expect(body).toEqual({
      id: ID,
      title: 'Paint the fence',
      list: 'NEXT',
      notesMd: 'White, *two* coats',
      projectId: 'p1',
      contextIds: ['c1', 'c2'],
      energy: 'HIGH',
      creativity: 'LOW',
      timeEstimateMin: 45,
      dueDate: '2026-11-03',
      dueTime: '17:30',
      recurrenceRule: body.recurrenceRule,
      recurrenceMode: 'AFTER_COMPLETION',
    });
    expect(body.recurrenceRule).toMatch(/^FREQ=WEEKLY/);
  });

  it('drops a due time without a due date', () => {
    const body = createRequest(ID, draftOn('NEXT', { title: 'Call Ben', dueTime: '09:00' }));
    expect(body.dueTime).toBeUndefined();
  });

  it('Scheduled sends the scheduled date', () => {
    const body = createRequest(
      ID,
      draftOn('SCHEDULED', { title: 'Renew the passport', scheduledDate: '2026-11-02' }),
    );
    expect(body).toEqual({
      id: ID,
      title: 'Renew the passport',
      list: 'SCHEDULED',
      scheduledDate: '2026-11-02',
    });
  });

  it('Waiting For sends the trimmed waiting-for text and waiting since today', () => {
    const body = createRequest(
      ID,
      draftOn('WAITING', { title: 'Quote for the roof', waitingForText: '  Roofer Ltd ' }),
    );
    expect(body).toEqual({
      id: ID,
      title: 'Quote for the roof',
      list: 'WAITING',
      waitingForText: 'Roofer Ltd',
      waitingSince: TODAY,
    });
  });

  it('list-bound fields of another list are not sent after the list was changed', () => {
    // Started on Scheduled with a date, then switched to Someday in the form.
    const draft = {
      ...draftOn('SCHEDULED', { title: 'Renew the passport', scheduledDate: '2026-11-02' }),
      list: 'SOMEDAY' as const,
    };
    expect(createRequest(ID, draft)).toEqual({
      id: ID,
      title: 'Renew the passport',
      list: 'SOMEDAY',
    });
    // Started on Waiting For, then switched to Next.
    const waiting = {
      ...draftOn('WAITING', { title: 'Quote', waitingForText: 'Roofer Ltd' }),
      list: 'NEXT' as const,
    };
    expect(createRequest(ID, waiting)).toEqual({ id: ID, title: 'Quote', list: 'NEXT' });
  });
});
