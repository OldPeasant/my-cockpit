# Code Review

Date: 2026-12-16

Task: web-high-prio - Web: high prio badge, toggle, sorting and hint (integration of web-high-prio-badge, web-high-prio-sort, web-high-prio-toggle)

Scope: `git diff 1f09bfe18 HEAD -- web/src/app/features/gtd web/src/app/features/capture web/src/locale` (integration review of the three done subtasks against the parent acceptance criteria; changes by other agents outside these paths are out of scope)

Requirements:
- tasks/web-high-prio.md acceptance criteria (and the subtask files tasks/web-high-prio-badge.md, tasks/web-high-prio-sort.md, tasks/web-high-prio-toggle.md with their recorded assumptions)
- SPEC.md §4.5 (`!!` token), §5.2 "High prio", §5.3 "High prio display", §9.1 keyboard-first / `?` shortcut overview
- AGENTS.md project notes, docs/ARCHITECTURE.md conventions
- Parent agent instructions (integration focus, no Gradle / scripts/check.sh)

Git range:
- Branch: main
- HEAD: 75746d9b9a8cef617106e5e7422b07ee6a9f547c
- Base/start: 1f09bfe18
- Commits reviewed: 13 (commits in the range touching the scoped paths)

Summary: 0 P0, 0 P1, 0 P2, 2 P3

## Verification performed

- Read the full scoped diff and, in full, `ui/high-prio-toggle.ts`, `ui/high-prio-badge.ts`, `ui/task-row.ts`/`.html`, `data/task-order.ts`, `inbox/inbox-page.ts` (keyboard handling), the list page, Next, Today, Tickler, Waiting, Scheduled changes, task detail / task draft changes, capture dialog preview, and the project detail template.
- Badge: the shared `TaskRow` renders `HighPrioBadge` (icon svg + "High prio · N days" text) for every `app-task-row` user: Inbox, Next, Today, Waiting, Scheduled, Tickler, Someday, Logbook and project detail; task detail header renders it too. Logbook shows it for done tasks (badge is not limited to open tasks). German targets present in `messages.de.xlf` ("Hohe Priorität", "· seit heute", "· 1 Tag", "· N Tage", hint text, OK).
- Sort: `highPrioFirst` (open high-prio by oldest `highPrioSince`, then New today, then stable original order) is applied after filtering in Inbox (list and processing queue), Next (after server filter/preset and area narrowing), Today (per section), Waiting, Scheduled (per date group) and Tickler; project detail keeps `openTasks()` manual order. The old `newTodayFirst` in Next was removed and has no remaining callers.
- Toggle: edit form/task detail checkbox (`#td-high-prio`, disabled for Someday/tickler), Inbox processing button plus `P`, and `P` on a focused row in Inbox, Next, Today, Waiting and Scheduled. `isHighPrioKey` ignores typing targets, modifiers, repeats and already-handled events. Row handler calls `preventDefault`, and the Inbox document listener returns early on `defaultPrevented`, so the existing Inbox `P` = start processing does not also fire. No Inbox action letter uses `p` (`inbox-actions.ts`), and the shell shortcuts are Ctrl+K, Q, Ctrl+Shift+Space and `?`, so there is no clash.
- Hint: `HighPrioToggle.hintAfterSet` runs after a successful set (list `P`, Inbox processing, task detail save and create), counts open high-prio tasks via the dashboard summary, and shows a snackbar only when the count is above 3. The flag stays set either way.
- Capture preview: `!!` token plus "High prio" rendered when `p.highPrio`.
- Ran `cd web && npx ng test --watch=false --include 'src/app/features/gtd/**/*.spec.ts' --include 'src/app/features/capture/**/*.spec.ts'`. Result: 46 files, 1377 tests passed.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | P key silently swallowed on project detail rows**
    - File: `web/src/app/features/gtd/projects/project-detail-page.html:170`
    - Category: Integration
    - Problem: Project detail renders the shared `app-task-row` without a `(togglePrio)` binding. `TaskRow.onKeydown` (`web/src/app/features/gtd/ui/task-row.ts:75`) still calls `preventDefault()` on `P`, so pressing `P` on a focused open project task does nothing. SPEC.md §5.3 says the web toggles the flag with "`P` on a focused/selected task, when not in an input", and project tasks are open tasks that may be high prio. The toggle subtask recorded an assumption that project detail is outside its touches. That reason no longer applies to this parent task, which touches all of `features/gtd`.
    - Why it matters: Keyboard behavior differs between task lists. The badge shows on project detail rows, but the shortcut that works on the same row elsewhere does nothing there. The parent criterion says "list views" and the spec lists the six list views explicitly, so this is a consistency gap, not a criterion failure.
    - Suggested fix: Either wire `(togglePrio)` in project detail through `HighPrioToggle.toggle` with the page's store (the order stays manual), or keep the recorded assumption. If you keep it, consider not calling `preventDefault` when the output has no listener.

- [ ] **CR-2 | New `P` shortcut missing from the `?` shortcut overview**
    - File: `web/src/app/features/gtd/ui/task-row.ts:75`
    - Category: Quality
    - Problem: The only GTD page-shortcut registration with `PageShortcuts` is the `N` key in `task-detail/task-create-dialog.ts:186`. The new `P` toggle on list rows and in Inbox processing is not registered, so the `?` overview (SPEC.md §9.1, "shortcut overview with `?`") does not list it. The Inbox processing button shows a visible "P" key hint, but the list views have no visible hint.
    - Why it matters: Users can only find the list-view shortcut by reading the documentation. Inbox action letters were not registered before this task either, so this is a small existing gap that the task extends. It is not a criterion failure.
    - Suggested fix: Register a "High prio" section (`P`: set or clear high prio on the focused task) from the list views that wire `togglePrio`, the same way `TaskCreateDialog` registers `N`.

## Review conclusion

No material issues found. The three subtasks fit together and meet the parent acceptance criteria in the scoped code. The two P3 findings are optional consistency improvements. Running `cd web && npm run check` and `sh scripts/check.sh` is left to the parent worker, as instructed.
