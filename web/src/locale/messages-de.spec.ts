/// <reference types="node" />
// The German translation file (task i18n-german). `npm run build:de` fails on a trans-unit that is
// missing from messages.de.xlf, but Angular's XLIFF 1.2 loader silently falls back to the English
// <source> when a unit has no <target>, and it does not notice a translation that drops a
// placeholder or was written for an older English text. These checks keep messages.de.xlf in step
// with the extracted messages.xlf (`npm run i18n:extract`).
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

// `ng test` runs from the web/ folder.
const localeDir = join(process.cwd(), 'src', 'locale');

interface Unit {
  source: string;
  target: string | null;
  placeholders: string[];
  targetPlaceholders: string[];
}

/** Message text with every `<x id="..."/>` placeholder written as `<id>` (no braces, see icuCases). */
function text(el: Element): string {
  return Array.from(el.childNodes)
    .map((node) =>
      node.nodeType === node.ELEMENT_NODE
        ? `<${(node as Element).getAttribute('id')}>`
        : (node.textContent ?? ''),
    )
    .join('');
}

function placeholders(el: Element | null): string[] {
  if (!el) return [];
  return Array.from(el.getElementsByTagName('x'))
    .map((x) => x.getAttribute('id') ?? '')
    .sort();
}

function load(file: string): Map<string, Unit> {
  const xml = readFileSync(join(localeDir, file), 'utf8');
  const doc = new DOMParser().parseFromString(xml, 'application/xml');
  expect(doc.getElementsByTagName('parsererror')).toHaveLength(0);
  const units = new Map<string, Unit>();
  for (const unit of Array.from(doc.getElementsByTagName('trans-unit'))) {
    const id = unit.getAttribute('id') ?? '';
    expect(units.has(id), `duplicate trans-unit ${id} in ${file}`).toBe(false);
    const source = unit.getElementsByTagName('source')[0];
    const target = unit.getElementsByTagName('target')[0] ?? null;
    units.set(id, {
      source: text(source),
      target: target ? text(target) : null,
      placeholders: placeholders(source),
      targetPlaceholders: placeholders(target),
    });
  }
  return units;
}

