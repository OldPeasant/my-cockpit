import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { NEVER, Subject } from 'rxjs';
import {
  Api,
  listChecklistItems,
  listContexts,
  listLinks,
  listProjects,
  listReminders,
  TaskResponse,
} from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { PageShortcuts } from '../../../shell/page-shortcuts';
import {
  AddTaskButton,
  isAddHotkey,
  openTaskCreate,
  TaskCreateData,
  TaskCreateDialog,
} from './task-create-dialog';
import { TaskDetail } from './task-detail';

/** SPEC.md §5.3 "Add directly to a list": the Add button, its `N` hotkey and the dialog. */

const settle = () => new Promise((resolve) => setTimeout(resolve));

function task(fields: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: '01890a5d-ac96-774b-bcce-b302099a8057',
    title: 'Call the plumber',
    list: 'NEXT',
    position: 1,
    contextIds: [],
    createdAt: '2026-10-20T08:00:00Z',
    updatedAt: '2026-10-20T08:00:00Z',
    version: 1,
    ...fields,
  };
}

function keydown(init: KeyboardEventInit & { key: string }, target?: EventTarget): KeyboardEvent {
  const event = new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init });
  if (target) Object.defineProperty(event, 'target', { value: target });
  return event;
}

describe('isAddHotkey', () => {
  let input: HTMLInputElement;

  beforeEach(() => {
    input = document.createElement('input');
    document.body.appendChild(input);
  });

  afterEach(() => input.remove());

  it('is plain N outside of text fields, without a dialog open', () => {
    expect(isAddHotkey(keydown({ key: 'n' }, document.body), false)).toBe(true);
    // Caps Lock on.
    expect(isAddHotkey(keydown({ key: 'N' }, document.body), false)).toBe(true);
    const button = document.createElement('button');
    expect(isAddHotkey(keydown({ key: 'n' }, button), false)).toBe(true);
    const checkbox = Object.assign(document.createElement('input'), { type: 'checkbox' });
    expect(isAddHotkey(keydown({ key: 'n' }, checkbox), false)).toBe(true);
  });

  it('is not another key', () => {
    for (const key of ['m', 'b', 'Enter', 'q', '?']) {
      expect(isAddHotkey(keydown({ key }, document.body), false)).toBe(false);
    }
  });

  it('is ignored while typing in an input, textarea, select or contenteditable', () => {
    expect(isAddHotkey(keydown({ key: 'n' }, input), false)).toBe(false);
    for (const type of ['text', 'search', 'email', 'date', 'number']) {
      const field = Object.assign(document.createElement('input'), { type });
      expect(isAddHotkey(keydown({ key: 'n' }, field), false)).toBe(false);
    }
    expect(isAddHotkey(keydown({ key: 'n' }, document.createElement('textarea')), false)).toBe(
      false,
    );
    expect(isAddHotkey(keydown({ key: 'n' }, document.createElement('select')), false)).toBe(false);
    const editable = document.createElement('div');
    editable.contentEditable = 'true';
    // jsdom does not compute isContentEditable from the attribute.
    Object.defineProperty(editable, 'isContentEditable', { value: true });
    expect(isAddHotkey(keydown({ key: 'n' }, editable), false)).toBe(false);
  });

  it('is ignored with any modifier', () => {
    for (const modifier of ['ctrlKey', 'metaKey', 'altKey', 'shiftKey'] as const) {
      expect(isAddHotkey(keydown({ key: 'n', [modifier]: true }, document.body), false)).toBe(
        false,
      );
    }
  });

  it('is ignored while a dialog is open', () => {
    expect(isAddHotkey(keydown({ key: 'n' }, document.body), true)).toBe(false);
  });

  it('is ignored when repeated, composing or already handled', () => {
    expect(isAddHotkey(keydown({ key: 'n', repeat: true }, document.body), false)).toBe(false);
    expect(isAddHotkey(keydown({ key: 'n', isComposing: true }, document.body), false)).toBe(false);
    const handled = keydown({ key: 'n' }, document.body);
    handled.preventDefault();
    expect(isAddHotkey(handled, false)).toBe(false);
  });
});

