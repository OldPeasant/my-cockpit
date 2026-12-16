# Code Review

Date: 2026-12-16

Task: and-high-prio-capture - Android capture preview recognises `!!`

Scope: all task commits on top of base b893c5933 (`git diff b893c5933..4661209224bb19a7ac849b947415db367d0369c1`,
excluding `reviews/`): implementation commit d9431f974 and test commit aadb4cfef

Requirements:
- tasks/and-high-prio-capture.md (acceptance criteria)
- SPEC.md §4.5 (capture syntax), §5.2 (high prio)
- server reference implementation `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt`
- AGENTS.md project conventions
- reviews/and-high-prio-capture/tests.md (test run and coverage evidence; Gradle not run by this review, per the
  parent worker's instruction)

Git range:
- Branch: main
- HEAD: 4661209224bb19a7ac849b947415db367d0369c1
- Base/start: b893c593391d89ac52bacb3420d363f2efa92016
- Commits reviewed: 3 (d9431f974 implementation, aadb4cfef tests, 466120922 test report only)
- Uncommitted changes: only this report

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## Verification notes

- Production code is unchanged since the first review of d9431f974 (`CaptureSyntax.kt`, `CaptureSheet.kt`). The parser
  branch (`sigil == "!" && token == "!"` sets `highPrio` and replaces the match with its leading whitespace) mirrors
  the server's `CaptureParser.parse`, including its position before trailing-punctuation trimming, so `!!.`, `!!!`,
  `!!today` and `a!!` stay text, repeated `!!` tokens are all removed, `!!` never takes the due-date slot and only the
  title line is parsed.
- `CapturePreview.highPrio` has a default, `hasTokens` includes it, and the sheet chip uses the existing
  `tasks_high_prio` string (English "High prio", German "Hohe Priorität") and the `PriorityHigh` icon already used by
  `gtd/next/HighPrioBadge.kt`. No new dependency or string.
- Previous finding CR-1 (high-prio preview chip had no UI test) is resolved. The new
  `android/app/src/test/java/ch/sonensei/cockpit/capture/share/CaptureHighPrioSheetTest.kt` follows the structure of
  `CaptureNextTokenSheetTest` (Robolectric, `createComposeRule`, mutable state driven through `CaptureSheet`) and
  asserts: no preview and no chip without a token; the `PREVIEW_HIGH_PRIO` chip with the "High prio" label is
  displayed for `Call the plumber !!`; the chip disappears again for `Call the plumber!!` (in-word, negative case); the
  chip appears together with the due and next chips; the chip is hidden in read-later mode (the sheet gates the whole
  preview on `!state.readLater`, `CaptureSheet.kt:180`, and the test supplies a URL so read-later is actually
  offered); and the German label under `@Config(qualifiers = "de")`.
- The `CaptureSyntaxTest` additions assert full `CapturePreview` values (not only the flag) for standalone positions,
  tab separation, in-word and longer-bang negatives, trailing punctuation, glued dates, combination with project,
  context, due date, `>next` and `^waiting`, first-date-wins ordering, later lines and a token-only title line. The
  non-breaking-space case contains an actual U+00A0 byte sequence (checked with `od`), so it tests what its name says,
  matching the server's ASCII-only whitespace behaviour documented as parity with `CaptureParserHighPrioTests`.
- Test evidence: tests.md records `ktlintCheck testDebugUnitTest lintDebug` and task-scoped JaCoCo coverage with all
  executable changed lines covered. Acceptance criterion 1 (preview behaviour) is covered by both parser and sheet
  tests; criterion 2 depends on the parent worker recording the `.taskcheck` run.
- No existing tests were removed or weakened; the diff only appends tests. No secrets or personal data; test data is
  fictitious.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Review conclusion

No material issues found. The implementation mirrors the server's `!!` parsing, meets the preview criterion, and the
earlier test gap CR-1 is closed by `CaptureHighPrioSheetTest`.
