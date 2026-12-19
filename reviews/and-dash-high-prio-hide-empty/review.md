# Code Review

Date: 2026-12-19

Task: and-dash-high-prio-hide-empty - Android: hide the High prio dashboard section when empty

Scope: `git diff 7d0f1dd2f..0c800d4a9 -- android` (final revision; production code from 8d6fa219f, tests extended in 0c800d4a9)

Requirements:
- tasks/and-dash-high-prio-hide-empty.md acceptance criteria and recorded assumption
- SPEC.md §8.7 (High prio widget)
- AGENTS.md project notes / docs/ARCHITECTURE.md conventions

Git range:
- Branch: main
- HEAD: 0c800d4a99f8a5b658818ad43bf06c2a14da0da2
- Base/start: 7d0f1dd2fa6e456b3c44f8b957f003efe70c9122
- Commits reviewed: 2 code/test commits (8d6fa219f production + tests, 0c800d4a9 test-writer tests); the remaining commit in range is a TFP assume entry

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Resolved since the previous review

- CR-1 (P3, no test that the customize panel still lists High prio while empty) is resolved by
  `DashboardHighPrioHiddenTest` `the layout editor lists an empty high prio widget as shown, in its stored place`
  (`android/app/src/test/java/ch/sonensei/cockpit/dashboard/DashboardHighPrioHiddenTest.kt:115`). It renders
  `customizing = true` with layout INBOX, HIGH_PRIO, TODAY and empty High prio data, asserts the card does not
  exist while the panel slot exists, is toggled on, sits between INBOX and TODAY by bounds, and that its
  "Move down" action moves it to index 2. This exercises exactly the regression described in CR-1.

## Notes (verified, no finding)

- Production code is unchanged since the previous review (8d6fa219f; `git diff 8d6fa219f..0c800d4a9 -- android`
  touches only the new test file).
- `shownWith` (`DashboardScreen.kt:330`) hides HIGH_PRIO when data is absent (first load) or empty, and shows it on
  any error; since `WidgetState.error` is set for Offline/Failed, including `available=false`
  (`DashboardRepository.kt:355` -> failure), errors are never hidden silently, as SPEC §8.7 requires.
- On reload the ViewModel keeps previous data with `loading = true` (`DashboardViewModel.kt:122`, `:210`), so a
  non-empty card stays visible during refresh, matching the recorded assumption.
- The new unit tests of `shownWith` cover empty/first-load (hidden), total > 0 with an empty preview list (shown),
  every `WidgetError` with no/empty/non-empty data (shown), reload with earlier tasks vs. earlier empty, and every
  other widget always shown. Compose tests cover the offline card with its error and the reload keeping the task.
  Assertions target behavior (semantics tags, bounds, custom actions), not internals; helpers used (`layoutOf`,
  `shown()`, `DashboardTags.slot/slotVisible/LIST`) exist in the current code. Data is fictitious.
- `reviews/and-dash-high-prio-hide-empty/tests.md` records the run of
  `./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*' createDebugUnitTestCoverageReport`
  as passing; not re-run by this reviewer.

## Review conclusion

No material issues found.