@Component({
  imports: [AddTaskButton],
  template: `
    <input id="search" type="search" />
    <textarea id="notes"></textarea>
    <div id="editor" contenteditable="true"></div>
    @if (visible()) {
      <app-add-task-button [list]="list()" [shown]="shown" (added)="added.push($event)" />
    }
  `,
})
class Host {
  readonly visible = signal(true);
  readonly list = signal<'NEXT' | 'WAITING' | 'SCHEDULED' | 'SOMEDAY'>('NEXT');
  shown: (task: TaskResponse) => boolean = () => true;
  readonly added: TaskResponse[] = [];
}

describe('AddTaskButton', () => {
  let fixture: ComponentFixture<Host>;
  let element: HTMLElement;
  /** The dialogs opened, each answered by the test through its subject. */
  let dialogs: {
    component: unknown;
    config: { data: TaskCreateData } & Record<string, unknown>;
    closed: Subject<TaskResponse | undefined>;
  }[];
  let openDialogs: unknown[];

  async function refresh(): Promise<void> {
    for (let i = 0; i < 3; i++) {
      await settle();
      TestBed.tick();
    }
  }

  beforeEach(async () => {
    dialogs = [];
    openDialogs = [];
    TestBed.configureTestingModule({
      providers: [
        {
          provide: MatDialog,
          useValue: {
            get openDialogs() {
              return openDialogs;
            },
            open: (component: unknown, config: { data: TaskCreateData }) => {
              const closed = new Subject<TaskResponse | undefined>();
              dialogs.push({ component, config, closed });
              return { afterClosed: () => closed };
            },
          },
        },
      ],
    });
  });

  async function render(
    list: 'NEXT' | 'WAITING' | 'SCHEDULED' | 'SOMEDAY' = 'NEXT',
    shown?: (task: TaskResponse) => boolean,
  ): Promise<void> {
    fixture = TestBed.createComponent(Host);
    fixture.componentInstance.list.set(list);
    if (shown) fixture.componentInstance.shown = shown;
    element = fixture.nativeElement;
    document.body.appendChild(element);
    fixture.detectChanges();
    await refresh();
  }

  afterEach(() => element?.remove());

  const button = () => element.querySelector<HTMLButtonElement>('button.add-task')!;
  const notice = () => element.querySelector<HTMLElement>('.add-notice')!;
  const added = () => fixture.componentInstance.added;

  async function close(result: TaskResponse | undefined, index = 0): Promise<void> {
    dialogs[index].closed.next(result);
    dialogs[index].closed.complete();
    await refresh();
  }

  async function press(init: KeyboardEventInit & { key: string }, target: Element = document.body) {
    const event = new KeyboardEvent('keydown', { bubbles: true, cancelable: true, ...init });
    target.dispatchEvent(event);
    await refresh();
    return event;
  }

  describe('labels and accessible names', () => {
    const cases = [
      ['NEXT', '+ Next action', 'Add a next action'],
      ['WAITING', '+ Waiting for', 'Add a task you are waiting for'],
      ['SCHEDULED', '+ Scheduled', 'Add a scheduled task'],
      ['SOMEDAY', '+ Someday', 'Add a someday/maybe task'],
    ] as const;
    for (const [list, label, name] of cases) {
      it(`${list}: "${label}", named "${name}", announces the N key`, async () => {
        await render(list);
        expect(button().textContent?.trim()).toBe(label);
        expect(button().getAttribute('aria-label')).toBe(name);
        expect(button().getAttribute('aria-keyshortcuts')).toBe('N');
        expect(button().type).toBe('button');
      });
    }
  });

  it('opens the task form in create mode on its list, as a labelled dialog', async () => {
    await render('WAITING');
    button().click();
    await refresh();

    expect(dialogs).toHaveLength(1);
    expect(dialogs[0].component).toBe(TaskCreateDialog);
    expect(dialogs[0].config.data).toEqual({ list: 'WAITING' });
    expect(dialogs[0].config).toMatchObject({
      ariaLabelledBy: 'td-new-heading',
      // The form handles Escape (it confirms dropping typed input) and the button takes focus back.
      disableClose: true,
      restoreFocus: false,
      autoFocus: false,
    });
  });

  it('shows the created task through "added" and says nothing when the view shows it', async () => {
    const created = task();
    await render('NEXT', () => true);
    button().click();
    await refresh();
    await close(created);

    expect(added()).toEqual([created]);
    expect(notice().textContent?.trim()).toBe('');
  });

  it('says "Added, hidden by the filter." when the view’s filter hides the new task', async () => {
    const created = task({ title: 'Water the plants' });
    const shown = vi.fn(() => false);
    await render('NEXT', shown);
    button().click();
    await refresh();
    await close(created);

    expect(added()).toEqual([created]);
    expect(shown).toHaveBeenCalledWith(created);
    expect(notice().getAttribute('role')).toBe('status');
    expect(notice().textContent?.trim()).toBe('Added, hidden by the filter.');

    // The notice is about the last task added: opening the form again clears it.
    button().click();
    await refresh();
    expect(notice().textContent?.trim()).toBe('');
  });

  it('asks the filter only after the view got the task', async () => {
    const order: string[] = [];
    await render('NEXT', () => {
      order.push('shown');
      return true;
    });
    fixture.debugElement
      .query(By.directive(AddTaskButton))
      .componentInstance.added.subscribe(() => order.push('added'));
    button().click();
    await refresh();
    await close(task());

    expect(order).toEqual(['added', 'shown']);
  });

  it('cancelling creates nothing and shows no notice', async () => {
    const shown = vi.fn(() => false);
    await render('SOMEDAY', shown);
    button().click();
    await refresh();
    await close(undefined);

    expect(added()).toEqual([]);
    expect(shown).not.toHaveBeenCalled();
    expect(notice().textContent?.trim()).toBe('');
  });

  it('focus goes back to the button when the form closes, added or cancelled', async () => {
    await render('NEXT');
    button().click();
    await refresh();
    (document.activeElement as HTMLElement | null)?.blur();
    await close(task());
    expect(document.activeElement).toBe(button());

    button().click();
    await refresh();
    (document.activeElement as HTMLElement | null)?.blur();
    await close(undefined, 1);
    expect(document.activeElement).toBe(button());
  });

  it('a second click while the form opens does not open another', async () => {
    await render('NEXT');
    button().click();
    button().click();
    await refresh();
    expect(dialogs).toHaveLength(1);

    await close(undefined);
    button().click();
    await refresh();
    expect(dialogs).toHaveLength(2);
  });

  describe('the N hotkey', () => {
    it('opens the same form', async () => {
      await render('SCHEDULED');
      const event = await press({ key: 'n' });

      expect(event.defaultPrevented).toBe(true);
      expect(dialogs).toHaveLength(1);
      expect(dialogs[0].component).toBe(TaskCreateDialog);
      expect(dialogs[0].config.data).toEqual({ list: 'SCHEDULED' });
    });

    it('works with focus on the button itself', async () => {
      await render('NEXT');
      await press({ key: 'n' }, button());
      expect(dialogs).toHaveLength(1);
    });

    it('is ignored in an input, a textarea and a contenteditable', async () => {
      await render('NEXT');
      const editor = element.querySelector<HTMLElement>('#editor')!;
      Object.defineProperty(editor, 'isContentEditable', { value: true });

      for (const selector of ['#search', '#notes']) {
        const event = await press({ key: 'n' }, element.querySelector(selector)!);
        expect(event.defaultPrevented).toBe(false);
      }
      await press({ key: 'n' }, editor);

      expect(dialogs).toHaveLength(0);
    });

    it('is ignored with Ctrl, Cmd, Alt or Shift', async () => {
      await render('NEXT');
      for (const modifier of ['ctrlKey', 'metaKey', 'altKey', 'shiftKey'] as const) {
        const event = await press({ key: 'n', [modifier]: true });
        expect(event.defaultPrevented).toBe(false);
      }
      expect(dialogs).toHaveLength(0);
    });

    it('is ignored while a dialog is open', async () => {
      await render('NEXT');
      openDialogs = [{}];
      const event = await press({ key: 'n' });

      expect(event.defaultPrevented).toBe(false);
      expect(dialogs).toHaveLength(0);
    });

    it('opens one form however often it is pressed', async () => {
      await render('NEXT');
      await press({ key: 'n' });
      // Our own dialog counts as open now; even if the dialog service had not caught up yet,
      // a second press must not open another form.
      await press({ key: 'n' });
      expect(dialogs).toHaveLength(1);
    });

    it('stops working when the view is left', async () => {
      await render('NEXT');
      fixture.componentInstance.visible.set(false);
      fixture.detectChanges();
      await refresh();

      await press({ key: 'n' });
      expect(dialogs).toHaveLength(0);
    });
  });

  it('lists N in the keyboard shortcut overview while the view is shown', async () => {
    await render('NEXT');
    const shortcuts = TestBed.inject(PageShortcuts);
    expect(shortcuts.sections()).toEqual([
      {
        title: 'Task lists',
        shortcuts: [{ keys: ['N'], description: 'Add a task to this list' }],
      },
    ]);

    fixture.componentInstance.visible.set(false);
    fixture.detectChanges();
    await refresh();
    expect(shortcuts.sections()).toEqual([]);
  });
});

