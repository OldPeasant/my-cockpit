import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  inject,
  Injector,
  signal,
  viewChild,
} from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatDialog, MatDialogRef } from '@angular/material/dialog';
import { catchError, debounceTime, distinctUntilChanged, from, map, of, switchMap } from 'rxjs';
import { CapturePreviewResponse, TaskResponse } from '../../api/generated';
import { NotificationService } from '../../core/http';
import { UploadJob, UploadService } from '../files/upload/upload.service';
import { CaptureService } from './capture.service';
import { uuidv7 } from './uuidv7';

/** How long typing must pause before the syntax preview is requested. */
export const PREVIEW_DEBOUNCE_MS = 250;

/** Where a capture goes: a task in the Inbox, or (a single URL only) a bookmark in Read later. */
export type CaptureDestination = 'inbox' | 'readLater';

/** Whether `text` (trimmed) is exactly one absolute http(s) URL, which can go to Read later. */
export function isSingleUrl(text: string): boolean {
  if (!/^https?:\/\/\S+$/i.test(text)) return false;
  try {
    return Boolean(new URL(text).hostname);
  } catch {
    return false;
  }
}

interface PreviewResult {
  readonly text: string;
  readonly response: CapturePreviewResponse;
}

/**
 * The quick capture dialog (SPEC.md §4.5): one text field with a live preview of the capture syntax,
 * optional notes and a drop/paste area for attachments. Dropped and pasted files upload to the drive
 * root right away; the capture links the uploaded ones (`fileIds`), so saving waits until none is
 * still uploading or failed (the user retries or removes a failed one).
 * Enter saves and closes, Shift+Enter saves and keeps the dialog open for the next one. The task goes
 * to the Inbox unless the capture syntax picks Next actions or Waiting for; the primary button names
 * the list the preview shows.
 * A single URL without attachments can go to Read later instead (a bookmark, its notes as the
 * description); the choice is kept for the next capture of the open dialog.
 *
 * Every draft has a client-generated UUIDv7 id: a failed save that is retried reuses it, so the
 * server never creates the item twice. A save that is still running ignores further submits.
 */
@Component({
  selector: 'app-capture-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  templateUrl: './capture-dialog.html',
  styleUrls: ['./capture-dialog.scss', './capture-destination.scss'],
})
export class CaptureDialog {
  private readonly captures = inject(CaptureService);
  private readonly notifications = inject(NotificationService);
  private readonly uploads = inject(UploadService);
  private readonly dialogRef = inject(MatDialogRef<CaptureDialog>, { optional: true });
  private readonly textField = viewChild.required<ElementRef<HTMLInputElement>>('textField');

  protected readonly text = signal('');
  protected readonly notes = signal('');
  /** Uploads of dropped or pasted files, linked to the capture once done. */
  protected readonly files = signal<readonly UploadJob[]>([]);
  /** Whether an attachment is still uploading: saving waits for it. */
  protected readonly uploading = computed(() => this.files().some((job) => !job.finished()));
  /** Whether an attachment failed: saving waits until the user retries or removes it. */
  protected readonly failedFiles = computed(() =>
    this.files().some((job) => job.state() === 'failed'),
  );
  protected readonly saving = signal(false);
  protected readonly dragging = signal(false);
  /** The chosen destination; only used while `readLaterOffered`. */
  protected readonly destination = signal<CaptureDestination>('inbox');
  /** Read later takes one URL and no attachments (a bookmark has no files). */
  protected readonly readLaterOffered = computed(
    () => this.files().length === 0 && isSingleUrl(this.text().trim()),
  );
  /** Whether saving now creates a read-later bookmark instead of an Inbox task. */
  protected readonly toReadLater = computed(
    () => this.readLaterOffered() && this.destination() === 'readLater',
  );
  /** Captures saved while the dialog stayed open (Shift+Enter). */
  protected readonly savedCount = signal(0);

  /** The id of the current draft; replaced only after a successful save. */
  private draftId = uuidv7();

  /** The last server reading together with the trimmed text it was computed for. */
  private readonly previewResult = toSignal(
    toObservable(this.text).pipe(
      map((text) => text.trim()),
      debounceTime(PREVIEW_DEBOUNCE_MS),
      distinctUntilChanged(),
      switchMap((text) =>
        text
          ? from(this.captures.preview(text)).pipe(
              map((response): PreviewResult => ({ text, response })),
              catchError(() => of(null)),
            )
          : of(null),
      ),
    ),
    { initialValue: null as PreviewResult | null },
  );

  /**
   * The server's reading of the current text; `null` while empty, while the preview of the current
   * text is pending or when it failed, so a reading of an older text is never shown.
   */
  protected readonly preview = computed(() => {
    const result = this.previewResult();
    return result && result.text === this.text().trim() ? result.response : null;
  });

