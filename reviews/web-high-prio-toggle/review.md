# Code Review

Date: 2026-12-16

Task: web-high-prio-toggle - Web high prio toggle, P key and hint (review round 2)

Scope: committed changes d832c1044..129bf6b6b (`git diff d832c1044 HEAD -- web`), web/src/app/features/gtd and web/src/locale. Reviewed revision: 129bf6b6b452c5105c6ae066c17d6811d22a1795. Round 2 re-checks the round-1 findings CR-1..CR-3 against the fix commit 4d076fc55 and the test commit 129bf6b6b, and reviews the new code from both.

Requirements:
- tasks/web-high-prio-toggle.md (acceptance criteria 1-3, recorded assumptions)
- SPEC.md §5.2 "High prio" (rules, more-than-3 hint), §5.3 "High prio display" (toggle locations, `P` key)
- api/openapi.yaml (`PATCH /api/v1/tasks/{id}` `highPrio`, dashboard summary `sections=highPrio` total)
- AGENTS.md project notes, existing web conventions (TaskStore optimistic updates, ListPage `run` guard, shell hotkeys)
- reviews/web-high-prio-toggle/fixes.md, reviews/web-high-prio-toggle/tests.md
- Parent instructions for round 2 (including the test-writer's note on the task form hint)

Git range:
- Branch: main
- HEAD: 129bf6b6b452c5105c6ae066c17d6811d22a1795
- Base/start: d832c1044f1ccf9aae4be33a6d1dfffa24fa93d8
- Commits reviewed: 7 (5 from round 1, plus 4d076fc55 fixes and 129bf6b6b tests)

Summary: 0 P0, 0 P1, 0 P2, 1 P3 (open); round-1 findings CR-1, CR-2, CR-3 resolved

## Resolution of round-1 findings

- [x] **CR-1 | No unit tests for the toggle, P key or hint (P1, Tests)** - Resolved.
    - 129bf6b6b adds specs for every part of criterion 3: `HighPrioToggle` (PATCH true/false, refused on Someday/tickler/done, hint at total 3 vs 4 with the exact SPEC sentence, failed count and failed PATCH show nothing, count only after the PATCH), `isHighPrioKey` (inputs, textareas, selects, contenteditable, modifiers, repeat, composition, `defaultPrevented`), `TaskRow` keydown (emits and prevents default; ignored in inputs), the Inbox (row `P` does not start processing, `P` outside a row still does, processing button with `aria-pressed`, `P` on the current item, ignored in text fields and while a prompt is open, 3 vs 4 hint), Waiting/Scheduled, Next and Today wiring, the form (edit and create mode, Someday disables the checkbox, done task), and the draft mapping (`patchFor`/`createRequest`). Assertions are on request bodies, `If-Match` and rendered state, not on internals. The test-writer reports `npm run check` passing (207 files, 5409 tests) and 62/62 changed executable lines covered. `sh scripts/check.sh` was not run by the helpers (Gradle excluded); the parent must run it for criterion 3.
- [x] **CR-2 | Overlapping high prio writes not guarded outside ListPage (P2, Correctness)** - Resolved.
    - `HighPrioToggle` now keeps a signal set of task ids being saved (`web/src/app/features/gtd/ui/high-prio-toggle.ts:46-81`), added before the update and removed in `finally` (so also after a failed PATCH); a second toggle of the same id returns `undefined` without a write, other ids are unaffected. Because the guard lives in the shared service, Next, Today, the Inbox list and processing all get it; ListPage keeps its own `run` guard as well (harmless double guard). `InboxPage.choose` and `InboxPage.run` (`web/src/app/features/gtd/inbox/inbox-page.ts:268`, `:349`) refuse an action on the current item while its flag is saved, which covers action keys, buttons, the prompt confirm and the calendar dialog result. The reverse order (action running, then `P`) was already covered by the `busy` check in `togglePrio`. Regression tests: high-prio-toggle-guards.spec.ts (service), inbox-page.spec.ts "an action while the flag is being saved..." and "a prompt confirmed while...", list-pages.spec.ts "sends one PATCH when P is pressed again...". An action pressed during the save is dropped silently rather than queued; the window is one PATCH round trip and the user can repeat the key, so this is acceptable.
- [x] **CR-3 | Two diverging definitions of "may be high prio" (P3, Quality)** - Resolved in behavior.
    - `highPrioAllowed(draft, task?)` (`web/src/app/features/gtd/task-detail/task-draft.ts:124-130`) now refuses newly flagging a done task, like `canBeHighPrio`, while a done task's existing flag can still be cleared (same as `HighPrioToggle.toggle`, which only checks `canBeHighPrio` when setting). `patchFor` passes its `base`, and the checkbox's `checked`/`disabled` bindings pass `task()`. Form and keyboard paths now agree. The rule is still expressed in two functions (draft vs task shape); that is acceptable given the different inputs. One leftover in the template is reported as CR-4.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-4 | Done unflagged task: checkbox disabled without an explanation**
    - File: `web/src/app/features/gtd/task-detail/task-detail.html:202`, `web/src/app/features/gtd/task-detail/task-detail.html:205`
    - Category: Quality
    - Problem: The CR-3 fix passes `task()` to `highPrioAllowed` only in the `[checked]` and `[disabled]` bindings (lines 200-201). `[attr.aria-describedby]` (line 202) and the `@if (!highPrioAllowed(d))` hint block (line 205) still call `highPrioAllowed(d)` without the task. For a completed task that is not flagged (e.g. opened from the Logbook), the checkbox is disabled, but no hint is rendered and `aria-describedby` is null, so neither sighted nor screen-reader users learn why it cannot be checked. The existing hint text ("Someday and tickler tasks can't be high prio.") would also be wrong for this case, which is presumably why the fixer left it out (fixes.md: "no new i18n unit"). The test "does not offer to newly flag a done task" (task-detail.spec.ts) asserts only `disabled`.
    - Why it matters: A disabled control without any stated reason is a small accessibility and clarity gap. Impact is limited: it only affects done tasks, flagging which SPEC §5.2 excludes anyway ("any open task"), and no data or server contract is affected. Not blocking.
    - Suggested fix: Either add a done-task variant of the hint (a new i18n unit, e.g. "Done tasks can't be high prio.", with a German target) and bind `aria-describedby`/the hint to the same `highPrioAllowed(d, task())` result with the matching text, or hide the high prio row for a done unflagged task. Extend the done-task test to assert the explanation.

## Review conclusion

No material issues found. CR-1, CR-2 and CR-3 from round 1 are resolved at 129bf6b6b452c5105c6ae066c17d6811d22a1795; the only open finding, CR-4, is P3 and does not block completion. The parent still has to run `sh scripts/check.sh` for criterion 3.
