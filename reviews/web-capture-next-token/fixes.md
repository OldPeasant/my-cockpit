# Fix Report

Date: 2026-11-29

Task: web-capture-next-token - Web capture: preview the >next token

Scope: current task, findings CR-1, CR-2 and CR-3 of `reviews/web-capture-next-token/review.md`

## Fixed findings

### CR-1 — Primary button still says "Save to Inbox" while the preview shows the Next chip

Files changed:
- `web/src/app/features/capture/capture-dialog.html`
- `web/src/app/features/capture/capture-dialog.ts`
- `web/src/app/features/capture/capture-dialog.spec.ts`
- `web/src/locale/messages.xlf`
- `web/src/locale/messages.de.xlf`

Problem:
With `>next` (or `^name`) in the text the preview named Next (or Waiting), but the primary button kept the static label "Save to Inbox", and two doc comments said Enter saves to the Inbox.

Fix:
The button label now follows the current preview list: NEXT gives "Save to Next actions" (new unit `capture.saveNext`, de "In Nächste Aktionen speichern"), WAITING gives "Save to Waiting for" (new unit `capture.saveWaiting`, de "In „Warten auf“ speichern"). Anything else, including a pending or failed preview, keeps `capture.save` ("Save to Inbox"). Read later is unchanged and still takes precedence. The class doc comment and the `submit` doc comment now say the task goes to the Inbox unless the capture syntax picks another list. Spec checks added: the button label with a NEXT preview, with a WAITING preview, after `>next` is removed (back to Inbox), and a new test that the label stays "Save to Inbox" while the preview is pending or failed.

Validation:
- `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (from web/) — Pass (83 tests)

### CR-2 — List name capitalisation differs from the rest of the app

Files changed:
- `web/src/app/features/capture/capture-dialog.ts`
- `web/src/app/features/capture/capture-dialog.html`
- `web/src/app/features/capture/capture-dialog.spec.ts`
- `web/src/locale/messages.xlf`
- `web/src/locale/messages.de.xlf`

Problem:
The new English strings said "Next Actions"; the GTD navigation and list headings use "Next actions".

Fix:
`capture.savedNext` is now "Captured to Next actions: {title}" and the syntax hint ends "for Next actions."; both XLF sources were updated (German targets unchanged). The spec expectations now use the new text, and the hint test also checks "for Next actions.".

Validation:
- `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (from web/) — Pass

### CR-3 — German saved text for Waiting for reads awkwardly

Files changed:
- `web/src/locale/messages.de.xlf`

Problem:
The German target of `capture.savedWaiting` used the list name unquoted ("In Warten auf erfasst: ..."), unlike the German hint.

Fix:
Target is now „In „Warten auf“ erfasst: {title}“ (same quotes as the hint and the new button label).

Validation:
- Python comparison of all trans-unit ids and source texts in messages.xlf vs messages.de.xlf — no difference, 1989 units each

## Not fixed

None.

## Validation summary

Focused tests:
- `npm --prefix web run i18n:extract` — completed (2196 messages); the diff of messages.xlf touches only capture units (`capture.syntaxHint`, `capture.saveNext`, `capture.saveWaiting`, `capture.savedNext`, plus line numbers of capture units)
- `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (from web/) — Pass, 83 tests
- grep of web/e2e for "Next Actions", "Save to Inbox" and the old German text — no e2e locator depends on the changed strings

Full test suite:
- Not run (left to the parent worker, as instructed)

Lint/type-check/build:
- `npx ng lint --max-warnings=0` (from web/) — Pass
- `npx prettier --check src/app/features/capture` (from web/) — the three changed files pass; it flags `src/app/features/capture/uuidv7.ts`, which this fix does not touch (already like that before this task, and prettier is not part of `npm run check`)

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
