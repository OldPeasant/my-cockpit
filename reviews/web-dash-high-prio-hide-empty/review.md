# Code Review

Date: 2026-12-19

Task: web-dash-high-prio-hide-empty - Web: hide the High prio dashboard widget when empty

Scope: implementation commit 0730476ab on top of base 42832bb96 (`git diff 42832bb9..0730476ab`), production code only. `web/src/app/features/dashboard/dashboard-page.spec.ts` was being updated at the same time by the test-writer, so it is not part of this review (see conclusion).

Requirements:
- tasks/web-dash-high-prio-hide-empty.md (acceptance criteria)
- SPEC.md §8.7 "High prio widget"
- AGENTS.md project notes (i18n, conventions)
- Existing dashboard code (`dashboard-data.ts`, `dashboard-layout.ts`, `dashboard-page.scss`)

Git range:
- Branch: main
- HEAD: 0730476abb526dd8cc51e9a284c5cf97469f23da
- Base/start: 42832bb96397b05adc0c0f9467fedb3989e671d9
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of the acceptance criteria (production code)

- Empty means not rendered: `rendered()` (`dashboard-page.ts:87-94`) leaves `highPrio` out unless its state is `error` or `ready` with at least one item. The template iterates `rendered()` (`dashboard-page.html:86`), so the section, heading and grid cell are never created. The grid is `auto-fill` with no position-dependent rules for `.w-highPrio` (`dashboard-page.scss:97-101`), so no gap is left and the other widgets keep their order. The `@@dashboard.highPrioNone` markup and both xlf units (en, de) are removed, and nothing in `web/src` references them any more.
- Non-empty rendering (list, `slice(0, shown)`, badge, list name, "N more", link to `/tasks/:id`) is the same markup as before, only without the empty branch.
- Loading hides the widget: the `loading` state is filtered out. Error shows the widget with the shared error and retry block.
- Data still loads while the widget is hidden: the effect passes `visible()`, not `rendered()`, to `data.show(...)` (`dashboard-page.ts:98-101`), so High prio keeps loading and keeps its `TASK` change-event subscription.
- The customize panel still iterates `layout.slots()`, which is unchanged, so "High prio" stays listed and keeps its stored position.
- Refresh: `DashboardData.reload` reloads a ready widget quietly (`dashboard-data.ts:158-161`). A widget that has tasks therefore does not flicker out during a refresh. It appears or disappears when the new `ready` value arrives, and the `computed` follows the state signal through `data.state()`.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | "Try again" on a failed High prio widget removes the widget and the focused button while the retry runs**
    - File: `web/src/app/features/dashboard/dashboard-page.ts:91-94` (with `retry` at `:124-126` and `DashboardData.load` at `web/src/app/features/dashboard/dashboard-data.ts:145-149`)
    - Category: Quality
    - Problem: `retry('highPrio')` calls `data.load(id)` without `quietly`, which sets the state to `loading`. `showsHighPrio()` returns false for `loading`, so the whole section, including the "Try again" button that has focus, is removed from the DOM. If the retry fails again, the widget comes back in its error state. Either way, keyboard and screen-reader focus falls back to `<body>`, and the grid reflows twice. Other widgets keep their section while they load, so this happens only for High prio.
    - Why it matters: SPEC §8.7 hides the widget "while loading" so it does not appear before anyone knows whether it has tasks. A user-initiated retry from the error state is a different case. There, the card vanishing and focus being lost is a small accessibility and UX regression, and the task can still be completed without changing this.
    - Suggested fix: While a retry runs after an error, keep the High prio section rendered. For example, remember that the widget failed and keep showing it until the next `ready` result. If that is not wanted, move focus to a stable element after the retry. Record the chosen behavior with `tasks.py assume` if it reads SPEC differently.

## Review conclusion

No material issues found. The production change meets every acceptance criterion, as far as the code shows. CR-1 is an optional polish item.

Not evaluated here: criterion 6 (tests for empty, non-empty, loading and failure, plus `npm run check` and `sh scripts/check.sh` passing). The test-writer was still updating `dashboard-page.spec.ts`, and that file still contained the old "No high-prio tasks" expectation when this review ran. The parent worker must confirm the final spec covers all four states and record the check results as evidence.