describe('openTaskCreate', () => {
  it('opens TaskCreateDialog on the list and resolves to what it closes with', async () => {
    const closed = new Subject<TaskResponse | undefined>();
    const open = vi.fn(() => ({ afterClosed: () => closed }));
    const result = openTaskCreate({ open } as unknown as MatDialog, 'SOMEDAY');

    expect(open).toHaveBeenCalledWith(
      TaskCreateDialog,
      expect.objectContaining({ data: { list: 'SOMEDAY' }, ariaLabelledBy: 'td-new-heading' }),
    );
    const created = task({ list: 'SOMEDAY' });
    closed.next(created);
    closed.complete();
    await expect(result).resolves.toBe(created);
  });

  it('resolves to nothing when cancelled', async () => {
    const closed = new Subject<TaskResponse | undefined>();
    const result = openTaskCreate(
      { open: () => ({ afterClosed: () => closed }) } as unknown as MatDialog,
      'NEXT',
    );
    closed.next(undefined);
    closed.complete();
    await expect(result).resolves.toBeUndefined();
  });
});

describe('TaskCreateDialog', () => {
  let ref: { close: ReturnType<typeof vi.fn>; keydownEvents: () => Subject<KeyboardEvent> };
  let keydowns: Subject<KeyboardEvent>;
  let fixture: ComponentFixture<TaskCreateDialog>;

  beforeEach(async () => {
    keydowns = new Subject<KeyboardEvent>();
    ref = { close: vi.fn(), keydownEvents: () => keydowns };
    const api = {
      invoke: async (fn: unknown) => {
        if (fn === listContexts || fn === listProjects) return { items: [] };
        if (fn === listChecklistItems || fn === listLinks || fn === listReminders) {
          return { items: [] };
        }
        // Whatever the form loads is not part of these tests.
        return new Promise(() => undefined);
      },
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: Api, useValue: api },
        { provide: ChangeEventsService, useValue: { resync$: NEVER, events$: () => NEVER } },
        { provide: MAT_DIALOG_DATA, useValue: { list: 'WAITING' } satisfies TaskCreateData },
        { provide: MatDialogRef, useValue: ref },
      ],
    });
    fixture = TestBed.createComponent(TaskCreateDialog);
    fixture.detectChanges();
    await settle();
  });

  const form = () =>
    fixture.debugElement.query(By.directive(TaskDetail)).componentInstance as TaskDetail;

  it('shows the task form in create mode on the dialog’s list', () => {
    expect(form().createIn()).toBe('WAITING');
  });

  it('closes with the created task', () => {
    const created = task({ list: 'WAITING' });
    form().created.emit(created);
    expect(ref.close).toHaveBeenCalledWith(created);
  });

  it('closes with nothing when the form is closed', () => {
    form().closed.emit();
    expect(ref.close).toHaveBeenCalledTimes(1);
    expect(ref.close.mock.calls[0]).toEqual([]);
  });

  it('closes with nothing on an Escape the form did not handle', () => {
    const event = new KeyboardEvent('keydown', { key: 'Escape', cancelable: true });
    keydowns.next(event);
    expect(event.defaultPrevented).toBe(true);
    expect(ref.close).toHaveBeenCalledTimes(1);
    expect(ref.close.mock.calls[0]).toEqual([]);
  });

  it('leaves an Escape the form already handled alone', () => {
    const event = new KeyboardEvent('keydown', { key: 'Escape', cancelable: true });
    event.preventDefault();
    keydowns.next(event);
    expect(ref.close).not.toHaveBeenCalled();
  });
});
