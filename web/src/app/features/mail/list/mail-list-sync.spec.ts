import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MailAccountResponse, MailFolderResponse } from '../../../api/generated';
import { ChangeEventsService } from '../../../core/events';
import { ApiError, NotificationService } from '../../../core/http';
import { MailFoldersStore } from './mail-folders-store';
import { MailListStore } from './mail-list-store';
import { MAIL_STALE_AFTER_MS, MailListSync } from './mail-list-sync';
import { FakeEvents, FakeMail } from './mail-testing';
import { MailScope, MailService } from './mail.service';

const NOW = Date.parse('2026-11-02T09:00:00Z');
const ago = (ms: number) => new Date(NOW - ms).toISOString();

const flush = async () => {
  for (let i = 0; i < 10; i++) await Promise.resolve();
};

function folder(
  id: string,
  accountId: string,
  path: string,
  lastSyncedAt?: string,
  role?: MailFolderResponse['role'],
): MailFolderResponse {
  return {
    id,
    accountId,
    path,
    name: path,
    delimiter: '/',
    role,
    roleOverridden: false,
    selectable: true,
    unreadCount: 0,
    version: 0,
    lastSyncedAt,
  };
}

function account(id: string, emailAddress: string): MailAccountResponse {
  return { id, displayName: 'Ann Example', emailAddress } as MailAccountResponse;
}

