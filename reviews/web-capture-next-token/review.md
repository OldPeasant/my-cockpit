# Code Review

Date: 2026-11-29

Task: web-capture-next-token - Web capture: preview the >next token

Scope: round 2, the full final web diff of the task, `git diff c7c9d635c 27329fcba -- web` (implementation 24687ee37, test-writer tests a7ddc005a, fixes for round-1 CR-1..3 in 27329fcba). Reviewed revision: 27329fcba.

Requirements:
- tasks/web-capture-next-token.md acceptance criteria
- SPEC.md section 4.5 (Quick capture, `>next` straight to Next Actions)
- docs/ARCHITECTURE.md and AGENTS.md conventions (i18n in messages.xlf / messages.de.xlf, generated API models, e2e locators)
- reviews/web-capture-next-token/review.md (round 1) and reviews/web-capture-next-token/fixes.md
- parent agent instructions (focused test run only, no full `npm run check`)

Git range:
- Branch: main
- HEAD: 27329fcba
- Base/start: c7c9d635c
- Commits reviewed: 3 code commits (24687ee37, a7ddc005a, 27329fcba); the other commits in the range touch only `tasks/` and `reviews/`

Summary: 0 P0, 0 P1, 0 P2, 0 P3

Verification performed by the reviewer:
- `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (from web/) -> 1 file, 83 tests passed.
- Grepped web/e2e and web/src for the changed strings ("Save to Inbox", "Captured to", the old syntax hint wording, the German saved text): no e2e locator or other code depends on them; the e2e capture flows press Enter and assert counts and the due chip, not the button label.
- Compared the en and de XLF diffs: new units `capture.next`, `capture.saveNext`, `capture.saveWaiting`, `capture.savedNext`, `capture.savedWaiting` and the changed `capture.syntaxHint` / `capture.saved` sources match in both files, German targets present and marked translated; the only other change in messages.xlf is line numbers of capture units.

Round-1 findings re-checked:
- CR-1 (button said "Save to Inbox" while the preview showed Next): fixed. `capture-dialog.html:203-210` derives the label from `preview()?.list` (NEXT -> "Save to Next actions", WAITING -> "Save to Waiting for", otherwise "Save to Inbox"; Read later still wins). `preview()` is null for a pending, stale or failed reading (`capture-dialog.ts` `preview` computed compares the trimmed text), so the label never shows the list of an older text; it falls back to the Inbox label until the reading of the current text arrives, which is the documented and tested choice. Both doc comments now describe the list choice correctly. Spec covers NEXT, WAITING, removal of `>next`, and pending/failed preview.
- CR-2 (capitalisation): fixed. New English strings use "Next actions", matching the GTD navigation.
- CR-3 (German Waiting text): fixed. `capture.savedWaiting` target now quotes „Warten auf“, consistent with the hint and the new button label.

Acceptance criteria check:
1. Preview chip: `capture-dialog.html:88-89` renders a text chip "Next" (de "Nächste") for `p.list === 'NEXT'` in place of "Inbox"; the saved feedback comes from `savedMessage(task.list, task.title)` (`capture-dialog.ts:241-251`) using the list the server returned, so it names Next actions. The list itself is set by the server (dependency gtd-capture-next-token); the dialog does not alter the request. Met.
2. Syntax hint lists `>next` next to `^name` (`capture-dialog.html:104-108`); the placeholder carries no syntax and web has no separate help page. Met.
3. New and changed strings are in both XLF files; unit tests cover the chip, the hint, the button label and the saved-to text (including the `savedMessage` table test). `npm run check` was not run by this reviewer as instructed; the parent's recorded evidence covers it.

Other checks: no async ordering issue introduced (the preview pipeline with `switchMap` and the text comparison is unchanged); no new state owner; the title is interpolated through `$localize` into a notification text, not rendered as HTML; the `.token.next` colour is an addition to a text label, not colour only; no dependency or configuration changes.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Review conclusion

No material issues found. The round-1 findings CR-1, CR-2 and CR-3 are fixed in 27329fcba and covered by tests.
