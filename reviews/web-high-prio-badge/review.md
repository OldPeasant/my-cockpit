# Code Review

Date: 2026-12-16

Task: web-high-prio-badge - Web high prio badge and capture preview

Scope: `git diff 3c6016909..456e83e54` (one task commit, committed changes only), plus the delta
review of the test-only commit `git diff 9ac73a66c..61b8b3010 -- web` (see "Delta review" below)

Requirements:
- tasks/web-high-prio-badge.md acceptance criteria and recorded assumption
- SPEC.md §5.2 "High prio" rules, §5.3 "High prio display", §4.5 capture tokens
- docs/ARCHITECTURE.md and AGENTS.md conventions (feature folders, i18n, lint)

Git range:
- Branch: main
- HEAD: 61b8b3010 (initial review at 456e83e54)
- Base/start: 3c6016909be23a8eac503ff3b949efece3b7a785
- Commits reviewed: 2 (456e83e54 "web: high prio badge in task row, task detail and capture
  preview"; 61b8b3010 "test: high prio badge in task detail, logbook, project detail; de xlf
  targets"). 9ac73a66c only adds this report.
- Uncommitted changes: none

Summary: 0 P0, 0 P1, 0 P2, 0 P3 open (CR-1, P3, resolved by 61b8b3010)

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

- [x] **CR-1 | Task detail badge has no test** (resolved in 61b8b3010, see delta review)
    - File: `web/src/app/features/gtd/task-detail/task-detail.html:54`
    - Category: Tests
    - Problem: The acceptance criterion requires the badge in task detail, and the template adds it
      (`@if (task()?.highPrio)`), but no task-detail spec asserts that the badge appears for a
      high-prio task or is absent otherwise (`grep highPrio task-detail/*.spec.ts` finds nothing).
    - Why it matters: A later edit of the large task-detail header could drop the badge without
      any test failing; the badge component itself is well tested, so the risk is limited.
    - Suggested fix: Add one task-detail spec case loading a task with `highPrio: true` and a
      `highPrioSince`, asserting `app-high-prio-badge .badge` text, and one with `highPrio: false`.

## Delta review (test-only commit 61b8b3010)

Scope: `git diff 9ac73a66c..61b8b3010 -- web` (5 spec files, test code only; the commit also adds
`reviews/web-high-prio-badge/tests.md`). No production file changed, so the review of 456e83e54
above still applies to the production code.

What was checked:

- task-detail.spec.ts, new `high prio badge` block: badge text "High prio · 12 days" plus the
  aria-hidden icon; badge on a done task ("1 day"); no badge and no "High prio" text without the
  flag; badge appears ("today") and disappears when a `TASK UPDATED` change event reloads the task
  (uses the existing `server`, `events` and `refresh` helpers of the spec). This exercises the
  `@if (task()?.highPrio)` header block at task-detail.html:54 both ways, so CR-1 is resolved.
- list-pages.spec.ts (Logbook): a done high-prio task shows "High prio · 5 days" and a done task
  without the flag shows none; covers the Logbook part of AC1.
- projects-pages.spec.ts (project detail): only the flagged task of the project shows
  "High prio · 4 days"; covers the project detail part of AC1.
- task-row.spec.ts: no badge for a leftover `highPrioSince` without the flag nor for the flag
  without `highPrioSince` (matches the template condition `task.highPrio && task.highPrioSince` and
  the recorded assumption); the age follows the row's `today` input ("1 day" against the fixed
  `TODAY` 2026-10-20, "today" with `today` 2026-10-19).
- high-prio-badge.spec.ts: plural from 2 days, 365 days, negative age reads "today"; age updates
  when `today` changes; badge hides for `null` and empty `since`; default `today` is the browser's
  local date; German label rendered in the component ("Hohe Priorität · 2 Tage"); the German
  targets are read from `src/locale/messages.de.xlf` and compared, so the inline
  `loadTranslations` copy cannot drift from the real file. The `{$days}` rendering of the
  xliff `x` element with id "days" matches the actual target at messages.de.xlf:16716. Reading the file
  via `process.cwd()` and `node:fs` with a triple-slash reference to the node types follows the existing
  precedent in push-sw.spec.ts and app-icons.spec.ts.
- Date and timezone dependence: the fixed-date cases (task row, badge host) build `since` with the
  local `new Date(y, m, d, h)` constructor and compare against fixed ISO dates, and the badge counts
  from the local date of the flag, so they pass in any timezone. The relative cases (task detail,
  Logbook, project detail, badge default `today`) set the flag time to local noon N days before now
  with `setDate`, which stays correct across DST and month ends. The only residual dependence is a
  run that crosses local midnight between building the fixture data and the component reading its
  `today`; that window is milliseconds and the same pattern already exists in these specs (for
  example the module-level `today` and the Logbook `at` helper in list-pages.spec.ts), so it is not
  reported as a finding.
- Test quality: assertions target rendered text and DOM (behavior), not internals; no existing
  test was removed, skipped or weakened (the only modified lines widen the test host's `since` type
  to `string | null | undefined` and turn its fixed `today` attribute into a signal input, needed
  for the new cases). The `completedAt` in the task-detail done case is a fixed past date while the
  flag time is relative; this is harmless because only `highPrioSince` drives the badge age.
- Execution: per tests.md the focused suite (7 files, 379 tests) and the whole web Vitest suite
  with coverage (204 files, 5299 tests) passed. This reviewer did not re-run them; the parent worker
  still runs `npm run check` and `.taskcheck` for AC3.

Delta findings: none.

## Review conclusion

No material issues found. CR-1 (P3) is resolved by the test-only commit 61b8b3010; the delta
adds correct, timezone-safe tests and introduces no new findings.
