# Fix Report

Date: 2026-12-16

Task: web-high-prio-toggle - Web high prio toggle, P key and hint

Scope: findings CR-2 and CR-3 of reviews/web-high-prio-toggle/review.md (base d832c1044f1ccf9aae4be33a6d1dfffa24fa93d8, code at HEAD 6a8bc5f69), production code under web/src/app/features/gtd. CR-1 (missing tests) is handled by the parallel test-writer and was not part of this fixer run.

## Fixed findings

### CR-2 - Overlapping high prio writes are not guarded outside the ListPage views

Files changed:
- `web/src/app/features/gtd/ui/high-prio-toggle.ts`
- `web/src/app/features/gtd/inbox/inbox-page.ts`
- `web/src/app/features/gtd/next/next-view.ts` (doc comment only)
- `web/src/app/features/gtd/today/today-view.ts` (doc comment only)
- `web/src/app/features/gtd/ui/high-prio-toggle-guards.spec.ts` (new regression tests)

Problem:
Next, Today and the Inbox called `HighPrioToggle.toggle` directly, so a second `P` on the same task, or `P` followed by a processing action in the Inbox, sent a second write with the stale version while the first PATCH was still running (412, rollback, error).

Fix:
The in-flight tracking lives in the shared `HighPrioToggle` service, so every caller gets it: a signal set of task ids being saved, filled before the update and cleared in `finally`. `toggle` returns `undefined` without writing while the same task id is being saved; other tasks are unaffected. A new `isSaving(id)` method exposes it. `InboxPage.choose` (keys and buttons, including opening the prompt or calendar dialog) and `InboxPage.run` (prompt confirm, calendar dialog result) ignore the action while the current item's flag is being saved. ListPage (Waiting, Scheduled) keeps its existing `run` guard unchanged.

Validation:
- `npx ng test --watch=false --include` (high-prio-toggle-guards.spec.ts, high-prio-toggle.spec.ts, task-detail, inbox-page.spec.ts, next, today) - Pass (19 files, 820 tests)

### CR-3 - Two diverging definitions of "may be high prio"

Files changed:
- `web/src/app/features/gtd/task-detail/task-draft.ts`
- `web/src/app/features/gtd/task-detail/task-detail.html`
- `web/src/app/features/gtd/ui/high-prio-toggle-guards.spec.ts` (new regression tests)

Problem:
`highPrioAllowed` (form) let a done task be flagged, while `canBeHighPrio` (`P` key, Inbox button) refused it.

Fix:
`highPrioAllowed(draft, task?)` takes the saved task as an optional second argument: besides Someday and tickler, it refuses a done task that is not flagged yet, matching `canBeHighPrio`; a done task that is already flagged can still be cleared. `patchFor` passes its `base`, and the checkbox's `checked`/`disabled` bindings pass `task()`. The "Someday and tickler tasks can't be high prio" note still only appears for those draft reasons (no new i18n unit). `createRequest` is unchanged: a new task is never done.

Validation:
- same focused run as above - Pass

## Not fixed

None (CR-1 was outside this fixer run's supplied scope).

## Validation summary

Focused tests:
- `cd web && npx ng test --watch=false --include ...` (19 files touching the changed code) - Pass, 820 tests

Full test suite:
- `cd web && npx ng test --watch=false` - Pass, 207 files, 5403 tests

Lint/type-check/build:
- `npx prettier --check` on every file this fixer changed or created - Pass
- `npx prettier --check src/app/features/gtd` - warns on inbox-page.spec.ts, list-pages.spec.ts and task-draft.spec.ts, which the parallel test-writer is editing; none was touched by this fixer
- `npm run lint` - 1 error in ui/high-prio-toggle.spec.ts:73 (empty arrow function), a test-writer file in progress, not touched by this fixer; no lint findings in the fixer's files

`.taskcheck`:
- Not run (Gradle excluded by the parent instruction; the parent runs it after the test-writer finishes)

Remaining unresolved findings:
0 of the supplied findings (CR-2, CR-3)

Note: no Inbox component-level regression test was added for the ignored action during a pending toggle, because the parent asked the fixer to stay out of inbox-page.spec.ts while the test-writer edits it; the guard is covered at service level in high-prio-toggle-guards.spec.ts.

## Final status

All validated findings fixed and validation passed (the remaining prettier/lint warnings come from test-writer spec files that are still being edited).
