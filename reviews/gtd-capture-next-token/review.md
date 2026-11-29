# Code Review

Date: 2026-11-29

Task: gtd-capture-next-token - Capture syntax >next: straight to Next Actions (server)

Scope: full task range `git diff 3c1e1bca..d60bfb35` (commits 7b82aa29 and d60bfb35 on top of base 3c1e1bca), committed changes only. Reviewed revision: d60bfb35be983a4b1be6965ef3fb6852a745b08f

Requirements:
- tasks/gtd-capture-next-token.md (acceptance criteria 1-3)
- SPEC.md §4.5 Quick capture
- AGENTS.md project notes (API change flow, generated files, lint conventions)
- Existing CaptureParser / CaptureService / CaptureController conventions and existing capture test style

Git range:
- Branch: main
- HEAD: d60bfb35be983a4b1be6965ef3fb6852a745b08f
- Base/start: 3c1e1bca7a3298f3b41ecaf9ed462a62943760a9
- Commits reviewed: 2 (7b82aa29 implementation, d60bfb35 tests and test report)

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

Reviewed by reading the diff and the full current files. Gradle was not run by this review (by instruction); the
test-writer reported `./gradlew check` and `sh scripts/check.sh` exiting 0 on d60bfb35.

Production code is unchanged since the previous review: `git diff 7b82aa29..d60bfb35` touches only
`server/src/test/...` (CaptureParserEdgeCaseTests.kt, CaptureEdgeCaseWebTests.kt) and
`reviews/gtd-capture-next-token/tests.md`. The findings for the implementation therefore carry over unchanged.

Criterion 1 (CaptureParser):
- `TOKEN` accepts the `>` sigil, so `>next` follows the same rules as the other tokens: it must start the line or
  follow whitespace (`x>next`, `a->b` never match), the value is trimmed of `.,;:!?)` and that punctuation stays in
  the title, and only the title line is parsed (`splitLines` unchanged).
- The `>` branch is recognized only when `list == INBOX` and the value equals `next` ignoring case; everything else
  (`>>`, `>nextweek`, `>next-thing`) returns `match.value` unchanged, so it stays text and does not count towards the
  only-tokens rule.
- A single `list` variable is shared by `^` and `>next`, so whichever list token comes first wins and the later one
  stays text. `waitingFor` is set only in the `^` branch, so a `>next`-first capture never gets a waiting-for value.
- A title line made only of tokens, `>next` included, still takes the next non-blank line as the unparsed title.

Criterion 2 (API):
- `CaptureService.capture` passes `parsed.list` to `TaskService.create`; the idempotency check runs before parsing
  and is unchanged. `preview` returns the parsed list; `TaskList` already contained NEXT, so the response contract
  only changes in its descriptions.
- `api/openapi.yaml` and `web/src/app/api/generated/models/capture-preview-response.ts` match the new annotation text.

Criterion 3 (tests):
- CaptureParserTests and CaptureWebTests (commit 7b82aa29) cover the main cases, as described in the earlier review.
- The new edge-case tests (d60bfb35) add: punctuation in the middle of a sentence, tab and leading whitespace,
  a wide set of near misses (`>nexts`, `>next_`, `>next:x`, `(>next)`, `>>next`), an unrecognized `>` token before
  `>next`, `^waiting` and `^Anna` ordering against `>next`, combination with project, contexts and due date,
  title-line skipping when a stay-as-text token is present, an only-`>next` title line, a blank first line, the
  title cut at `MAX_TITLE_LENGTH` with the cleaned line in the notes, and `CaptureParser.plain` never parsing.
  Through the API: `>NEXT` with project and due date (no waiting fields), `parse: false` keeping the text in the
  Inbox, an empty title from `>next` alone (preview 200 with list NEXT, capture 400 Problem on `text`, no task
  stored), preview with both list-token orders, and a `>nextweek` capture staying in the Inbox.
- The new tests assert observable behavior (parsed fields, HTTP status, JSON fields, stored task count) rather than
  internals, reuse the existing helpers (`capture`, `captureJson`, `preview`, `isProblem`, `MutableClock` fixed at
  2026-03-01), follow the file's naming and indentation style, and use fictitious data. No existing test was
  removed or weakened.

Scope: the web preview and the Android offline parser are out of scope (follow-up tasks `web-capture-next-token`
and `and-capture-next-token`).

## Review conclusion

No material issues found.
