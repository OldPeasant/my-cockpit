# Code Review

Date: 2026-11-29

Task: gtd-capture-next-token - Capture syntax >next: straight to Next Actions (server)

Scope: task commit 7b82aa297d121e1dc7f77d580be13e0cb5d151c8 on top of base 3c1e1bca7a3298f3b41ecaf9ed462a62943760a9 (`git diff 3c1e1bca..7b82aa29`), committed changes only

Requirements:
- tasks/gtd-capture-next-token.md (acceptance criteria 1-3)
- SPEC.md §4.5 Quick capture (as of 7b82aa29)
- AGENTS.md project notes (API change flow, generated files, lint conventions)
- Existing CaptureParser / CaptureService / CaptureController conventions

Git range:
- Branch: main
- HEAD: 7b82aa297d121e1dc7f77d580be13e0cb5d151c8
- Base/start: 3c1e1bca7a3298f3b41ecaf9ed462a62943760a9
- Commits reviewed: 1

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

Reviewed by reading the diff and the full current files (Gradle not run, by instruction; the parent reported
CaptureParserTests, CaptureWebTests and OpenApiContractTest passing).

Criterion 1 (CaptureParser):
- `TOKEN` now accepts the `>` sigil, so `>next` follows the same rules as the other tokens: it must start the line
  or follow whitespace (`x>next`, `a->b` never match), the value is trimmed of `.,;:!?)` and that punctuation stays in
  the title, and only the title line is parsed (`splitLines` unchanged).
- The `>` branch is recognized only when `list == INBOX` and the value equals `next` ignoring case; everything else
  (`a > b` has no match because `\S+` needs a character, `>>`, `>nextweek`, `>next-thing`) returns `match.value`
  unchanged, so it stays text and does not count towards the only-tokens rule (`cleaned != titleLine`).
- The former `waiting` flag became a single `list` variable shared by `^` and `>next`, so whichever list token comes
  first wins and the later one stays text. `waitingFor` is set only in the `^` branch, so a `>next`-first capture
  never gets a waiting-for value.
- A title line made only of tokens, `>next` included, still takes the next non-blank line as the unparsed title.

Criterion 2 (API):
- `CaptureService.capture` already passes `parsed.list` to `TaskService.create`; the idempotency check
  (`existingCreate`) runs before parsing and is unchanged. `preview` returns the parsed list, and `TaskList` already
  contained NEXT in the enum, so the response contract only changes in its descriptions.
- The controller and DTO descriptions name `>next` and NEXT. `api/openapi.yaml` and
  `web/src/app/api/generated/models/capture-preview-response.ts` match the new annotation text. No other generated
  file carries the changed descriptions (searched the generated client for the old wording).
- Changed lines stay within the ktlint_official 140-character limit (checked with awk on the four changed main files).

Criterion 3 (tests):
- CaptureParserTests covers both cases of `>next` at the start and end of a line, trailing punctuation, seven
  text-only variants, both orders of `^`/`>next`, later lines not parsed, and a title line made only of tokens.
- CaptureWebTests covers preview returning NEXT without creating a task, create returning 201 with list NEXT and no
  waiting-for text, a repeated id returning 200 unchanged, and the stored `list` column being NEXT.
- Running `./gradlew check` and `scripts/check.sh` is for the parent to record as evidence; this review did not run
  them.

Scope: the web preview and the Android offline parser are out of scope (follow-up tasks `web-capture-next-token`
and `and-capture-next-token`); SPEC.md was not edited by this commit.

## Review conclusion

No material issues found.
