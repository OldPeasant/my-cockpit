# Code Review

Date: 2026-11-29

Task: and-capture-next-token - Android capture: parse and preview the >next token

Scope: task commit `git diff 4f1512d78..95da8a589` (rebased since to cc04a2574 with an identical 9-file diff; the commits after it only touch `tasks/`). Static review only: Gradle was not run, as instructed, because another helper uses the build directory in parallel.

Requirements:
- tasks/and-capture-next-token.md acceptance criteria and recorded assumption
- SPEC.md 4.5 (quick capture, `>next`, first list token wins)
- AGENTS.md project notes (strings in values/ and values-de/, lint conventions)
- server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt and server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserTests.kt (the reference behavior)

Git range:
- Branch: main
- HEAD: cc04a2574ac242674246cc6ae01270161c54d8ff (same code as 95da8a589)
- Base/start: 4f1512d7837831ec84cf6c3bf59f37c7c76a90e2
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | With read-later selected, the Inbox segment still says "Inbox" for a `>next` text**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/capture/share/CaptureSheet.kt:415`
    - Category: Correctness
    - Problem: The segment's relabelling uses `state.toNext`, which is defined as `!readLater && preview?.next == true` (ShareViewModel.kt:65). When a shared page with `>next` in the title has READ_LATER selected, the first segment reads "Inbox" with the Inbox icon. Tapping it sends the task to Next Actions, and the label flips to "Next" only after the tap. The test at CaptureNextTokenSheetTest.kt:101 asserts this "Inbox" label, so the behavior is deliberate. Still, the segment describes where the task goes only after the user has chosen it.
    - Why it matters: A minor preview inconsistency. The goal of the task is a truthful preview, and an unselected option should name where it sends the capture.
    - Suggested fix: Relabel the Inbox segment from `state.preview?.next == true` instead of `state.toNext`. Keep `toNext` for the heading, the save button and the toast. Then change the test to expect "Next" on the unselected segment.

## Notes (no finding)

- Parser parity: the `>` branch in `CaptureSyntax` does the same as the server's `CaptureParser`: same sigil class, case-insensitive `next`, trailing punctuation trimmed before comparing, and `!waiting && !next` matching the server's `list == TaskList.INBOX` guard for both `^` and `>`. The device keeps its explicit ASCII-whitespace classes. `>>next`, `x>next`, `>nextweek` and `>next-thing` stay text on both sides. The four new `CaptureSyntaxTest` cases mirror the four server `>next` tests one to one. The server's `extraNotes` assertion for `Read article\n>next` has no counterpart because `CapturePreview` has no notes field, which is expected.
- `RelativeDueDates.TOKEN` (capture/queue, outside touches) still uses the class `[#@!^]`. That is harmless: `>` tokens begin only after whitespace, so a `!` inside one is never preceded by whitespace and cannot be taken as a due token by either regex.
- `CaptureNextTokenQueueTest` has its fake server classify the text with the device's own `CaptureSyntax`. So it proves that the queue keeps `>next` intact through offline storage and upload, not how the server parses it. That fits the criterion's "fake server/MockWebServer" wording, and the server side is covered by `CaptureParserTests`.
- The add-another path (`lastSavedNext = it.toNext`) and the close-on-save toast (`savedMessage(state.readLater, state.toNext)` on the still-populated state) both name Next Actions correctly. Both are covered by tests.
- Criterion 3: Android had no capture syntax hint before (only the placeholder), so no hint was added. That is recorded as an assumption. The new strings exist in both `values/` and `values-de/` with matching keys.
- Criterion 4 is not yet ticked in the task file. The parent runs it.

## Review conclusion

No material issues found.
