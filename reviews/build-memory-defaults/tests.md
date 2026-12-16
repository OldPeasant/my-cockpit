# Test Report

Date: 2026-12-16

Task: build-memory-defaults - Build memory defaults: RAM-aware test forks, short Gradle daemon idle timeout

Scope: git diff 378b960cdbc1e05581140e0ba52de9965dd9f939..69f20208ad3de20fb1018bab385485a4dd43a2d5 (single task commit 69f20208a on branch main, working tree clean before this report). Changed files: `server/build.gradle.kts`, `server/gradle.properties`, `android/gradle.properties`, `docs/ARCHITECTURE.md`, `docs/OPERATIONS.md`. Task ownership: base and task commit supplied by the parent worker; the diff matches the task's `touches` list exactly.

Requirements:
- `tasks/build-memory-defaults.md` acceptance criteria 1-4
- AGENTS.md project notes (test/coverage conventions)
- Parent instructions: configuration-only Gradle commands allowed; no compile/test tasks (the parent's `sh scripts/check.sh` was running concurrently)

## Test files changed

- None.

## Tests added or updated

Count: 0

Reason: the change is Gradle build-script logic (`server/build.gradle.kts`) and properties/docs. The repository has no test harness for build scripts (no Gradle TestKit / buildSrc tests), and adding one would mean introducing new test infrastructure, which is outside this helper's authority. The fork-count formula reads the real machine's cores and RAM at configuration time and is not factored into a function that a unit test could call with fake inputs. Behaviour was instead verified by running configuration-only Gradle commands on this machine and by checking the formula arithmetic by hand (below).

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: `server/` and `android/gradle.properties` set `org.gradle.daemon.idletimeout=900000` with a comment | Inspection of the task diff | `git diff 378b960c..69f20208` | Pass (both files contain the property and a two-line comment explaining why). Daemon behaviour after 15 idle minutes was not observed: Not run (would need a 15-minute idle wait; Gradle documents this property as honoured in a build's `gradle.properties`) |
| AC2: default fork count depends on cores and physical RAM (~3 GB per fork), 32 GB/16-core at most 2, 16 GB is 1 | Default on this machine (16 cores, `free -b` total 33177968640 bytes) | `cd server && ./gradlew -q properties \| grep -i testForks` | Pass: `testForks: 2` (cores/4 = 4; 33177968640/4/3221225472 = 2.57, truncated 2; min = 2) |
| AC2: arithmetic for other machine sizes | Hand calculation of `min(cores/4, RAM/4/3 GiB)` clamped 1..4 using typical reported totals (slightly below nominal) | none (calculation) | Pass: 16 GB (about 16.4e9 bytes reported) -> 4.1e9/3.22e9 = 1.27 -> 1; 32 GB (about 33.2e9) -> 2.57 -> 2; 64 GB (about 66.5e9) -> 5.2 -> 5, clamped to 4 with 16 cores (2 with 8 cores, 1 with 4 cores); 8 GB -> 0 -> clamped 1. RAM unknown -> cores only |
| AC2: `-PtestForks` override | Property override | `cd server && ./gradlew -q properties -PtestForks=3 \| grep -i testForks` | Pass: `testForks: 3` |
| AC2: `-PtestForks=0` clamps to 1 | Lower clamp of override | `cd server && ./gradlew -q properties -PtestForks=0 \| grep -i testForks` | Pass: `testForks: 1` |
| AC2: `COCKPIT_TEST_FORKS` override | Environment override | `env COCKPIT_TEST_FORKS=1 ./gradlew -q properties` | Not run: the env-prefixed command was denied by this session's permission settings. Code inspection: `providers.gradleProperty("testForks").orElse(providers.environmentVariable("COCKPIT_TEST_FORKS"))` is unchanged by this task, so the override path is the pre-existing one |
| AC2: comment explains the formula | Inspection of `server/build.gradle.kts` lines 99-109 | `git diff` | Pass |
| AC3: docs updated, `COCKPIT_TEST_FORKS=2` removed from OPERATIONS.md start commands, `~/.gradle` note says no longer needed | Inspection of the diff | `git diff 378b960c..69f20208 -- docs` | Pass (both start-command occurrences removed; measure 3 says the machine-wide setting is no longer needed) |
| AC4: chosen fork count exposed | Extra property `testForks` | `./gradlew -q properties` (above) | Pass: exposed as `testForks: 2` on this machine |
| AC4: `--info` line during `test` | doFirst logger.info in `tasks.test` | `./gradlew test --info` | Not run: would compile and run the server tests, forbidden while the parent's check was running (build-dir clash). The parent can confirm from a `--info` test run |
| AC4: `sh scripts/check.sh` passes | Full project check | `sh scripts/check.sh` | Not run by this helper (the parent is running it in the background) |

## Focused test execution

Command:

`cd server && ./gradlew -q properties | grep -i testForks` (plus the `-PtestForks=3` and `-PtestForks=0` variants)

Result:

Pass (2, 3, 1 respectively)

## Full test execution

Command:

`sh scripts/check.sh`

Result:

Not run by this helper: the parent worker runs it concurrently, and a second Gradle test run would clash on the build directory.

## .taskcheck

Result:

Not run by this helper (same reason; the parent runs it).

## Bugs found

None in the task's change.

Observation (pre-existing, not introduced by this task, no fix required for this task): a non-numeric or empty override (`-PtestForks=abc`, `COCKPIT_TEST_FORKS=`) makes `toInt()` throw at configuration time, so the build fails with a NumberFormatException instead of falling back to the default. Behaviour unchanged by this diff.

Note for the docs: because physical RAM is reported slightly below the nominal size, machines between the documented sizes round down (for example a nominal 24 GB machine gives 1, a 48 GB one gives 3). This is consistent with the documented formula and the acceptance criteria; it is not a defect.

## Coverage

Status: not applicable. The task changes only a Gradle build script, Gradle properties files and Markdown docs; there is no production source code (server Kotlin, web, android) in scope, and the project's coverage tooling (JaCoCo/Kover, vitest coverage per docs/ARCHITECTURE.md "Coverage") does not instrument Gradle build scripts.

Metric: whole-file coverage of task-changed production files: N/A (zero production files in scope).
Changed-line coverage: not measured (no instrumentable production lines).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: build-memory-defaults; base 378b960cdbc1e05581140e0ba52de9965dd9f939; HEAD 69f20208ad3de20fb1018bab385485a4dd43a2d5; task commit and base supplied by the parent, diff matches the task's touches.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 69f20208a, working tree clean (no uncommitted inputs; this report is the only new file).
- Exact included files; renamed/deleted/excluded files and reasons: excluded `server/build.gradle.kts`, `server/gradle.properties`, `android/gradle.properties` (build configuration, not instrumented), `docs/ARCHITECTURE.md`, `docs/OPERATIONS.md` (documentation). No renames or deletions.
- Provider/version, command, working directory, and test selection: none run (not applicable).
- Run start/completion time and exit status: none.
- Generated report paths and report hashes/run identifier: none.
- Evidence outputs are fresh and inputs stayed unchanged: the Gradle `properties` outputs above were produced on 2026-12-16 against HEAD 69f20208a.
- Final run after latest test additions and production fixes: yes (no tests added, no fixes).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| none (no production files in scope) | N/A | N/A | N/A | N/A |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `server/build.gradle.kts`:115-126 (fork-count formula) | AC2 default and overrides | Verified by configuration-only Gradle runs (default 2, override 3, clamp 1) and hand arithmetic; no build-script test harness exists |
| `server/build.gradle.kts`:141-143 (`--info` line) | AC4 exposure during test | Not run here (would run tests concurrently with the parent's check); the extra property already exposes the value |

## Unable to test

- `COCKPIT_TEST_FORKS` environment override: env-prefixed commands are not permitted in this session. Pre-existing unchanged code path; follow-up optional (parent can run `env COCKPIT_TEST_FORKS=1 ./gradlew -q properties` if permitted).
- The `--info` log line during `test`: requires running the server tests; parent can confirm from a test run with `--info`.
- The 15-minute daemon idle timeout taking effect: requires waiting 15 idle minutes; no follow-up needed beyond inspection.
- Fork count on 16 GB / 64 GB hardware: only this 32 GB / 16-core machine is available; covered by hand arithmetic.

## Summary

No additional tests were necessary for the reviewed scope: the change is build configuration and docs with no build-script test harness in the project. Configuration-only Gradle runs confirmed the default (2 on this 32 GB / 16-core machine), the `-PtestForks` override and the clamp to 1; no production defects found. Task-scoped coverage is not applicable.
