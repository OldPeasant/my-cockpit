---
title: Web: add a task directly to Next/Waiting/Scheduled/Someday
status: done
owner: dell26/agent-1
deps: []
touches: [web/src/app/features/gtd/task-detail,web/src/app/features/gtd/next,web/src/app/features/gtd/lists,web/src/locale]
prio: 1
lease_until: 
releases: 1
extended: 
---
## Goal
The owner wants to add an action that is already clear straight to Next Actions (or Waiting For, Scheduled, Someday),
without capturing it to the Inbox first and processing it afterwards. SPEC.md §5.3 "Add directly to a list" (already
updated, don't edit it). The server API is ready: `POST /api/v1/tasks` takes `list` and all other fields, so this is
web-only. Android gets the same in `and-gtd-add-to-list`.

## Acceptance criteria
- [x] Next Actions, Waiting For, Scheduled and Someday views show an "Add" button ("+ Next action", "+ Waiting for", ...;
      German translations). It opens the task form (`features/gtd/task-detail`, reused, not a second form) in create mode
      with the view's list preset. All fields of the edit form are available: title (required), notes, contexts, energy,
      creativity, estimate, project (incl. "New project…"), due date/time, and the list's own field (Scheduled: required
      scheduled date; Waiting For: waiting for text/contact, `waitingSince` = today). The list can still be changed in the form
  - verified (2026-11-29 09:31+0100 by dell26/agent-1): npm --prefix web run test:ci -- --include src/app/features/gtd -> 1115 passed; task-detail-create.spec.ts (create mode per list: Next/Waiting waitingSince=today/Scheduled required date/Someday, all fields, list change) + list-pages/next-view specs (button labels on 4 views) pass; de translations in messages.de.xlf checked by code-reviewer
- [x] Save creates exactly one task through `POST /api/v1/tasks` (client UUIDv7 id, so a retry after a network error doesn't
      duplicate it); it appears in the view without a reload (filters still apply: a task that doesn't match the active
      filter shows a short "Added, hidden by the filter" notice). Cancel / Escape creates nothing; parts of the form that only
      make sense for an existing task (checklist, reminders, links, delete, convert, complete) are hidden or disabled until saved
  - verified (2026-11-29 09:31+0100 by dell26/agent-1): npm --prefix web run test:ci -- --include src/app/features/gtd -> pass: task-detail-create.spec.ts one POST with UUIDv7, same id on retry after network error, Cancel/Escape create nothing, existing-only sections hidden; list-pages/next-view specs: shown without reload + 'Added, hidden by the filter' notice
- [x] On those four views the `N` key (not in an input/textarea/contenteditable, no modifier, no dialog open) opens the same
      form; it is listed where the app documents its hotkeys (if anywhere) and does not clash with existing hotkeys
  - verified (2026-11-29 09:31+0100 by dell26/agent-1): npm --prefix web run test:ci -- --include src/app/features/gtd -> pass: task-create-dialog.spec.ts isAddHotkey ignores inputs/textarea/select/contenteditable/modifiers/open dialog, N listed in ? shortcut overview; page specs N on all 4 views; reviewer confirmed no clash
- [x] Keyboard-only and screen reader usable (focus moves to the title on open and back to the button on close; button has an
      accessible name); new strings are in `messages.xlf` and `messages.de.xlf`
  - verified (2026-11-29 09:31+0100 by dell26/agent-1): npm --prefix web run test:ci -- --include src/app/features/gtd -> pass: focus to #td-title on open (dialog autoFocus false), back to button on close, accessible names; 14 new strings present in messages.xlf and messages.de.xlf (code-reviewer checked)
- [x] Unit tests cover the criteria above (create mode per list, required fields, retry idempotency, cancel, filter notice,
      hotkey); `cd web && npm run check` passes
  - verified (2026-11-29 09:32+0100 by dell26/agent-1): npm --prefix web run check at 04ae269b0+reviews -> exit 0, lint clean, 200 test files passed, build ok; new specs task-detail-create/task-create-dialog + extended task-draft/list-pages/next-view cover create mode per list, required fields, retry idempotency, cancel, filter notice, hotkey
- ASSUMPTION (2026-11-29 09:15+0100 by dell26/agent-1): Create mode does not offer Tickler in the List selector (POST /tasks has no ticklerDate; Tickler needs a move of a saved task); the Waiting For contact picker is not added because the edit form only has the waiting-for text
- ASSUMPTION (2026-11-29 09:15+0100 by dell26/agent-1): Added a one-line public TaskStore.added(task) in features/gtd/data (outside touches) so the view shows the created task without a reload; New project... in create mode only assigns the project, the task is created by Add task
- release by dell26/agent-1: Implemented (commits on wip): TaskDetail create mode (createIn input, created output, POST with client uuidv7 kept across retries, Escape/Cancel close, checklist/reminders/links/header actions hidden, Tickler hidden), task-create-dialog.ts (TaskCreateDialog, openTaskCreate, AddTaskButton with N hotkey + PageShortcuts entry + 'Added, hidden by the filter' notice), buttons on Next/Waiting/Scheduled/Someday, TaskStore.added, en+de i18n. Existing gtd unit tests pass (1023). Left: new unit tests (create mode per list, required fields, retry idempotency, cancel, filter notice, hotkey), npm run check, verify criteria, quality helpers (test-writer, code-reviewer), quality.json, done.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 96fb18a46; criteria verified 5/5
