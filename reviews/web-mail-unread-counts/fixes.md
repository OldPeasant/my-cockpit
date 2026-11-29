# Fix Report

Date: 2026-11-29

Task: web-mail-unread-counts (unread badges in the mail sidebar)

Scope: current task, findings CR-2 and CR-3 from reviews/web-mail-unread-counts/review.md (CR-1 is handled by the test-writer)

## Fixed findings

### CR-2 — Phase-5 demo folder loop still uses exact link names

Files changed:
- `web/e2e/phase5/demo.spec.ts`

Problem:
The folder visibility loop (around line 110) located sidebar links with `{ name: folder, exact: true }`. With unread badges the accessible name gains an unread suffix, so the exact locator would fail for folders with unread mail.

Fix:
The loop now uses `{ name: unreadName(folder) }`, the existing helper at the bottom of the file that accepts the optional unread suffix.

Validation:
- `npm run e2e:typecheck` — Pass
- `npx eslint e2e/phase5/demo.spec.ts` — Pass
- `npx prettier --check e2e/phase5/demo.spec.ts` — Pass
- The Playwright e2e suite itself was not run (outside this fixer's quick scope; the parent decides).

## Not fixed

### CR-3 — Unrelated formatting change in mail-next-action.ts

Status:
Invalid

Reason:
I restored the file to its content at commit 7e7a5eb02 (the single-line `const parts = [...]`). `npx prettier --check src/app/features/mail/list/mail-next-action.ts` then failed ("Code style issues found"), so prettier needs the wrapped form and `npm run check` would fail without it. As instructed, I kept the current (wrapped) content. The file is unchanged from HEAD.

### Duplicated unread-name regex in list.spec.ts and demo.spec.ts

Status:
Invalid (accepted as is)

Reason:
These are separate spec files with no shared e2e helper module. The parent accepted the duplication, so I left it.

### CR-1

Status:
Out of scope

Reason:
The test-writer handles this (spec files under src/). I did not touch it.

## Validation summary

Focused tests:
- `npm run e2e:typecheck` — Pass
- `npx eslint src/app/features/mail/list/mail-next-action.ts e2e/phase5/demo.spec.ts` — Pass
- `npx prettier --check src/app/features/mail/list/mail-next-action.ts e2e/phase5/demo.spec.ts` — Pass (after keeping the wrapped form)

Full test suite:
- Not run (parent requested a quick fix; no Gradle)

Lint/type-check/build:
- eslint and e2e type check on changed files — Pass

`.taskcheck`:
- Not run (it includes Gradle, which the parent excluded)

Remaining unresolved findings:
0 (CR-1 is with the test-writer)

## Final status

All validated findings fixed and validation passed.