  protected onTextKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Enter' || event.isComposing) return;
    event.preventDefault();
    void this.submit(event.shiftKey);
  }

  protected onNotesKeydown(event: KeyboardEvent): void {
    // Enter is a new line in the notes; Ctrl/Cmd+Enter saves.
    if (event.key !== 'Enter' || event.isComposing || !(event.ctrlKey || event.metaKey)) return;
    event.preventDefault();
    void this.submit(event.shiftKey);
  }

  protected onPaste(event: ClipboardEvent): void {
    const files = event.clipboardData?.files;
    if (files && files.length > 0) {
      event.preventDefault();
      this.addFiles(files);
    }
  }

  protected onDragOver(event: DragEvent): void {
    if (!event.dataTransfer?.types.includes('Files')) return;
    event.preventDefault();
    this.dragging.set(true);
  }

  protected onDrop(event: DragEvent): void {
    this.dragging.set(false);
    const files = event.dataTransfer?.files;
    if (files && files.length > 0) {
      event.preventDefault();
      this.addFiles(files);
    }
  }

  protected cancel(): void {
    this.dialogRef?.close();
  }

  /**
   * Saves the draft as a task (in the Inbox, or the list the capture syntax picks) or to Read later
   * (see `toReadLater`); with `keepOpen` the dialog is cleared for the next capture.
   * Returns whether a capture was saved.
   */
  async submit(keepOpen = false): Promise<boolean> {
    const rawText = this.text();
    const text = rawText.trim();
    if (this.saving() || this.uploading() || this.failedFiles() || !text) return false;
    this.saving.set(true);
    const rawNotes = this.notes();
    const files = this.files();
    const fileIds = files.flatMap((job) => job.result()?.id ?? []);
    const readLater = this.toReadLater();
    try {
      const notes = rawNotes.trim();
      let saved: unknown;
      if (readLater) {
        saved = await this.captures.readLater(text, notes || undefined);
        this.notifications.info($localize`:@@capture.savedReadLater:Saved to Read later`);
      } else {
        const task = await this.captures.save({
          id: this.draftId,
          text,
          ...(notes ? { notes } : {}),
          ...(fileIds.length ? { fileIds } : {}),
        });
        saved = task;
        this.draftId = uuidv7();
        this.notifications.info(savedMessage(task.list, task.title));
      }
      if (keepOpen) {
        // Clear only what was saved: input added while the save ran is the next capture.
        if (this.text() === rawText) this.text.set('');
        if (this.notes() === rawNotes) this.notes.set('');
        this.files.update((current) => current.filter((job) => !files.includes(job)));
        this.savedCount.update((n) => n + 1);
        this.textField().nativeElement.focus();
      } else {
        this.dialogRef?.close(saved);
      }
      return true;
    } catch {
      // The error interceptor already told the user; the draft and its id stay for a retry.
      return false;
    } finally {
      this.saving.set(false);
    }
  }

  protected retryLabel(job: UploadJob): string {
    const name = job.name;
    return $localize`:@@capture.retryFile:Retry ${name}:name:`;
  }

  protected removeLabel(job: UploadJob): string {
    const name = job.name;
    return $localize`:@@capture.removeFile:Remove ${name}:name:`;
  }

  protected retryFile(job: UploadJob): void {
    this.uploads.retry(job);
  }

  /** Removes an attachment, cancelling its upload when it has not finished. */
  protected removeFile(job: UploadJob): void {
    if (!job.finished() || job.state() === 'failed') this.uploads.cancel(job);
    this.files.update((jobs) => jobs.filter((other) => other !== job));
  }

  private addFiles(files: FileList): void {
    const jobs = this.uploads.upload(Array.from(files), null);
    this.files.update((current) => [...current, ...jobs]);
  }
}

/** The "Saved" feedback, naming the list the task landed in (the capture syntax may pick it). */
export function savedMessage(list: TaskResponse['list'], title: string): string {
  switch (list) {
    case 'NEXT':
      return $localize`:@@capture.savedNext:Captured to Next actions: ${title}:title:`;
    case 'WAITING':
      return $localize`:@@capture.savedWaiting:Captured to Waiting for: ${title}:title:`;
    default:
      return $localize`:@@capture.saved:Captured to Inbox: ${title}:title:`;
  }
}

/** Opens the dialog with the caller's injector, so its content sees route-level providers. */
export function openCaptureDialog(injector: Injector): MatDialogRef<CaptureDialog> {
  return injector.get(MatDialog).open(CaptureDialog, {
    width: '560px',
    maxWidth: '95vw',
    autoFocus: '#capture-text',
    ariaLabelledBy: 'capture-title',
    injector,
  });
}
