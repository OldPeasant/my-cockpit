# Code Review

Date: 2026-12-02

Task: review-next-all - Weekly review: show all Next actions (stale ones first)

Scope: committed task changes `git diff 135fe6b99..9a5d50263` (base 135fe6b99, task commits ed140521b..9a5d50263). After a rebase the same commits are 46e58f30a..405ce804e on the current branch; `git diff 9a5d50263 405ce804e` differs only in `tasks/review-next-all.md`, so the reviewed code is identical to HEAD.

Requirements:
- tasks/review-next-all.md (acceptance criteria and the recorded assumption that the step 6 endpoint is renamed to GET /weekly-reviews/steps/next-actions, operation getReviewNextActions, items `{task, stale}`)
- SPEC.md §8.6 (weekly review steps)
- docs/ARCHITECTURE.md and AGENTS.md project notes (module boundaries, generated API client, i18n, Android strings)

Git range:
- Branch: main
- HEAD: 405ce804ebbc8d005b480ad820eabca43e94d266 (code identical to 9a5d50263)
- Base/start: 135fe6b99e55a527af2a83871e5bef236011adba
- Commits reviewed: 4 (server, web, Android, Android tests)
- Uncommitted changes: one modified test file (`server/src/test/kotlin/ch/sonensei/cockpit/review/WeeklyReviewEdgeCaseTests.kt`), not part of the committed scope and not reviewed

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Verification notes

- SPEC.md §8.6 step 6 now reads "all open Next actions, stale ones (> 30 days unchanged) first and marked - done / keep / someday / delete", matching criterion 1.
- Server: `ReviewDataService.nextActions` partitions every open Next task (the shared `allTasks` helper, which already leaves out tickler tasks and pages through all results) into stale (`updatedAt` before now minus the threshold) and fresh. Stale ones are sorted by `updatedAt` then id; fresh ones keep the list order of the service. Each item carries the `stale` flag. The controller keeps the 1..3650 validation and returns `ReviewNextActionListResponse`; the 200 response is declared as `application/json` only. Tests in `WeeklyReviewWebTests` and `WeeklyReviewEdgeCaseTests` cover ordering, the flag, the exact-30-days boundary (not stale), the tickler/dropped exclusions, paging, and bad parameters.
- `api/openapi.yaml` and the web generated client (`get-review-next-actions.ts`, two new models, index/functions/models exports) are consistent with the server DTOs. No references to the old endpoint, operation id, `staleNext` state or the removed `review_last_changed` string remain in source, e2e or Android code.
- Web: `next-actions-step.ts` flattens `{task, stale}` into `TaskResponse & { stale }` (no field collision), shows a "Stale" flag (existing `.flag` style, danger colour) plus "unchanged since" date for stale items only, adds Done that calls `completeTask` with `If-Match`, and uses the shared `StepList.decide` for busy/failure handling. Empty text is "No next actions.". German targets exist in `messages.de.xlf` for every new or changed unit (`review.next.staleFlag`, `review.next.unchangedSince`, `review.next.done`, `review.next.completed`, `review.next.empty`), and their sources match the extracted `messages.xlf`. Component tests cover loading, stale marking, Done success with If-Match and Done failure. The remaining `messages.xlf` changes are location/order updates of existing mail units from re-extraction; no untranslated units of other tasks were added to `messages.de.xlf`.
- Web e2e (`web/e2e/review/review.spec.ts`) only clicks through step 6 and does not rely on the changed texts.
- Android: `ReviewActions.nextActions` calls `getReviewNextActions(30)` and keeps the flag and server order; `ReviewViewModel.completeNextAction` reuses `actions.complete` through the shared `decide` path (busy state, conflict and failure handling as for the other choices); `NextActionsStep` adds the Done choice and shows "Stale · unchanged since" in the error colour for stale items only. New strings exist in both `values/` and `values-de/`. Unit and Compose tests cover the mapping, the order and flag, the stale marking, the four choices, Done completing and removing the item, and the new empty text.
- `npm --prefix web run lint` -> "All files pass linting." Gradle was not run, as instructed by the parent agent.

## Review conclusion

No material issues found.
