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

  /** Checks `folderId` (null: "All inboxes") now, then reloads the list. */
  async refresh(folderId: string | null): Promise<void> {
    if (this.running()) return;
    this.running.set(true);
    try {
      const result = folderId
        ? await this.mail.syncFolder(folderId)
        : await this.mail.syncInboxes();
      if (result.failures.length) this.notifications.error(this.failureMessage(result));
      if (result.done && this.store.scope().folderId === folderId) await this.store.refresh();
    } catch (error) {
      this.notifications.error(
        error instanceof ApiError
          ? error.userMessage
          : $localize`:@@mail.refresh.failed:The folder could not be checked.`,
      );
    } finally {
      this.running.set(false);
    }
  }

  /**
   * Called whenever the shown list or the folders change: once per opened list, checks it when it
   * was last checked more than {@link MAIL_STALE_AFTER_MS} ago (or never). Waits for the folders;
   * a shown search is never checked.
   */
  checkIfStale(folderId: string | null, searching: boolean): void {
    const key = folderId ?? '';
    if (this.autoChecked !== null && this.autoChecked !== key) this.autoChecked = null;
    if (searching || this.autoChecked === key) return;
    const trees = this.folders.trees();
    if (!trees) return;
    const checked: (MailFolderResponse | null)[] = folderId
      ? [this.folders.folderById().get(folderId) ?? null]
      : trees.map((tree) => inboxOf(tree));
    const known = checked.filter((folder): folder is MailFolderResponse => !!folder);
    this.autoChecked = key;
    if (!known.length || !known.some(isStale)) return;
    untracked(() => void this.refresh(folderId));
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
