# Code Review

Date: 2026-11-29

Task: and-capture-next-token - Android capture: parse and preview the >next token

Scope: round 1 reviewed the task commit `git diff 4f1512d78..95da8a589`, later rebased to cc04a2574 with the same 9-file diff. Round 2 reviewed the test-only delta `git diff cc04a2574 0190a8912`. Together they cover the final task code at 0190a8912. The commits after it touch only `tasks/` and `reviews/`. Both rounds were static reviews. Gradle was not run, as instructed, because the parent or another helper was using the build directory at the same time.

Requirements:
- tasks/and-capture-next-token.md acceptance criteria and recorded assumption
- SPEC.md 4.5 (quick capture, `>next`, first list token wins)
- AGENTS.md project notes (strings in values/ and values-de/, lint conventions)
- server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt and server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserTests.kt (the reference behavior)

Git range:
- Branch: main
- HEAD: 0190a89129676e0d0960ed536a6c8aa1810eb203 (final reviewed code; the working copy HEAD 8583d78e9 adds only review files)
- Base/start: 4f1512d7837831ec84cf6c3bf59f37c7c76a90e2
- Commits reviewed: 2 (cc04a2574 production and tests, 0190a8912 tests only)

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
    - Problem: The segment label depends on `state.toNext`, which is defined as `!readLater && preview?.next == true` (ShareViewModel.kt:65). Take a shared page with `>next` in its title and READ_LATER selected. The first segment reads "Inbox" and shows the Inbox icon. Tapping it sends the task to Next Actions, but the label only changes to "Next" after the tap. The test at CaptureNextTokenSheetTest.kt:101 asserts the "Inbox" label, so the behavior is deliberate. Still, the segment only shows the real destination once the user has picked it.
    - Why it matters: This is a minor preview inconsistency. The task exists to make the preview truthful, so an option the user has not picked yet should still name where it sends the capture.
    - Suggested fix: Base the Inbox segment label on `state.preview?.next == true` instead of `state.toNext`. Keep `toNext` for the heading, the save button and the toast. Update the test so it expects "Next" on the unselected segment.

## Notes (no finding)

### Round 1 (cc04a2574)

- Parser parity: the `>` branch in `CaptureSyntax` behaves like the server's `CaptureParser`. Both use the same sigil class, match `next` case-insensitively and trim trailing punctuation before comparing. The `!waiting && !next` check matches the server's `list == TaskList.INBOX` guard for both `^` and `>`. The device keeps its explicit ASCII-whitespace classes. `>>next`, `x>next`, `>nextweek` and `>next-thing` stay text on both sides. The four new `CaptureSyntaxTest` cases match the four server `>next` tests one to one. The server also asserts `extraNotes` for `Read article\n>next`. Android has no counterpart because `CapturePreview` has no notes field, which is expected.
- `RelativeDueDates.TOKEN` in capture/queue, outside this task's touches, still uses the class `[#@!^]`. This does no harm: a `>` token only starts after whitespace, so a `!` inside it never follows whitespace and neither regex can read it as a due token.
- In `CaptureNextTokenQueueTest`, the fake server classifies the text with the device's own `CaptureSyntax`. The test therefore proves that the queue keeps `>next` intact through offline storage and upload, not how the server parses it. That fits the criterion's "fake server/MockWebServer" wording, and `CaptureParserTests` covers the server side.
- The add-another path (`lastSavedNext = it.toNext`) and the toast when the sheet closes (`savedMessage(state.readLater, state.toNext)`, computed while the state is still filled in) both name Next Actions correctly, and tests cover both.
- Criterion 3: Android had no capture syntax hint before this task (only the placeholder), so no hint was added. This is recorded as an assumption. The new strings exist in both `values/` and `values-de/` with matching keys.

### Round 2 (0190a8912, tests only)

- No production code changed. The delta adds one `CaptureSyntaxTest` case and the new `ShareNextTokenActivityTest`.
- I traced the new `CaptureSyntaxTest` case by hand against `CaptureSyntax.parse`:
  - `noBreak`: the literal contains U+00A0 before `>next` (checked with `od`), so no token is recognized and the whole text stays the title. The tab variant does yield a token.
  - `Hm > >. >!`: the bare `>` is not a token, and `>.` and `>!` have an empty value once punctuation is trimmed, so all of it stays text.
  - `#garden Plant tulips >next! @home !today`: the punctuation `!` replaces the `>next!` match, which gives the title `Plant tulips!` with the project, context, due date and next flag all set. This matches the parser's replacement rules.
  - `>next` alone gives the title `""` with `hasTokens` true.
  - The fixtures `garden`, `home` and `today` exist in the test class.
- `ShareNextTokenActivityTest` follows the setup of the existing `ShareAddAnotherActivityTest` and `ShareReadLaterActivityTest`: Hilt rule chain, `@UninstallModules(CaptureQueueBindings::class)` with a `RecordingScheduler` bound through `@BindValue`, `ActivityScenario` closed in `@After`, and `ShadowToast`. Every symbol it uses exists in the current code: the `ShareTags.TEXT/SAVE/SAVE_ANOTHER/DESTINATION_READ_LATER/PREVIEW_NEXT/PREVIEW_WAITING` tags, `ShareUiState.toNext/savedAndCleared/lastSavedNext/preview`, and `CaptureQueueDao.sendable()/sendableBookmarks()`. The four tests check behavior a user can see:
  - the toast on close says "Saved to Next Actions" and the queued text keeps `>next`;
  - the add-another toast names Next Actions, the form resets, and a following plain capture is confirmed for the Inbox;
  - `^Anna >next` keeps the Inbox labels (first list token wins);
  - a read-later save of a `>next` page says "Saved to read later" and queues a bookmark, not a capture.
  This adds activity-level evidence for criterion 2. The one-shot `ShadowToast.reset()` in `@Before` keeps toasts from leaking between tests.
- An observation on test strength, not a finding, because it is the same for the NBSP test written before this task: JVM unit tests run Kotlin `Regex` on `java.util.regex`, where `\s` does not match U+00A0. If `CaptureSyntax` went back to `\s`, the NBSP assertions would still pass under Robolectric. Only on-device ICU would expose the difference. The tests document the intent, but they cannot catch that regression on the JVM.
- Criterion 4 (ktlint, unit tests, lint, check.sh) was not run in this review, as instructed. The parent runs it.

## Review conclusion

No material issues found.