/** ICU case keys (`=0`, `one`, `other`, select values) in order of appearance, nested ones included. */
function icuCases(message: string): string[] {
  if (!/^\{VAR_(PLURAL|SELECT)/.test(message.trim())) return [];
  return Array.from(message.matchAll(/([=\w-]+)\s*\{/g), (m) => m[1]).sort();
}

const english = load('messages.xlf');
const german = load('messages.de.xlf');

describe('German translations (messages.de.xlf)', () => {
  it('declares German as the target language of an XLIFF 1.2 file', () => {
    const xml = readFileSync(join(localeDir, 'messages.de.xlf'), 'utf8');
    const doc = new DOMParser().parseFromString(xml, 'application/xml');
    expect(doc.documentElement.getAttribute('version')).toBe('1.2');
    const file = doc.getElementsByTagName('file')[0];
    expect(file.getAttribute('source-language')).toBe('en');
    expect(file.getAttribute('target-language')).toBe('de');
  });

  it('has a unit for every extracted message and none for messages that no longer exist', () => {
    expect(english.size).toBeGreaterThan(0);
    const missing = [...english.keys()].filter((id) => !german.has(id));
    const stale = [...german.keys()].filter((id) => !english.has(id));
    expect(missing).toEqual([]);
    expect(stale).toEqual([]);
  });

  it('translates the current English text of every message', () => {
    // A unit whose <source> differs from messages.xlf was translated from an older English text.
    const outdated = [...english].filter(
      ([id, en]) => german.get(id) && german.get(id)?.source !== en.source,
    );
    expect(outdated.map(([id]) => id)).toEqual([]);
  });

  it('gives every message a non-empty <target>', () => {
    const untranslated = [...german].filter(
      ([, de]) => de.target === null || de.target.trim() === '',
    );
    expect(untranslated.map(([id]) => id)).toEqual([]);
  });

  it('keeps every placeholder of the English message in the translation', () => {
    expect([...english.values()].some((en) => en.placeholders.length > 0)).toBe(true);
    const mismatched = [...english]
      .filter(([id, en]) => {
        const de = german.get(id);
        return de && JSON.stringify(de.targetPlaceholders) !== JSON.stringify(en.placeholders);
      })
      .map(([id]) => id);
    expect(mismatched).toEqual([]);
  });

  it('keeps the plural and select cases of ICU messages', () => {
    expect([...english.values()].some((en) => icuCases(en.source).includes('other'))).toBe(true);
    const mismatched = [...english]
      .filter(([id, en]) => {
        const target = german.get(id)?.target;
        return (
          target != null && JSON.stringify(icuCases(target)) !== JSON.stringify(icuCases(en.source))
        );
      })
      .map(([id]) => id);
    expect(mismatched).toEqual([]);
  });

  it('has the task actions, undo and notes messages in English and German (web-task-actions)', () => {
    const ids = [
      'gtd.undo.completed',
      'gtd.undo.deleted',
      'gtd.undo.action',
      'taskDetail.complete',
      'taskDetail.reopen',
      'taskDetail.completing',
      'taskDetail.reopening',
      'taskDetail.delete',
      'taskDetail.deleting',
      'taskDetail.editNotes',
      'taskDetail.deleteDirtyConfirm',
      'taskDetail.stepRename',
      'taskDetail.stepRenameField',
    ];
    expect(ids.filter((id) => !english.has(id))).toEqual([]);
    expect(ids.filter((id) => !german.get(id)?.target?.trim())).toEqual([]);
    // The undo messages name the task.
    expect(english.get('gtd.undo.completed')?.placeholders).toEqual(['title']);
    expect(german.get('gtd.undo.deleted')?.targetPlaceholders).toEqual(['title']);
  });

  it('has the read-later capture and Android app messages in English and German (web-small-gaps)', () => {
    const ids = [
      'capture.destinationLabel',
      'capture.destinationInbox',
      'capture.destinationReadLater',
      'capture.readLaterHint',
      'capture.save',
      'capture.saveReadLater',
      'capture.savedReadLater',
      'settings.androidApp',
      'settings.androidApp.hint',
      'settings.androidApp.loading',
      'settings.androidApp.none',
      'settings.androidApp.failed',
      'settings.androidApp.version',
      'settings.androidApp.versionUnknown',
      'settings.androidApp.details',
      'settings.androidApp.download',
      'settings.retry',
    ];
    expect(ids.filter((id) => !english.has(id))).toEqual([]);
    expect(ids.filter((id) => !german.get(id)?.target?.trim())).toEqual([]);
    // The German text is a translation, not the English text copied over.
    const copied = ids.filter(
      (id) =>
        !['settings.androidApp.version'].includes(id) &&
        german.get(id)?.target?.trim() === english.get(id)?.source.trim(),
    );
    expect(copied).toEqual([]);
    // The version and the size/date details keep their interpolations.
    expect(german.get('settings.androidApp.version')?.targetPlaceholders).toEqual([
      'INTERPOLATION',
    ]);
    expect(german.get('settings.androidApp.details')?.targetPlaceholders).toEqual([
      'INTERPOLATION',
      'INTERPOLATION_1',
    ]);
  });

  it('has the load-older-from-server messages in English and German (mail-load-older-ui)', () => {
    const expected: Record<string, string> = {
      'mail.loadOlderFromServer': 'Ältere vom Server laden',
      'mail.loadingOlder': 'Ältere Nachrichten werden vom Server geladen…',
      'mail.olderFailed': 'Nichts Älteres geladen: <INTERPOLATION>',
      'mail.list.nothingOlder': 'Auf dem Server gibt es keine älteren Nachrichten.',
    };
    const ids = Object.keys(expected);
    expect(ids.filter((id) => !english.has(id))).toEqual([]);
    expect(Object.fromEntries(ids.map((id) => [id, german.get(id)?.target?.trim()]))).toEqual(
      expected,
    );
    // The failure names its reason in both languages.
    expect(english.get('mail.olderFailed')?.placeholders).toEqual(['INTERPOLATION']);
  });

  it('has the messages of files without a preview in English and German (web-file-links-nopreview)', () => {
    const expected: Record<string, string> = {
      'files.openFile': 'Open <name>',
      'files.preview.unsupported': 'There is no preview for this type of file.',
      'files.preview.downloadFile': 'Download the file',
    };
    expect(
      Object.fromEntries(Object.keys(expected).map((id) => [id, english.get(id)?.source.trim()])),
    ).toEqual(expected);
    expect(
      Object.fromEntries(Object.keys(expected).map((id) => [id, german.get(id)?.target?.trim()])),
    ).toEqual({
      'files.openFile': '<name> öffnen',
      'files.preview.unsupported': 'Für diesen Dateityp gibt es keine Vorschau.',
      'files.preview.downloadFile': 'Datei herunterladen',
    });
    // The row of such a file opens the dialog now; it is no download link any more.
    expect(english.has('files.downloadFile')).toBe(false);
  });

  it('names the tickler and the new-today badge in English and German (web-gtd-tickler-chip)', () => {
    const ids = [
      'taskDetail.tickler',
      'inbox.action.tickler',
      'gtd.tickler.date',
      'gtd.tickler.hint',
      'taskDetail.error.ticklerRequired',
      'gtd.next.newToday',
    ];
    expect(Object.fromEntries(ids.map((id) => [id, english.get(id)?.source.trim()]))).toEqual({
      'taskDetail.tickler': 'Tickler',
      'inbox.action.tickler': 'Tickler',
      'gtd.tickler.date': 'Tickler date',
      'gtd.tickler.hint': 'Hidden until then; on that day it comes back to the Inbox.',
      'taskDetail.error.ticklerRequired': 'Pick the date it comes back.',
      'gtd.next.newToday': 'New today',
    });
    expect(Object.fromEntries(ids.map((id) => [id, german.get(id)?.target?.trim()]))).toEqual({
      'taskDetail.tickler': 'Wiedervorlage',
      'inbox.action.tickler': 'Wiedervorlage',
      'gtd.tickler.date': 'Wiedervorlage am',
      'gtd.tickler.hint': 'Bis dahin ausgeblendet; an diesem Tag kommt sie zurück in den Eingang.',
      'taskDetail.error.ticklerRequired': 'Wähle das Datum, an dem sie zurückkommt.',
      'gtd.next.newToday': 'Neu heute',
    });
    // The old separate tickler field and the Inbox's own label are gone: one name everywhere.
    expect(
      ['taskDetail.ticklerHint', 'inbox.prompt.ticklerDate'].filter((id) => english.has(id)),
    ).toEqual([]);
  });

  it('has the Tickler view messages in English and German (web-gtd-tickler-view)', () => {
    const ids = [
      'nav.tickler',
      'gtd.tickler.title',
      'gtd.tickler.backTomorrow',
      'gtd.tickler.backOn',
      'gtd.tickler.backOnYear',
      'gtd.tickler.empty',
    ];
    expect(Object.fromEntries(ids.map((id) => [id, english.get(id)?.source.trim()]))).toEqual({
      'nav.tickler': 'Tickler',
      'gtd.tickler.title': 'Tickler',
      'gtd.tickler.backTomorrow': 'Back tomorrow',
      'gtd.tickler.backOn': 'Back on <INTERPOLATION>',
      'gtd.tickler.backOnYear': 'Back on <INTERPOLATION>',
      'gtd.tickler.empty': 'Nothing in the tickler.',
    });
    expect(Object.fromEntries(ids.map((id) => [id, german.get(id)?.target?.trim()]))).toEqual({
      'nav.tickler': 'Wiedervorlage',
      'gtd.tickler.title': 'Wiedervorlage',
      'gtd.tickler.backTomorrow': 'Morgen zurück',
      'gtd.tickler.backOn': 'Zurück am <INTERPOLATION>',
      'gtd.tickler.backOnYear': 'Zurück am <INTERPOLATION>',
      'gtd.tickler.empty': 'Nichts auf Wiedervorlage.',
    });
  });

  it('has the high prio messages in English and German (web-high-prio, SPEC.md §5.2/§5.3)', () => {
    const labels = ['capture.highPrio', 'inbox.highPrio', 'taskDetail.highPrio'];
    expect(Object.fromEntries(labels.map((id) => [id, english.get(id)?.source.trim()]))).toEqual(
      Object.fromEntries(labels.map((id) => [id, 'High prio'])),
    );
    // SPEC.md §4 glossary: "High prio" / "Hohe Priorität".
    expect(Object.fromEntries(labels.map((id) => [id, german.get(id)?.target?.trim()]))).toEqual(
      Object.fromEntries(labels.map((id) => [id, 'Hohe Priorität'])),
    );
    // The badge with its age, and the hint shown above 3 open high-prio tasks.
    const ids = [
      'gtd.highPrio.today',
      'gtd.highPrio.oneDay',
      'gtd.highPrio.days',
      'gtd.highPrio.hint',
      'gtd.highPrio.hintOk',
      'taskDetail.highPrioNotNow',
    ];
    expect(ids.filter((id) => !english.has(id))).toEqual([]);
    expect(ids.filter((id) => !german.get(id)?.target?.trim())).toEqual([]);
    expect(english.get('gtd.highPrio.days')?.source).toBe('High prio · <days> days');
    expect(german.get('gtd.highPrio.days')?.target).toBe('Hohe Priorität · <days> Tage');
    expect(english.get('gtd.highPrio.hint')?.source).toBe(
      'You now have <count> high-prio tasks. Are they all really above everything else?',
    );
    expect(german.get('gtd.highPrio.hint')?.targetPlaceholders).toEqual(['count']);
    // Every German badge text starts with the German label, not the English one.
    const badges = ['gtd.highPrio.today', 'gtd.highPrio.oneDay', 'gtd.highPrio.days'];
    expect(badges.filter((id) => !german.get(id)?.target?.startsWith('Hohe Priorität · '))).toEqual(
      [],
    );
  });

  it('keeps the quick-capture due keywords the parser accepts (SPEC.md: !today, !tomorrow)', () => {
    // The parser (server CaptureParser) only understands the English keywords, so a hint that
    // shows a translated keyword teaches syntax that silently does nothing.
    const translatedKeywords = [...english]
      .flatMap(([id, en]) =>
        ['!today', '!tomorrow']
          .filter(
            (keyword) => en.source.includes(keyword) && !german.get(id)?.target?.includes(keyword),
          )
          .map((keyword) => `${id}: ${keyword}`),
      )
      .sort();
    expect(translatedKeywords).toEqual([]);
  });
});
