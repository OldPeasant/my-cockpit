---
title: Web capture: preview the >next token
status: in_progress
owner: dell26/agent-1
deps: [gtd-capture-next-token,web-gtd-add-to-list]
touches: [web/src/app/features/capture,web/src/locale]
prio: 2
lease_until: 2026-11-29T11:17:39Z
---
## Goal
The web capture dialog shows the new `>next` token of `gtd-capture-next-token` (SPEC.md §4.5, already updated) in its live
preview, so the user sees before saving that the task goes to Next Actions, not the Inbox.

## Acceptance criteria
- [ ] With `>next` in the title line the preview (server preview endpoint, as today) shows a "Next" / "Nächste" list chip
      instead of "Inbox" (text, not colour only); the saved task lands in Next Actions and the "Saved" feedback names that list
- [ ] Wherever the dialog or docs explain the syntax (hint, placeholder, help), `>next` is listed next to `^waiting`
- [ ] New strings are in `messages.xlf` and `messages.de.xlf`; unit tests cover the chip and the saved-to text;
      `cd web && npm run check` passes
