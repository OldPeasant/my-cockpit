# Fix Report

Date: 2026-12-02

Task: review-next-all - Weekly review: show all Next actions (stale ones first)

Scope: current task; one finding from the test-writer report (reviews/review-next-all/tests.md), supplied by the parent worker.

## Fixed findings

### T1 - Inbox schedule spec hardcodes a date that is now in the past

Files changed:
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`

Problem:
The test "S asks for a date, Enter schedules" typed the fixed date 2026-12-01 into the schedule prompt and expected it as `scheduledDate`. Since today (2026-12-02) that date is in the past, the inbox correctly refuses to schedule it, so `sh scripts/check.sh` failed. The production behavior (rejecting past dates) is correct; the test was time-dependent.

Fix:
Test only. The test now computes `const future = addDays(localDate(), 2)` (helpers already imported in the spec) and uses it both as the input value and as the expected `scheduledDate`. Production code is unchanged. The assertion strength is the same.

Validation:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/inbox` - Pass (2 files, 113 tests)
- `npx --prefix web prettier --check web/src/app/features/gtd/inbox/inbox-page.spec.ts` - Pass
- `npm --prefix web run check` (lint + all web unit tests + build) - Pass (203 files, 5248 tests)

## Not fixed

None.

## Other hardcoded late-2026 dates (reported, not changed)

A grep of `web/src` spec files for `'2026-11-..'` and `'2026-12-..'` finds many literal dates, for example in:
- `gtd/projects/projects-pages.spec.ts` (project due date 2026-12-01), `gtd/projects/project-form.spec.ts` (due/review dates 2026-11-xx, 2026-12-01)
- `gtd/task-detail/task-detail-create.spec.ts` (scheduled 2026-11-02), `gtd/task-detail/task-draft.spec.ts` (scheduled 2026-11-01/02/05)
- `gtd/task-detail/to-calendar-dialog.spec.ts`, `gtd/task-detail/task-reminders.spec.ts`, `gtd/data/task-store.spec.ts`, `capture/capture-dialog.spec.ts`, `calendar/edit/event-dialog.spec.ts`, `contacts/*.spec.ts`, `gtd/inbox/inbox-page.spec.ts` line ~620 (calendar conversion 2026-11-03)

None of them currently fails: the full web suite passes on 2026-12-02, so these paths either accept past dates or do not validate against today. They were left unchanged as instructed. The only remaining risk is if a future change adds a "not in the past" rule to one of those inputs; future-dated literals such as 2026-12-10, 2026-12-24 and 2026-12-31 in `event-dialog.spec.ts` and `to-calendar-dialog.spec.ts` would also become past dates after those days, but none of those inputs is currently validated against today.

## Validation summary

Focused tests:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/inbox` - Pass (113 tests)
- `npx --prefix web prettier --check web/src/app/features/gtd/inbox/inbox-page.spec.ts` - Pass

Full test suite:
- `npm --prefix web run check` - Pass (203 test files, 5248 tests). The build prints two existing budget warnings (initial bundle, calendar-view.scss) that this change did not cause.

Lint/type-check/build:
- Included in `npm --prefix web run check` - Pass

`.taskcheck`:
- Not run by the fixer (server and android parts untouched; the parent worker runs `sh scripts/check.sh`).

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
