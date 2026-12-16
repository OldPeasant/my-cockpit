# Code Review

Date: 2026-12-16

Task: and-high-prio-sort - Android high prio data, cache and list order

Scope: git diff c52dd8242..8d51dc679 (android only). Production code from commit 885d88b87 ("android: highPrioSince in GTD model/cache (v4), high-prio-first sorting in task lists"; the same code change as the earlier reviewed f06eccf20, `git diff f06eccf20 885d88b87` differs only in `tasks/and-high-prio-sort.md`) plus the test-only commit 8d51dc679 (six new `HighPrio*Test.kt` files and the helper reports).

Requirements:
- tasks/and-high-prio-sort.md acceptance criteria and recorded assumption (Today: high prio first within each section)
- SPEC.md §5.2 (high prio rules), §5.3 (high prio display and list order)
- AGENTS.md project notes (conventions)

Git range:
- Branch: main
- HEAD: 8d51dc679dfdfe8c6e7fe4603851aef49f54cda1
- Base/start: c52dd8242a5c143b47d5a433e35091a34ab98385
- Commits reviewed: 3 (170eeb1d6 board-only, 885d88b87 production, 8d51dc679 tests and reports)

Summary: 0 P0, 0 P1, 0 P2, 2 P3

Review method: code reading only. Gradle was not run, per parent instruction (the parent is running it in this clone), so test pass/fail results are taken from the parent's and test-writer's runs, not observed here. Expected orders in every new test were checked by hand against the production code.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Order KDocs of Waiting/Scheduled/Tickler no longer describe the actual order**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/lists/ListViewModels.kt:218`, `:238`, `:264` (also the class KDoc at `:153`)
    - Category: Quality
    - Problem: `byWaitingSince`, `byScheduledDate` and `byTicklerDate` now put high-prio tasks first via `highPrioFirst(...)`, but their KDocs still say e.g. "Waiting For order: longest waiting first, by `waitingSince` ...". `newTodayFirst` had its KDoc updated in the same change; these three were not. Still present at HEAD 8d51dc679.
    - Why it matters: the documented order is the contract other code and tests read; a reader would expect a high-prio task with a recent `waitingSince` further down.
    - Suggested fix: prefix each KDoc with "high-prio tasks first (oldest flag first, SPEC.md §5.3), then ...".

- [ ] **CR-2 | No regression test that project detail keeps manual order with high-prio tasks**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/lists/TaskLists.kt:123` (no corresponding test in the new test files)
    - Category: Tests
    - Problem: criterion 1 says "Project detail keeps its manual order". The new tests cover every sorted view but not this negative case; `reviews/and-high-prio-sort/tests.md` line 40 confirms it was only checked by inspection. The code path (`observeProject` -> `sortedBy { it.position }`) is untouched, so there is no current defect.
    - Why it matters: a later change that applies `highPrioFirst` generically (e.g. in `LiveTaskListViewModel` or `liveLoad`) would silently reorder project detail and no test would catch it.
    - Suggested fix: add a small test (projects package or `TaskLists` repository test) that loads a project with a high-prio task at a later position and asserts the result stays in `position` order.

## Verified (no finding)

Production code (unchanged since the earlier review):
- Model: `GtdTask.highPrioSince: Instant?` with derived `highPrio`; default `null` keeps existing constructors compiling.
- Mapping: `TaskResponse.toEntity` stores `highPrioSince?.toInstant()?.toString()`; `CachedTaskEntity.toDomain` parses it with `Instant::parse`; the live-list mapper `toTask()` maps it too.
- Cache: nullable `highPrioSince` column, `@Database(version = 4)`, exported schema `4.json`, destructive fallback matching the cache's existing policy.
- Sort: `highPrioFirst` is a stable `sortedWith(compareBy(nullsLast()) { highPrioSince })`; applied in Next (after filters), Today (per section, per the recorded assumption), Inbox queue (after busy/completed filtering), Waiting/Scheduled/Tickler. Project detail untouched; Someday unchanged (SPEC clears the flag there).

New tests (8d51dc679):
- `HighPrioTest`: covers the derived flag, oldest-flag-first with stable rest, ties and no-high-prio lists, `newTodayFirst` (high prio, then new today, then rest: expected `4,3,2,5,1,6` is correct), and the Waiting/Scheduled/Tickler order functions (expected `4,2,3,1`, `2,3,1`, `2,1,3` are correct, including a high-prio task without `waitingSince`). Mapping tests check an offset `+01:00` time normalises to the same instant in the cache row and domain, null round trip, and that the live mapper and cache mapper agree. The threshold-constant test is trivial but harmless.
- `HighPrioCacheTest` (Robolectric, MockWebServer + real Room via `GtdHarness`): refreshes NEXT, reads the stored rows directly through the DAO, asserts they equal the online list, that `highPrioSince` round-trips (including a `+02:00` input), and that `newTodayFirst` over the offline rows gives high prio (oldest first), then new today, then the rest. This directly evidences criterion 2.
- `NextViewModelHighPrioTest`: VM-level order (`stamps, tax, water, call`) and that a context filter still hides a high-prio task of another context, so "filters still apply" is asserted.
- `TodayViewModelHighPrioTest`: high prio first inside Overdue and Scheduled sections, tasks keep their sections; matches the recorded assumption.
- `InboxViewModelHighPrioTest`: queue order and that the current item is the oldest-flag task.
- `HighPrioListViewModelsTest`: Waiting, Scheduled and Tickler through their view models with mocked `TaskListsRepository`.
- Flakiness: every view-model test injects `Clock.fixed(..., ZoneOffset.UTC)` and all dates and instants are literals; `LocalDate.now(clock)` in the VMs therefore never reads the system clock or zone. `HighPrioCacheTest` passes a fixed `today` to `newTodayFirst` and compares instants, not local times, so host timezone and midnight runs do not affect the results. Coroutine tests use `UnconfinedTestDispatcher` with `setMain`/`resetMain` in `@Before`/`@After`, consistent with existing tests. No sleeps or real-time waits.
- Test data is fictitious; no secrets or personal data.

## Review conclusion

No material issues found.
