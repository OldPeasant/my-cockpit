import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { clearTranslations, loadTranslations } from '@angular/localize';
import { HighPrioBadge, highPrioDays, highPrioLabel } from './high-prio-badge';

@Component({
  imports: [HighPrioBadge],
  template: `<app-high-prio-badge [since]="since()" today="2026-12-16" />`,
})
class Host {
  readonly since = signal<string | undefined>(undefined);
}

describe('HighPrioBadge', () => {
  it('words the age for 0, 1 and n days', () => {
    expect(highPrioLabel(0)).toBe('High prio · today');
    expect(highPrioLabel(1)).toBe('High prio · 1 day');
    expect(highPrioLabel(12)).toBe('High prio · 12 days');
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

    it('says Hohe Priorität with the age', () => {
      expect(highPrioLabel(0)).toBe('Hohe Priorität · seit heute');
      expect(highPrioLabel(1)).toBe('Hohe Priorität · 1 Tag');
      expect(highPrioLabel(12)).toBe('Hohe Priorität · 12 Tage');
    });
  });
});
