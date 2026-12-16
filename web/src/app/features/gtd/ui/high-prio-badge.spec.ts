/// <reference types="node" />
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { clearTranslations, loadTranslations } from '@angular/localize';
import { HighPrioBadge, highPrioDays, highPrioLabel } from './high-prio-badge';

@Component({
  imports: [HighPrioBadge],
  template: `<app-high-prio-badge [since]="since()" [today]="today()" />`,
})
class Host {
  readonly since = signal<string | null | undefined>(undefined);
  readonly today = signal('2026-12-16');
}

describe('HighPrioBadge', () => {
  it('words the age for 0, 1 and n days', () => {
    expect(highPrioLabel(0)).toBe('High prio · today');
    expect(highPrioLabel(1)).toBe('High prio · 1 day');
    expect(highPrioLabel(12)).toBe('High prio · 12 days');
  });

  it('uses the plural from 2 days on and never a negative age', () => {
    expect(highPrioLabel(2)).toBe('High prio · 2 days');
    expect(highPrioLabel(365)).toBe('High prio · 365 days');
    expect(highPrioLabel(-3)).toBe('High prio · today');
  });

  it('counts calendar days from the local date of the flag to today', () => {
    expect(highPrioDays(new Date(2026, 11, 16, 0, 5).toISOString(), '2026-12-16')).toBe(0);
    expect(highPrioDays(new Date(2026, 11, 15, 23, 55).toISOString(), '2026-12-16')).toBe(1);
    expect(highPrioDays(new Date(2026, 11, 4, 9).toISOString(), '2026-12-16')).toBe(12);
    // Across a month and DST change.
    expect(highPrioDays(new Date(2026, 9, 20, 12).toISOString(), '2026-12-16')).toBe(57);
    // A clock ahead of the browser never shows a negative age.
    expect(highPrioDays(new Date(2026, 11, 17, 8).toISOString(), '2026-12-16')).toBe(0);
  });

  it('shows an icon plus the text label, and nothing without a flag time', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.badge')).toBeNull();

    fixture.componentInstance.since.set(new Date(2026, 11, 4, 9).toISOString());
    fixture.detectChanges();
    const badge = el.querySelector('.badge');
    expect(badge?.textContent?.trim()).toBe('High prio · 12 days');
    expect(badge?.querySelector('svg[aria-hidden="true"]')).not.toBeNull();
  });

  it('updates the age when today changes and hides again when the flag time is cleared', () => {
    const fixture = TestBed.createComponent(Host);
    const el = fixture.nativeElement as HTMLElement;
    fixture.componentInstance.since.set(new Date(2026, 11, 16, 10).toISOString());
    fixture.detectChanges();
    expect(el.querySelector('.badge')?.textContent?.trim()).toBe('High prio · today');

    fixture.componentInstance.today.set('2026-12-17');
    fixture.detectChanges();
    expect(el.querySelector('.badge')?.textContent?.trim()).toBe('High prio · 1 day');

    fixture.componentInstance.since.set(null);
    fixture.detectChanges();
    expect(el.querySelector('.badge')).toBeNull();

    fixture.componentInstance.since.set('');
    fixture.detectChanges();
    expect(el.querySelector('.badge')).toBeNull();
  });

  it('defaults today to the local date of the browser', () => {
    const fixture = TestBed.createComponent(HighPrioBadge);
    const since = new Date();
    since.setDate(since.getDate() - 3);
    since.setHours(12, 0, 0, 0);
    fixture.componentRef.setInput('since', since.toISOString());
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('High prio · 3 days');
  });

  describe('in German', () => {
    // The same targets as messages.de.xlf.
    beforeEach(() =>
      loadTranslations({
        'gtd.highPrio.today': 'Hohe Priorität · seit heute',
        'gtd.highPrio.oneDay': 'Hohe Priorität · 1 Tag',
        'gtd.highPrio.days': 'Hohe Priorität · {$days} Tage',
      }),
    );
    afterEach(() => clearTranslations());

    it('matches the targets in messages.de.xlf', () => {
      // `ng test` runs from the web/ folder.
      const xml = readFileSync(join(process.cwd(), 'src', 'locale', 'messages.de.xlf'), 'utf8');
      const doc = new DOMParser().parseFromString(xml, 'application/xml');
      const target = (id: string) =>
        Array.from(doc.querySelector(`trans-unit[id="${id}"] target`)?.childNodes ?? [], (node) =>
          node.nodeType === node.ELEMENT_NODE
            ? `{$${(node as Element).getAttribute('id')}}`
            : node.textContent,
        ).join('');
      expect(target('gtd.highPrio.today')).toBe('Hohe Priorität · seit heute');
      expect(target('gtd.highPrio.oneDay')).toBe('Hohe Priorität · 1 Tag');
      expect(target('gtd.highPrio.days')).toBe('Hohe Priorität · {$days} Tage');
      expect(target('capture.highPrio')).toBe('Hohe Priorität');
    });

    it('says Hohe Priorität with the age', () => {
      expect(highPrioLabel(0)).toBe('Hohe Priorität · seit heute');
      expect(highPrioLabel(1)).toBe('Hohe Priorität · 1 Tag');
      expect(highPrioLabel(12)).toBe('Hohe Priorität · 12 Tage');
    });

    it('renders the German label in the badge', () => {
      const fixture = TestBed.createComponent(Host);
      fixture.componentInstance.since.set(new Date(2026, 11, 14, 9).toISOString());
      fixture.detectChanges();
      const badge = (fixture.nativeElement as HTMLElement).querySelector('.badge');
      expect(badge?.textContent?.trim()).toBe('Hohe Priorität · 2 Tage');
      expect(badge?.querySelector('svg[aria-hidden="true"]')).not.toBeNull();
    });
  });
});