describe('MailListSync', () => {
  let sync: MailListSync;
  let mail: FakeMail;
  let folders: MailFoldersStore;
  let scope: ReturnType<typeof signal<MailScope>>;
  let refresh: ReturnType<typeof vi.fn<() => Promise<void>>>;
  let reload: ReturnType<typeof vi.fn<() => Promise<void>>>;
  let items: ReturnType<typeof signal<unknown[] | null>>;
  let loadError: ReturnType<typeof signal<string | null>>;
  let errors: string[];

  beforeEach(() => {
    vi.spyOn(Date, 'now').mockReturnValue(NOW);
    mail = new FakeMail();
    errors = [];
    scope = signal<MailScope>({ folderId: 'f-1', threaded: false });
    refresh = vi.fn(() => Promise.resolve());
    reload = vi.fn(() => Promise.resolve());
    items = signal<unknown[] | null>([]);
    loadError = signal<string | null>(null);
    TestBed.configureTestingModule({
      providers: [
        MailListSync,
        MailFoldersStore,
        { provide: MailService, useValue: mail },
        { provide: ChangeEventsService, useValue: new FakeEvents() },
        { provide: MailListStore, useValue: { scope, refresh, reload, items, loadError } },
        {
          provide: NotificationService,
          useValue: { error: (message: string) => errors.push(message), info: () => undefined },
        },
      ],
    });
    sync = TestBed.inject(MailListSync);
    folders = TestBed.inject(MailFoldersStore);
  });

  afterEach(() => vi.restoreAllMocks());

  /** Shows the folders: account acc-1 with Inbox and f-1, acc-2 with its Inbox. */
  function showFolders(synced: { inbox1?: string; f1?: string; inbox2?: string }) {
    folders.trees.set([
      {
        account: account('acc-1', 'ann@example.test'),
        folders: [
          { folder: folder('inbox-1', 'acc-1', 'INBOX', synced.inbox1, 'INBOX'), depth: 0 },
          { folder: folder('f-1', 'acc-1', 'Projects', synced.f1), depth: 0 },
        ],
      },
      {
        account: account('acc-2', 'ann.other@example.test'),
        // No role: found by its reserved name.
        folders: [{ folder: folder('inbox-2', 'acc-2', 'Inbox', synced.inbox2), depth: 0 }],
      },
    ]);
  }

  describe('checkIfStale', () => {
    it.each([
      ['exactly 60 s ago', MAIL_STALE_AFTER_MS, false],
      ['1 ms more than 60 s ago', MAIL_STALE_AFTER_MS + 1, true],
      ['just now', 0, false],
    ])('a folder checked %s is checked again: %s', (_, age, checked) => {
      showFolders({ f1: ago(age) });
      sync.checkIfStale('f-1', false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(checked ? ['f-1'] : []);
    });

    it('treats an unreadable lastSyncedAt as unknown, so stale', () => {
      showFolders({ f1: 'not a date' });
      sync.checkIfStale('f-1', false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1']);
    });

    it('waits for the folders before deciding, then checks once', () => {
      sync.checkIfStale('f-1', false);
      expect(mail.syncs).toEqual([]);
      showFolders({});
      sync.checkIfStale('f-1', false);
      sync.checkIfStale('f-1', false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1']);
    });

    it('does not check a folder it does not know', () => {
      showFolders({});
      sync.checkIfStale('f-unknown', false);
      expect(mail.syncs).toEqual([]);
    });

    it('does not check while searching, and checks once the search ends', () => {
      showFolders({});
      sync.checkIfStale('f-1', true);
      expect(mail.syncs).toEqual([]);
      sync.checkIfStale('f-1', false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1']);
    });

    it('"All inboxes": an Inbox found by its reserved name counts too', () => {
      showFolders({ inbox1: ago(1000), f1: ago(MAIL_STALE_AFTER_MS * 10) });
      sync.checkIfStale(null, false);
      // inbox-2 (no role, path "Inbox") was never checked.
      expect(mail.syncs.map((call) => call.folderId)).toEqual([null]);
    });

    it('a stale list opened while another check runs is checked when that one ends', async () => {
      showFolders({});
      sync.checkIfStale('f-1', false);
      scope.set({ folderId: null, threaded: false });
      sync.checkIfStale(null, false);
      sync.checkIfStale(null, false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1']);
      mail.syncs[0].resolve({ done: true, failures: [] });
      await flush();
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1', null]);
      expect(sync.running()).toBe(true);
      // The result of f-1 is not for the shown list: no reload of it.
      expect(refresh).not.toHaveBeenCalled();
      mail.syncs[1].resolve({ done: true, failures: [] });
      await flush();
      expect(refresh).toHaveBeenCalledOnce();
      expect(sync.running()).toBe(false);
    });

    it('drops the waiting check when a search is shown, and decides again once it ends', async () => {
      showFolders({});
      sync.checkIfStale('f-1', false);
      sync.checkIfStale(null, false);
      sync.checkIfStale(null, true);
      mail.syncs[0].resolve({ done: false, failures: [] });
      await flush();
      expect(mail.syncs).toHaveLength(1);
      sync.checkIfStale(null, false);
      expect(mail.syncs.map((call) => call.folderId)).toEqual(['f-1', null]);
    });

    it('does not check a list again that is reopened while its own check runs', async () => {
      showFolders({});
      sync.checkIfStale('f-1', false);
      sync.checkIfStale(null, false);
      sync.checkIfStale('f-1', false);
      mail.syncs[0].resolve({ done: true, failures: [] });
      await flush();
      expect(mail.syncs).toHaveLength(1);
      expect(sync.running()).toBe(false);
    });

    it('"All inboxes": no check when every Inbox is fresh, or without accounts', () => {
      showFolders({ inbox1: ago(1000), inbox2: ago(2000) });
      sync.checkIfStale(null, false);
      folders.trees.set([]);
      sync.checkIfStale('f-1', false);
      sync.checkIfStale(null, false);
      expect(mail.syncs).toEqual([]);
    });
  });

  describe('refresh', () => {
    it('reloads the list when the check finished on the shown folder', async () => {
      showFolders({});
      const done = sync.refresh('f-1');
      expect(sync.running()).toBe(true);
      mail.syncs[0].resolve({ done: true, failures: [] });
      await done;
      expect(refresh).toHaveBeenCalledOnce();
      expect(sync.running()).toBe(false);
    });

    it('does not reload on 202, nor when another list is shown by then', async () => {
      showFolders({});
      const pending = sync.refresh('f-1');
      mail.syncs[0].resolve({ done: false, failures: [] });
      await pending;
      scope.set({ folderId: 'f-2', threaded: false });
      const moved = sync.refresh('f-1');
      mail.syncs[1].resolve({ done: true, failures: [] });
      await moved;
      expect(refresh).not.toHaveBeenCalled();
      expect(errors).toEqual([]);
    });

    it.each([
      ['has not loaded yet', null, null],
      ['could not be loaded', null, 'The messages could not be loaded.'],
      ['shows an error after a later failure', [], 'The messages could not be loaded.'],
    ])('loads the list anew after the check when it %s', async (_, shown, error) => {
      showFolders({});
      items.set(shown);
      loadError.set(error);
      const pending = sync.refresh('f-1');
      mail.syncs[0].resolve({ done: true, failures: [] });
      await pending;
      expect(reload).toHaveBeenCalledOnce();
      expect(refresh).not.toHaveBeenCalled();
    });

    it('does not reload a search shown when the check ends', async () => {
      showFolders({});
      const pending = sync.refresh('f-1');
      scope.set({ folderId: 'f-1', threaded: false, search: { query: 'x', server: false } });
      mail.syncs[0].resolve({ done: true, failures: [] });
      await pending;
      expect(refresh).not.toHaveBeenCalled();
      expect(reload).not.toHaveBeenCalled();
    });

    it('reports no failure of a check for a list no longer shown', async () => {
      showFolders({});
      const first = sync.refresh('f-1');
      scope.set({ folderId: 'f-2', threaded: false });
      mail.syncs[0].reject(new ApiError(404, 'Not Found', 'Folder no longer exists'));
      await first;
      scope.set({ folderId: 'f-1', threaded: false });
      const second = sync.refresh(null);
      mail.syncs[1].resolve({
        done: true,
        failures: [{ accountId: 'acc-2', folderId: 'inbox-2', errorCode: 'TIMEOUT', detail: 'x' }],
      });
      await second;
      expect(errors).toEqual([]);
      expect(sync.running()).toBe(false);
    });

    it('ignores a second refresh while one runs', async () => {
      showFolders({});
      const first = sync.refresh('f-1');
      await sync.refresh('f-1');
      expect(mail.syncs).toHaveLength(1);
      mail.syncs[0].resolve({ done: true, failures: [] });
      await first;
    });

    it('shows the ApiError reason, else a generic message, and ends running', async () => {
      showFolders({});
      const first = sync.refresh('f-1');
      mail.syncs[0].reject(new ApiError(404, 'Not Found', 'Folder no longer exists'));
      await first;
      const second = sync.refresh('f-1');
      mail.syncs[1].reject(new Error('offline'));
      await second;
      expect(errors).toEqual(['Folder no longer exists', 'The folder could not be checked.']);
      expect(refresh).not.toHaveBeenCalled();
      expect(sync.running()).toBe(false);
    });

    it('"All inboxes": names an account it does not know generically', async () => {
      showFolders({});
      scope.set({ folderId: null, threaded: false });
      const done = sync.refresh(null);
      expect(mail.syncs[0].folderId).toBeNull();
      mail.syncs[0].resolve({
        done: true,
        failures: [
          { accountId: 'acc-2', folderId: 'inbox-2', errorCode: 'TIMEOUT', detail: 'Timed out' },
          { accountId: 'acc-gone', folderId: 'x', errorCode: 'SYNC_FAILED', detail: 'Failed' },
        ],
      });
      await done;
      await flush();
      expect(errors).toEqual([
        'Not every Inbox could be checked: ann.other@example.test (Timed out), an account (Failed)',
      ]);
      expect(refresh).toHaveBeenCalledOnce();
    });
  });
});
