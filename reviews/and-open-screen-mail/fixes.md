# Fix Report

Date: 2026-12-02

Task: and-open-screen-mail - Android: launcher intent can open Mail (screen=mail)

Scope: current task (finding CR-1 from `reviews/and-open-screen-mail/review.md`)

## Fixed findings

### CR-1 - Stale test class comment still says "four public values"

Files changed:
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/ScreenOpenRequestsTest.kt` (changed by the test-writer in commit 12f2fc550; the fixer made no further change)

Problem:
The class KDoc said "Only the four public values of the exported open-screen intent are requests", while the test asserts exactly five values (`mail` was added by this task), contradicting the test and `docs/LAUNCHER.md`.

Fix:
Commit 12f2fc550 ("and-open-screen-mail: more launcher tests, test and review reports") changed the comment to "five". Line 15 now reads:
"Only the five public values of the exported open-screen intent are requests; everything else is ignored."
The fixer verified this and changed no code.

Validation:
- Read the file and searched it for "four" / "five" / "public values": only line 15 matches, and it says "five" - Pass
- `git show --stat 12f2fc550`: the commit touches `ScreenOpenRequestsTest.kt` - Pass
- No Gradle run: the change is a comment only, and the parent's concurrent Gradle run must not be disturbed (build directory clash).

## Not fixed

None.

## Validation summary

Focused tests:
- Not run (comment-only change; Gradle is run by the parent worker).

Full test suite:
- Not run by the fixer (parent worker runs it).

Lint/type-check/build:
- Not run by the fixer (parent worker runs `scripts/check.sh`).

`.taskcheck`:
- Not run (parent worker runs it).

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed. CR-1 was already resolved by commit 12f2fc550; the fixer only verified it, and no further code change was needed.
