# Code Review

Date: 2026-12-16

Task: and-high-prio-sort - Android high prio data, cache and list order

Scope: git diff c52dd8242..f06eccf20 (android only; one commit, "android: highPrioSince in GTD model/cache (v4), high-prio-first sorting in task lists")

Requirements:
- tasks/and-high-prio-sort.md acceptance criteria
- SPEC.md §5.2 (high prio rules), §5.3 (high prio display and list order)
- AGENTS.md project notes (conventions)

Git range:
- Branch: main
- HEAD: f06eccf2000da60252e6178a77bc8a8a71d5e899
- Base/start: c52dd8242a5c143b47d5a433e35091a34ab98385
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 1 P3

Review method: code reading only (Gradle was not run, per parent instruction, because another agent is building in the same clone). Tests are written in parallel by the test-writer, so test coverage is not assessed here.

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
    - Problem: `byWaitingSince`, `byScheduledDate` and `byTicklerDate` now put high-prio tasks first via `highPrioFirst(...)`, but their KDocs still say e.g. "Waiting For order: longest waiting first, by `waitingSince` ...". `newTodayFirst` had its KDoc updated in the same commit; these three were not.
    - Why it matters: the documented order is the contract other code and tests read; a reader would expect a high-prio task with a recent `waitingSince` further down.
    - Suggested fix: prefix each KDoc with "high-prio tasks first (oldest flag first, SPEC.md §5.3), then ...".

## Verified (no finding)

- Model: `GtdTask.highPrioSince: Instant?` with derived `highPrio`; default `null` keeps all existing constructors compiling (e.g. `calendar/agenda/TaskOverlay.kt`, which is not a task list view).
- Mapping: `TaskResponse.toEntity` stores `highPrioSince?.toInstant()?.toString()`; `CachedTaskEntity.toDomain` parses it back with `Instant::parse` (round-trips, since the stored form is `Instant.toString()`); the live-list mapper `TaskLists.kt` `toTask()` maps it too.
- Cache: `CachedTaskEntity.highPrioSince` nullable column, `@Database(version = 4)`, exported schema `4.json` contains the column; `GtdDataModule` builds the DB with `fallbackToDestructiveMigration(dropAllTables = true)`, which matches the cache's existing policy and the criterion's allowed option.
- Sort: `highPrioFirst` is a stable `sortedWith(compareBy(nullsLast()) { highPrioSince })`, so high-prio tasks come first by oldest flag, and everything else keeps the prior order (ties among equal timestamps also keep prior order).
- Applied per view: Next (`newTodayFirst` applies new-today first, then high prio on top, after the filter at `NextViewModel.kt:224`, so filters still apply), Today (within each section), Inbox (processing queue, after busy/completed filtering), Waiting/Scheduled/Tickler (wrapping their existing orders). Project detail (`TaskLists.kt:123`, `sortedBy { position }`) is untouched, so manual order stays. Someday has no ordering change, which matches SPEC.md (Someday clears the flag and is not in the §5.3 list).
- Offline: Next, Today and Inbox read the Room cache, so the same `highPrioFirst` order applies to cached data.
- Writes: the generated `TaskPatchRequest` has an optional `highPrio`; nothing in the diff sends it, so existing edits cannot clear the flag by omission.
- Interpretation note (not a defect): in Today, high-prio tasks are sorted first inside each section (Overdue, Due, Scheduled) rather than lifted out of the sections. This keeps the section structure and satisfies "high-prio first" per visible list; the parent may record it as an assumption if desired.

## Review conclusion

No material issues found.
