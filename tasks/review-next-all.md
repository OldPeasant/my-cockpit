---
title: Weekly review: show all Next actions (stale ones first)
status: done
owner: dell26/agent-1
deps: []
touches: [SPEC.md,server/src/main/kotlin/ch/sonensei/cockpit/review,server/src/test/kotlin/ch/sonensei/cockpit/review,api/openapi.yaml,web/src/app/api/generated,web/src/app/features/review,web/src/locale,android/app/src/main/java/ch/sonensei/cockpit/review,android/app/src/test/java/ch/sonensei/cockpit/review,android/app/src/main/res/values/strings_review.xml,android/app/src/main/res/values-de/strings_review.xml]
prio: 2
lease_until: 
---
## Goal
The owner wants the weekly review to follow GTD's "Review action lists": step 6 (Next Actions) should show
**every** open next action, not only the ones unchanged for more than 30 days. The point of the step is a quick look
over the whole list: tick off what is done, drop or defer what is no longer relevant, and spot follow-up steps.
Stale ones (> 30 days unchanged) should still stand out, so the old benefit is kept.

Today: `ReviewDataService.staleNextActions` + `GET /api/v1/review/steps/stale-next-actions` (operation
`getReviewStaleNextActions`), used by `web/src/app/features/review/steps/next-actions-step.ts` and Android
`review/ReviewViewModel.kt` / `ReviewActionSteps.kt`. Choices per item today: Keep / Someday / Delete.

Out of scope: any other review step (no mind sweep, no "get creative" capture, no checklists step).

## Acceptance criteria
- [x] SPEC.md §8.6 step 6 says: all open Next actions, stale ones (> 30 days unchanged) first and marked, choices
  done / keep / someday / delete
  - verified (2026-12-02 07:14+0100 by dell26/agent-1): grep -n 'Next Actions' SPEC.md -> §8.6 step 6: 'all open Next actions, stale ones (> 30 days unchanged) first and marked — done / keep / someday / delete'
- [x] Server: the review returns every open Next action (not in a tickler, as today), stale ones first (least recently
  changed first), then the others in list order, each with a `stale` flag; `api/openapi.yaml` and the web client are
  regenerated. Server tests cover the ordering, the flag and the 30-day boundary
  - verified (2026-12-02 07:36+0100 by dell26/agent-1): cd server && UPDATE_OPENAPI=1 ./gradlew test --tests '*OpenApiContractTest' --tests 'ch.sonensei.cockpit.review.*' -> all passed (test-writer rerun: 84 review tests passed), covering order (stale by updatedAt/id, then list order), stale flag, 30-day boundary (exactly 30 d not stale, +1 s stale); api/openapi.yaml + npm run api:gen regenerated, api:check clean
- [x] Web: step 6 lists all next actions, marks stale ones visibly (e.g. "unchanged since <date>"), and offers
  Done (completes the task) besides Keep / Someday / Delete; the empty text reads "No next actions."; new strings in
  English and German (`messages.de.xlf`); component tests cover it
  - verified (2026-12-02 07:36+0100 by dell26/agent-1): npm --prefix web run test:ci -- --include src/app/features/review --include src/locale -> 124 passed (after round-2 tests: review 114 + step-lists/inbox 129 passed); step-lists.spec covers all items listed, stale .flag + 'unchanged since Aug 14, 2026', Done -> completeTask with If-Match, empty 'No next actions.'; messages.de.xlf has staleFlag/unchangedSince/done/completed/empty
- [x] Android: the same as web in the review wizard's Next Actions step; new strings in `res/values/` and
  `res/values-de/`; unit/Compose tests cover it
  - verified (2026-12-02 07:36+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*' -> 196 passed; ReviewActionsTest (stale flag/order mapping), ReviewDecisionsViewModelTest (completeNextAction, failures, 412), ReviewActionStepsTest Compose (stale row 'Stale · unchanged since', Done/Keep/Someday/Delete, German strings, en/de key parity)
- [x] `sh scripts/check.sh` passes
  - verified (2026-12-02 07:45+0100 by dell26/agent-1): sh scripts/check.sh at 9f5895856 (server check, web lint+tests+build, android ktlint+unit tests+lint) -> all checks passed, exit 0
- ASSUMPTION (2026-12-02 07:10+0100 by dell26/agent-1): Step 6 endpoint renamed to GET /review/steps/next-actions (operation getReviewNextActions, replaces getReviewStaleNextActions); items are {task, stale}; olderThanDays kept as the stale threshold
- done by dell26/agent-1: `sh scripts/check.sh` passed in 85s on e40d6812b; criteria verified 5/5
