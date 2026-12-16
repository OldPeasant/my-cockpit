# Code Review

Date: 2026-12-16

Task: and-high-prio-badge - Android high prio badge

Scope: implementation commit bf83e4aef on top of base fc42e037e (`git diff fc42e037e..bf83e4aef`); HEAD 451f4bf1e has the same code (differs only in `tasks/and-high-prio-badge.md`)

Requirements:
- tasks/and-high-prio-badge.md acceptance criteria and recorded assumption (badge under the title, "High prio · N days", "today" for day 0, calendar days in the device zone)
- SPEC.md §5.2 "High prio" and §5.3 "High prio display"
- AGENTS.md project notes (conventions, lint, feature folders)

Git range:
- Branch: main
- HEAD: 451f4bf1e2e61e4e981e0d9ac26a63e74948b8b0
- Base/start: fc42e037e8c998d2e890409d7ea9ba06a0304575
- Commits reviewed: 1 (bf83e4aef8edf7157b04fa75799602baa6b937d7)

Summary: 0 P0, 0 P1, 0 P2, 2 P3

Review method: code read only (Gradle was not run, at the parent's request, because the test-writer builds in parallel).

Verified by reading:
- `HighPrioBadge` renders icon plus text "High prio · N days" / "Hohe Priorität · N Tage" in error color with bold text, so it is not color only; it renders nothing when `highPrioSince` is null (`GtdTask.highPrio` is derived from `highPrioSince`, so `TaskHeadline` and `HighPrioBadge` agree).
- Coverage of views: Next and Today use `TaskRow` (TaskListUi.kt:169); Waiting, Scheduled, Tickler, Someday and project detail use `LiveTaskRow` (ListUi.kt:198); the Inbox list row (InboxScreen.kt:351), Inbox processing current item (InboxScreen.kt:421) and task detail (TaskDetailScreen.kt:447) call the badge directly. Every view named in criterion 1 is covered; project detail keeps its manual order (only the badge is added), matching SPEC §5.3.
- `highPrioAgeDays` computes calendar days between the flag date in the device zone and today, clamped at 0, matching the recorded assumption.
- English and German strings exist with `one`/`other` plurals and a format string for the separator (criterion 2).
- `Icons.Outlined.PriorityHigh` comes from material-icons-extended, which is already a declared dependency; all new `LocalDate` uses have imports.
- No secrets, logging or data exposure changes.

Note on criterion 3: the implementation commit contains no tests for `HighPrioBadge`, `TaskHeadline` or `highPrioAgeDays` (none found under `android/app/src/test`). The parent stated the test-writer is adding them in parallel; the parent must confirm those tests (shown/hidden, label, age including the "today" and singular cases, German) and the Gradle/check runs before recording criterion 3. This is not listed as a finding because test authoring is assigned to the test-writer in this workflow.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Inbox ignores the view model's clock-based date for the badge age**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt:351` (also line 421)
    - Category: Quality
    - Problem: `InboxRow` and `CurrentItem` pass `LocalDate.now()` to the badge, while `InboxUiState.today` (computed from the injected `Clock`, InboxViewModel.kt:437) is already available in the screen and is used elsewhere in the same file (lines 619, 625). Waiting, Scheduled, Tickler, Next and Today pass `state.today`.
    - Why it matters: the Inbox badge age cannot be driven by the test clock like the other lists, and the screen mixes two sources for "today".
    - Suggested fix: pass `state.today` into `InboxRow` and `CurrentItem` and use it for `TaskHeadline` / `HighPrioBadge`.

- [ ] **CR-2 | Spacer sized via padding instead of width**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/next/HighPrioBadge.kt:74`
    - Category: Quality
    - Problem: `Spacer(Modifier.padding(start = 4.dp))` relies on padding to give an empty spacer its size.
    - Why it matters: it works, but `Modifier.width(4.dp)` states the intent directly and is the usual Compose idiom.
    - Suggested fix: use `Spacer(Modifier.width(4.dp))`.

## Review conclusion

No material issues found. The two P3 items are optional cleanups; criterion 3 depends on the test-writer's tests and the parent's Gradle and `scripts/check.sh` runs.
