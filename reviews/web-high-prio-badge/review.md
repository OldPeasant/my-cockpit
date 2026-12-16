# Code Review

Date: 2026-12-16

Task: web-high-prio-badge - Web high prio badge and capture preview

Scope: `git diff 3c6016909..456e83e54` (one task commit, committed changes only)

Requirements:
- tasks/web-high-prio-badge.md acceptance criteria and recorded assumption
- SPEC.md §5.2 "High prio" rules, §5.3 "High prio display", §4.5 capture tokens
- docs/ARCHITECTURE.md and AGENTS.md conventions (feature folders, i18n, lint)

Git range:
- Branch: main
- HEAD: 456e83e54
- Base/start: 3c6016909be23a8eac503ff3b949efece3b7a785
- Commits reviewed: 1 (456e83e54 "web: high prio badge in task row, task detail and capture preview")
- Uncommitted changes: none

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## What was checked

- `HighPrioBadge` (web/src/app/features/gtd/ui/high-prio-badge.ts): icon (aria-hidden SVG) plus text
  label plus age, so not color only; renders nothing without `highPrioSince`; age is computed from
  the local calendar date of the flag to the `today` input via UTC day arithmetic, so DST changes
  do not cause off-by-one errors; negative ages clamp to 0 ("today").
- Wording: 0 days "High prio · today", 1 day "High prio · 1 day", n days "High prio · n days";
  German targets "Hohe Priorität · seit heute / 1 Tag / n Tage" in messages.de.xlf match the spec
  label "Hohe Priorität". messages.xlf changes are the four new units plus location line updates of
  existing units (no units from other tasks added, no duplicates).
- Coverage of views: the shared `app-task-row` is used by Inbox, Next, Today, Waiting, Scheduled,
  Tickler, Someday, Logbook and project detail; all pass `[today]`, which the row forwards to the
  badge. The badge is shown for done tasks too (Logbook keeps the value, SPEC §5.2). Task detail
  shows the badge in the header. Project detail order is untouched (only the badge, as §5.3 says).
- Capture preview: a `!!` token plus "High prio" text appears when `CapturePreviewResponse.highPrio`
  is true and disappears when false; the `!!` glyph is aria-hidden, the text is translated
  (`capture.highPrio`).
- Tests: badge label 0/1/n days, German translation via `loadTranslations`, day counting across
  midnight, month and DST, clock skew, rendering with and without `since`; task row with badge
  (open and done) and without the flag; capture preview with and without the flag.
- Styling uses existing M3 tokens only (`--mat-sys-tertiary-container`, label-small); no secrets,
  no unsafe HTML, no new dependencies.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Task detail badge has no test**
    - File: `web/src/app/features/gtd/task-detail/task-detail.html:54`
    - Category: Tests
    - Problem: The acceptance criterion requires the badge in task detail, and the template adds it
      (`@if (task()?.highPrio)`), but no task-detail spec asserts that the badge appears for a
      high-prio task or is absent otherwise (`grep highPrio task-detail/*.spec.ts` finds nothing).
    - Why it matters: A later edit of the large task-detail header could drop the badge without
      any test failing; the badge component itself is well tested, so the risk is limited.
    - Suggested fix: Add one task-detail spec case loading a task with `highPrio: true` and a
      `highPrioSince`, asserting `app-high-prio-badge .badge` text, and one with `highPrio: false`.

## Review conclusion

No material issues found.
