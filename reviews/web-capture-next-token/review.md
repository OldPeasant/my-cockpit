# Code Review

Date: 2026-11-29

Task: web-capture-next-token - Web capture: preview the >next token

Scope: implementation commit 001647d38 on top of the task base c7c9d635c (`git diff c7c9d635c 001647d38`): the web capture dialog (template, styles, component, spec) and the en/de XLF files.

Requirements:
- tasks/web-capture-next-token.md acceptance criteria
- SPEC.md section 4.5 (Quick capture, `>next` straight to Next Actions)
- docs/ARCHITECTURE.md and AGENTS.md project conventions (i18n in messages.xlf / messages.de.xlf, generated API models)
- parent agent instructions (focused test run only, no full `npm run check`)

Git range:
- Branch: main
- HEAD: 001647d386b1ee61d60cb9111fc439181f6e4abb
- Base/start: c7c9d635cdd30bf4b19dd947e44a16f3b42dde35
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 1 P2, 2 P3

Verification performed by the reviewer:
- `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (from web/) -> 1 file, 82 tests passed.
- Grepped web/e2e for changed strings (syntax hint, "Captured to", "Save to Inbox"): no e2e locator depends on the changed text.
- Grepped web/src and docs for other places that explain the capture syntax: the dialog hint is the only user-facing one in web (the generated API model comment already lists `>next`).

Acceptance criteria check:
1. Preview chip: `capture-dialog.html:88-89` renders a text chip "Next" (de "Nächste") for `p.list === 'NEXT'` instead of "Inbox"; the saved feedback now comes from `savedMessage(task.list, ...)` (`capture-dialog.ts:240-249`) and names Next Actions (and, as a side fix, Waiting for). The list the task lands in is decided by the server, which the dialog does not alter. Met.
2. Syntax hint lists `>next` next to `^name` (`capture-dialog.html:104-108`). The placeholder does not explain syntax, and there is no separate web help page. Met.
3. `capture.next`, `capture.savedNext`, `capture.savedWaiting` and the changed `capture.syntaxHint` are in both XLF files with German targets; spec covers the chip, the hint and the NEXT/WAITING saved text. `npm run check` is left to the parent worker as instructed.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | Primary button still says "Save to Inbox" while the preview shows the Next chip**
    - File: `web/src/app/features/capture/capture-dialog.html:205`
    - Category: Correctness
    - Problem: With `>next` in the title line the preview now shows "Next", but the primary action keeps the static label "Save to Inbox" (`@@capture.save`). The component doc comment (`capture-dialog.ts:47`, `:164`) also still says Enter saves to the Inbox. The same mismatch already existed for `^waiting`, but this task's goal is that the user "sees before saving that the task goes to Next Actions, not the Inbox", and the dialog now shows two contradicting destinations.
    - Why it matters: The button is the most prominent statement of where the capture goes; a user who reads it rather than the chip is told the wrong list, which undermines the purpose of the task.
    - Suggested fix: Derive the button label from the current preview list (for example "Save to Next actions" / "Save to Waiting for" when the preview says NEXT / WAITING, "Save to Inbox" otherwise, with new XLF units), or use a neutral "Save" label. Update the doc comments to match and add a spec assertion for the label with a `>next` preview.

## P3 Low

- [ ] **CR-2 | List name capitalisation differs from the rest of the app**
    - File: `web/src/app/features/capture/capture-dialog.ts:243`, `web/src/app/features/capture/capture-dialog.html:107`
    - Category: Quality
    - Problem: The new strings say "Next Actions", while the GTD navigation and list headings use "Next actions" (several `Next actions` source units in messages.xlf; only one other unit uses "Next Actions").
    - Why it matters: Small UI wording inconsistency for the same list in English.
    - Suggested fix: Use "Next actions" in `capture.savedNext` and `capture.syntaxHint` (and regenerate the XLF units), or confirm that "Next Actions" is the intended product name.

- [ ] **CR-3 | German saved text for Waiting for reads awkwardly**
    - File: `web/src/locale/messages.de.xlf` (unit `capture.savedWaiting`)
    - Category: Quality
    - Problem: "In Warten auf erfasst: ..." uses the list name unquoted inside the sentence, whereas the German syntax hint in the same dialog quotes it („Warten auf“).
    - Why it matters: Minor readability of the German toast.
    - Suggested fix: For example „In „Warten auf“ erfasst: ...“, consistent with the hint.

## Review conclusion

No material issues found. CR-1 is a non-blocking but worthwhile consistency fix within the task's goal; CR-2 and CR-3 are wording cleanups.
