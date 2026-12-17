# Code Review

Date: 2026-12-17

Task: and-high-prio-dash-review - Android: High prio dashboard widget and weekly review block

Scope: round 2 re-review of the final code, `git diff 6e1089286..adfe385b1 -- android docs` (launcher `screen=highPrio`, dashboard High prio widget, weekly review step 6 High prio block). It includes the test-writer commit 72ec74ad1 and the fixer commit adfe385b1. Reviewed by reading only; Gradle was not run, as instructed, because the test-writer runs it in parallel.

Requirements:
- tasks/and-high-prio-dash-review.md (acceptance criteria and recorded assumptions)
- SPEC.md §8.6 (step 6), §8.7 (High prio widget), §5.2/§5.3 (high prio rules and display)
- AGENTS.md project notes, docs/LAUNCHER.md
- Web reference: web/src/app/features/review/steps/high-prio-block.ts, web/src/app/features/dashboard
- Server contract: TaskController PATCH /tasks/{id} (PatchBodies.kt not-null fields), api/openapi.yaml getDashboardSummary
- Round 1 report (findings CR-1 to CR-5) and reviews/and-high-prio-dash-review/fixes.md

Git range:
- Branch: main
- HEAD: adfe385b139fb67f776f9d09863214caa4b3bb70
- Base/start: 6e1089286a52fde0bdb32ae4116852066de6f62f
- Commits reviewed: 7 (29889be20, 7874598c8, 190d547d6, 98fd50b7f, 0674f4f12, 72ec74ad1, adfe385b1). No uncommitted changes apart from this report.

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Status of the round 1 findings

- CR-1 (Unflag sent every TaskPatchRequest field as null): fixed. `ReviewActions.unflag` (`ReviewActions.kt:94-98`) now sends `JsonObject(mapOf("highPrio" to JsonPrimitive(false)))` through the existing Hilt-provided `InboxTaskPatchApi`, with the task's version as `If-Match`. This is the same hand-built-body approach used by `InboxRepository` and other repositories (`CalendarRepository`, `BookmarksRepository`). `ReviewHighPrioActionsTest` captures the body and asserts `{"highPrio":false}` and `If-Match "4"`, and `confirmVerified(taskPatch, tasks)` shows that the generated `TasksApi` is no longer called. The 412/404/500/IOException mapping is also tested. Both `ReviewActions(...)` construction sites (two tests) were updated, and Hilt resolves the new parameter through `InboxModule`.
- CR-2 (no tests for the step 6 block): resolved by 72ec74ad1.
    - `ReviewHighPrioViewModelTest` covers the following:
        - the joint load, including loading, a failed first load and a failed reload;
        - keep (no server call);
        - unflag, including that a later list "done" sends the new version 5;
        - unflag of a task that isn't a next action;
        - done in the block removing the task from both parts;
        - failed or offline results keeping the task and freeing busy;
        - a 404/409/412 reload that keeps kept tasks out;
        - a reload filtering tasks decided while it ran;
        - list done, someday or delete removing the task from the block, and list keep not removing it;
        - the busy guard against double taps and competing choices;
        - a decision finishing after a step change not being announced;
        - kept tasks returning when step 6 is shown again.
    - `ReviewHighPrioBlockTest` covers the Compose rendering: headings, row, badge age, buttons, busy state, the empty text, hidden while loading or after a failed first load, kept after a failed reload, the wizard integration and German strings.
    - `ReviewHighPrioActionsTest` covers the `nextActionsStep()` mapping, including a missing `highPrio` field and items without `highPrioSince`.
- CR-3 (DashboardRepository High prio loading untested): resolved. The new `DashboardRepositoryTest` cases cover the following:
    - the exact request (`/api/v1/dashboard/summary?limit=50&sections=highPrio`, a single call);
    - the order, list and `highPrioSince` mapping (an offset time normalized to UTC);
    - the empty list;
    - dropping an item without a flag time while keeping `total`;
    - `available=false` and a missing section mapped to Offline;
    - 400 mapped to Failed and 502 mapped to Offline;
    - a malformed answer mapped to Failed.

  `DashboardHighPrioCardTest` adds the tap target, the "more" hint and German labels.
- CR-4 (`nextActions()` production-dead): fixed. The method is removed, its KDoc is merged into `nextActionsStep()`, the remaining callers use `nextActionsStep()`, and no references remain in `android/app/src`.
- CR-5 (nested update in `unflagHighPrio`): fixed. A private `StepData<List<ReviewTask>>.replace(id, transform)` helper sits next to the existing `StepData.map`, and the success branch (`ReviewViewModel.kt:465-469`) is now one readable update with the same behavior.

## Review conclusion

No material issues found.

Notes checked and not raised as findings:
- The review module reuses `gtd.inbox.InboxTaskPatchApi`. It already depends on `gtd.inbox` (`InboxRoute`), and reusing the interface avoids a duplicate PATCH interface, so this is acceptable.
- The unflag body test checks the captured `JsonObject` rather than the bytes on the wire. The Retrofit kotlinx converter already serializes this interface for the Inbox flows, so this is enough.
- Every acceptance criterion's Gradle and `scripts/check.sh` results must come from the parent worker's or test-writer's actual runs. This review didn't execute them.
