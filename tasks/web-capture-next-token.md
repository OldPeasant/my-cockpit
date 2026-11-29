---
title: Web capture: preview the >next token
status: done
owner: dell26/agent-1
deps: [gtd-capture-next-token,web-gtd-add-to-list]
touches: [web/src/app/features/capture,web/src/locale]
prio: 2
lease_until: 
---
## Goal
The web capture dialog shows the new `>next` token of `gtd-capture-next-token` (SPEC.md §4.5, already updated) in its live
preview, so the user sees before saving that the task goes to Next Actions, not the Inbox.

## Acceptance criteria
- [x] With `>next` in the title line the preview (server preview endpoint, as today) shows a "Next" / "Nächste" list chip
      instead of "Inbox" (text, not colour only); the saved task lands in Next Actions and the "Saved" feedback names that list
  - verified (2026-11-29 12:00+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts -> 75 passed, incl. 'shows a Next chip instead of Inbox for a >next token' (preview NEXT -> text chip 'Next', DE target 'Nächste') and 'names Next Actions in the saved feedback' (task list NEXT -> 'Captured to Next Actions: Call plumber'); the server sets the list (gtd-capture-next-token)
  - verified (2026-11-29 12:05+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts at 27329fcba -> 83 passed: preview list NEXT shows text chip 'Next' (DE 'Nächste') instead of Inbox, button 'Save to Next actions', saved task with list NEXT -> notification 'Captured to Next actions: Call plumber'; server sets the list (gtd-capture-next-token); sh scripts/check.sh -> pass
- [x] Wherever the dialog or docs explain the syntax (hint, placeholder, help), `>next` is listed next to `^waiting`
  - verified (2026-11-29 12:00+0100 by dell26/agent-1): grep of web/src, docs, SPEC.md for the syntax explanation: only the capture dialog syntax hint (placeholder has no syntax); hint now lists ^name for waiting and >next for Next Actions, unit test 'lists >next next to ^name in the syntax hint' passes; SPEC §4.5 already lists >next
- [x] New strings are in `messages.xlf` and `messages.de.xlf`; unit tests cover the chip and the saved-to text;
      `cd web && npm run check` passes
  - verified (2026-11-29 12:00+0100 by dell26/agent-1): capture.next, capture.savedNext, capture.savedWaiting and updated capture.syntaxHint in messages.xlf (ng extract-i18n) and messages.de.xlf (1987 units each); cd web && npm run check -> lint ok, 202 test files passed, build ok (only pre-existing budget warnings)
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 0923cd3d2; criteria verified 3/3
