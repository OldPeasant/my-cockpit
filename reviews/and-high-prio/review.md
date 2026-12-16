# Code Review

Date: 2026-12-17

Task: and-high-prio - Android: high prio badge, toggle, sorting and hint (integration parent of and-high-prio-sort, and-high-prio-badge, and-high-prio-toggle, and-high-prio-capture)

Scope: `git diff 538f71f8d2aa42a3e290d27adc733af3bfa84fe2..HEAD -- android`, reviewed end to end as one combined change against the parent task's acceptance criteria. The four subtasks have their own reviews in `reviews/and-high-prio-*/`; this review focuses on consistency between them and on gaps none of them owned.

Requirements:
- `tasks/and-high-prio.md` acceptance criteria
- SPEC.md §4.5 (`!!` capture token), §5.1 glossary "High prio", §5.2 "High prio", §5.3 "High prio display"
- AGENTS.md project notes (conventions, Room cache, strings)
- Web implementation (`web/src/app/features/gtd/ui/task-row.html`, `high-prio-badge.ts`, `web/src/locale/messages.de.xlf`), since the task goal says "matching the web"
- Recorded assumptions of and-high-prio-sort, -badge, -toggle (`python tasks.py assumptions`)

Git range:
- Branch: main
- HEAD: a647cc13b49c01c3e3c4c5a37471468cd5893a02
- Base/start: 538f71f8d2aa42a3e290d27adc733af3bfa84fe2
- Commits reviewed: all commits in the range touching `android/` (the subtask implementation, test and fix commits); the `android/gradle.properties` daemon idle timeout line in the range belongs to build-memory-defaults and is out of scope

What was run (static review only; Gradle was not run on request of the parent, because another helper runs the Android build):
- `git diff --stat` and the full diff of `android/app/src/main` for the range
- `grep` over `android/app/src/main` for every caller of `highPrioFirst`, `newTodayFirst`, `byWaitingSince`, `byScheduledDate`, `byTicklerDate`, `TaskHeadline`, `HighPrioBadge`, `LiveTaskRow`, `TaskRow`, `ListItem(`, every `GtdTask(` / `CachedTaskEntity(` constructor and `toTask()` / `toDomain()` mapper, and `fallbackToDestructiveMigration`
- Read of `GtdCacheDatabase.kt`, `GtdDataModule.kt`, the exported schema `app/schemas/ch.sonensei.cockpit.gtd.data.GtdCacheDatabase/4.json`, `ListViewModels.kt`, `NextViewModel.kt`, `NextScreen.kt`, `TodayViewModel.kt`, `TodayScreen.kt`, `InboxViewModel.kt`, `InboxScreen.kt`, `InboxActions.kt`, `InboxRepository.kt`, `TaskDetailScreen.kt`, `TaskDetailViewModel.kt`, `ProjectsViewModel.kt`, `ProjectTaskList.kt`, `LogbookScreen.kt`, `TaskLists.kt`, `CaptureSyntax.kt`, `CaptureSheet.kt`, both `strings_high_prio.xml`
- Comparison of `CaptureSyntax` with the server's `gtd/domain/CaptureParser.kt` for the `!!` rule
- Comparison with the web badge, Logbook page and German translations
- Listing of the new test classes and their test names

## Acceptance criteria check

