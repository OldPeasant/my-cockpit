import { inject, Injectable, signal, untracked } from '@angular/core';
import { MailFolderResponse } from '../../../api/generated';
import { ApiError, NotificationService } from '../../../core/http';
import { inboxOf, MailFoldersStore } from './mail-folders-store';
import { MailListStore } from './mail-list-store';
import { MailService, MailSyncResult } from './mail.service';

/** A folder last checked longer ago than this is checked again when it is opened. */
export const MAIL_STALE_AFTER_MS = 60_000;

/**
 * Checks the shown folder (or the Inboxes of all accounts for "All inboxes") against the mail
 * server: on Refresh, and once in the background when a stale folder is opened. A finished check
 * reloads the list keeping cursor, selection and scroll; a check still running on the server (202)
 * leaves the list as it is, and its change event reloads it. Failures are reported with the
 * server's reason; the cached list stays.
 */
@Injectable()
export class MailListSync {
  private readonly mail = inject(MailService);
  private readonly store = inject(MailListStore);
  private readonly folders = inject(MailFoldersStore);
  private readonly notifications = inject(NotificationService);

  /** A check runs. */
  readonly running = signal(false);
  /** The list the automatic check was done for (folder id, `''` for "All inboxes"), else null. */
  private autoChecked: string | null = null;
  /**
   * The shown list whose automatic check waits for the running check of another list; started
   * when that one ends. Dropped when the user opens another list or searches.
   */
  private pending: { folderId: string | null } | null = null;
  /** The list the running check is for, else undefined. */
  private runningFor: string | null | undefined = undefined;

  /**
   * Checks `folderId` (null: "All inboxes") now, then reloads the list. A result for a list that is
   * no longer shown neither reloads nor reports anything: the user would not know what it was about.
   */
  async refresh(folderId: string | null): Promise<void> {
    if (this.running()) return;
    this.running.set(true);
    this.runningFor = folderId;
    try {
      const result = folderId
        ? await this.mail.syncFolder(folderId)
        : await this.mail.syncInboxes();
      if (!this.shows(folderId)) return;
      if (result.failures.length) this.notifications.error(this.failureMessage(result));
      if (result.done && !this.store.scope().search) await this.reloadList();
    } catch (error) {
      if (!this.shows(folderId)) return;
      this.notifications.error(
        error instanceof ApiError
          ? error.userMessage
          : $localize`:@@mail.refresh.failed:The folder could not be checked.`,
      );
    } finally {
      this.running.set(false);
      this.runningFor = undefined;
      const next = this.pending;
      this.pending = null;
      if (next) void this.refresh(next.folderId);
    }
  }

  /**
   * Called whenever the shown list or the folders change: once per opened list, checks it when it
   * was last checked more than {@link MAIL_STALE_AFTER_MS} ago (or never). Waits for the folders;
   * a shown search is never checked. While another check runs, the check waits for it.
   */
  checkIfStale(folderId: string | null, searching: boolean): void {
    const key = folderId ?? '';
    if (this.autoChecked !== null && this.autoChecked !== key) this.autoChecked = null;
    if (this.pending && (searching || (this.pending.folderId ?? '') !== key)) {
      // The waiting check is no longer wanted now; decide again when the list is shown unsearched.
      this.pending = null;
      if (this.autoChecked === key) this.autoChecked = null;
    }
    if (searching || this.autoChecked === key) return;
    const trees = this.folders.trees();
    if (!trees) return;
    const checked: (MailFolderResponse | null)[] = folderId
      ? [this.folders.folderById().get(folderId) ?? null]
      : trees.map((tree) => inboxOf(tree));
    const known = checked.filter((folder): folder is MailFolderResponse => !!folder);
    this.autoChecked = key;
    if (!known.length || !known.some(isStale)) return;
    if (this.runningFor === folderId) return;
    if (untracked(() => this.running())) this.pending = { folderId };
    else untracked(() => void this.refresh(folderId));
  }

  /** Whether `folderId` (null: "All inboxes") is the shown list. */
  private shows(folderId: string | null): boolean {
    return this.store.scope().folderId === folderId;
  }

  /** Reloads the shown list in place; a list that has not loaded (or failed to) loads anew. */
  private reloadList(): Promise<void> {
    return this.store.items() === null || this.store.loadError() !== null
      ? this.store.reload()
      : this.store.refresh();
  }

  /** "All inboxes": which accounts could not be checked, and why. */
  private failureMessage(result: MailSyncResult): string {
    const accounts = this.folders.accountById();
    const failed = result.failures
      .map((failure) => {
        const name =
          accounts.get(failure.accountId)?.emailAddress ||
          $localize`:@@mail.refresh.unknownAccount:an account`;
        return `${name} (${failure.detail})`;
      })
      .join(', ');
    return $localize`:@@mail.refresh.inboxesFailed:Not every Inbox could be checked: ${failed}:accounts:`;
  }
}

function isStale(folder: MailFolderResponse): boolean {
  const synced = folder.lastSyncedAt ? Date.parse(folder.lastSyncedAt) : NaN;
  return Number.isNaN(synced) || Date.now() - synced > MAIL_STALE_AFTER_MS;
}