1. Toggle in task detail / create and Inbox processing: present (`TaskDetailScreen.kt` `HighPrioSwitch`, `InboxScreen.kt` High prio chip). Someday and tickler disable or drop the flag consistently in both places (`TaskDraft.highPrioAllowed`, `InboxAction.keepsHighPrio`), matching SPEC §5.2 and the server's 400 rule. Met.
2. Badge with icon plus text and age: `TaskHeadline` / `HighPrioBadge` is used by `TaskRow` (Next, Today), `LiveTaskRow` (Waiting, Scheduled, Tickler, Someday, project detail), the Inbox list row, the Inbox processing card and the task detail. Text plus icon, not color only; the content description carries the full text. Met for the views SPEC §5.3 enumerates; see CR-1 for the Logbook.
3. Sorting: `highPrioFirst` (stable, oldest `highPrioSince` first, nulls last) is applied in Inbox (list and processing queue, same `queue`), Next (after "New today", after the filter), Today (per section, recorded assumption), Waiting, Scheduled and Tickler (after their own date order). Filters are applied before sorting in Next (`newTodayFirst(open.filter { ... })`), so a filtered-out high-prio task stays hidden. Project detail keeps the server order and only gets the badge. Met.
4. More-than-3 hint as non-blocking snackbar: Inbox (`HighPrioHintEffect`) and task detail edit/create (`DetailMessage.HighPrioHint`); the count is best effort and a failed count shows no hint; the create form is read-only while the hint shows and Back closes at once. Met; see CR-3 for a consistency detail.
5. Room cache stores `highPrioSince`: `CachedTaskEntity.highPrioSince`, version 4, schema 4.json exported with the column, `fallbackToDestructiveMigration(dropAllTables = true)` is the existing policy of this read cache (`GtdDataModule.kt:38`). Next, Today and Inbox read from the cache and sort in the view models, so cached lists sort identically offline. Waiting, Scheduled, Tickler are live lists without a cache (unchanged design). Met.
6. `CaptureSyntax` recognises `!!`: standalone token only, identical rule to the server parser (`sigil == "!" && token == "!"`), preview chip uses the shared "High prio" string. Met.
7. Tests and checks: new unit/Robolectric tests cover sorting (all six views plus cache), badge (each view, German), toggle (detail, create, Inbox), hint (Inbox, detail, counter) and `!!`. The Gradle and `scripts/check.sh` runs are the parent's to record; not run here by instruction.

Summary: 0 P0, 0 P1, 1 P2, 2 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | Logbook rows do not show the high-prio badge**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/lists/LogbookScreen.kt:212`
    - Category: Correctness
    - Problem: The Logbook row renders `headlineContent = { Text(task.title, ...) }` without `TaskHeadline`, although its tasks carry `highPrioSince` (`LogbookRepository` maps through `TaskResponse.toTask()`, which now sets it). Every other Android task list goes through `TaskHeadline`. The web Logbook uses the shared `app-task-row`, which shows the badge for completed high-prio tasks.
    - Why it matters: SPEC.md §5.2 says completing a task keeps the flag and "Logbook shows it"; the parent criterion asks for the badge "in every task list", and the task goal is to match the web. As it stands, Android is the only client where a completed high-prio task looks unflagged.
    - Suggested fix: Wrap the Logbook headline in `TaskHeadline(task, today) { Text(...) }` (as in `LiveTaskRow`) and add a case to `HighPrioBadgeScreensTest`. If the intent is to deliberately hide it on completed tasks, record that as an assumption instead, since it diverges from SPEC §5.2 and the web.

## P3 Low

- [ ] **CR-2 | German age for day 0 differs from the web**
    - File: `android/app/src/main/res/values-de/strings_high_prio.xml:6`
    - Category: Quality
    - Problem: Android renders "Hohe Priorität · heute"; the web translation of the same badge is "Hohe Priorität · seit heute" (`web/src/locale/messages.de.xlf`, `gtd.highPrio.today`). The other forms ("1 Tag", "12 Tage") match.
    - Why it matters: The task asks for Android to match the web; the same badge reads differently between clients, and "seit heute" is the more natural German for an age.
    - Suggested fix: Change the German `tasks_high_prio_today` to "seit heute" (and adjust the German badge test expectation).

- [ ] **CR-3 | The more-than-3 hint uses different snackbar behaviour in Inbox and task detail**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt:1306`
    - Category: Quality
    - Problem: In the Inbox the hint is shown with `SnackbarDuration.Long` and a dismiss action (`InboxScreen.kt` `HighPrioHintEffect`); in the task detail and create form the same two-sentence hint falls into the generic `else` branch of `MessageEffect` with `SnackbarDuration.Short` and no dismiss action.
    - Why it matters: The same message behaves differently between the two places that raise it, and a short duration is tight for a two-sentence question (it also determines how long the create form waits before it closes).
    - Suggested fix: Give `DetailMessage.HighPrioHint` its own branch with the same duration and dismiss action as the Inbox, or document why the detail uses a shorter one.

## Review conclusion

Material issues found; fix before completing the task. No P0 or P1 findings: the subtasks fit together (one sort helper, one badge composable, one counter, consistent Someday/tickler handling, Room v4 under the existing destructive-fallback policy, `!!` identical to the server). CR-1 is a medium gap against SPEC §5.2 and the "every task list" criterion that should be fixed or explicitly recorded as an assumption before `done`; CR-2 and CR-3 are small consistency fixes.
