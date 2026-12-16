# Code Review

Date: 2026-12-16

Task: build-memory-defaults - Build memory defaults: RAM-aware test forks, short Gradle daemon idle timeout

Scope: `git diff 378b960c..69f20208` (one task commit)

Requirements:
- tasks/build-memory-defaults.md acceptance criteria
- AGENTS.md project notes (lint, docs conventions)
- docs/ARCHITECTURE.md (server test infrastructure), docs/OPERATIONS.md "Memory limit"

Git range:
- Branch: main
- HEAD: 69f20208ad3de20fb1018bab385485a4dd43a2d5
- Base/start: 378b960cdbc1e05581140e0ba52de9965dd9f939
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

## Checks performed

- Criterion 1: `server/gradle.properties` and `android/gradle.properties` both set
  `org.gradle.daemon.idletimeout=900000` with a comment explaining why (3 h default keeps RAM for hours).
- Criterion 2: `server/build.gradle.kts` computes the default as
  `min(cores / 4, totalMemorySize / 4 / 3 GiB)` clamped to 1..4, using
  `com.sun.management.OperatingSystemMXBean.totalMemorySize` via a safe cast (falls back to cores only when
  the bean is unavailable or reports 0). Arithmetic checked: a 32 GB machine (about 31 GiB reported) gives 2,
  16 GB gives 1, 64 GB with 16 or more cores gives 4. `-PtestForks` and `COCKPIT_TEST_FORKS` still take
  precedence (unchanged provider chain, evaluated before the default). The comment explains the formula.
  No configuration cache is enabled in the repo, so the script-level values captured in `doFirst` are fine.
- Criterion 3: OPERATIONS.md "Memory limit" now describes both defaults as living in the repo,
  `COCKPIT_TEST_FORKS=2` is removed from both start commands and from the inherited-environment note, and the
  `~/.gradle/gradle.properties` note says it is no longer needed. ARCHITECTURE.md test-parallelism paragraph
  is updated consistently. `git grep` finds no remaining stale description (for example "one per 4 cores").
- Criterion 4 (exposure part): the count is published as the extra property `testForks` and as an
  `--info` line in `test`'s `doFirst`. Config-only `./gradlew -q properties` in `server/` on the review
  machine printed `testForks: 2`. The `sh scripts/check.sh` part is being run by the parent worker and was
  not re-run here (instructed not to run compile/test tasks in parallel).
- Security: no secrets, no new dependencies (the imports are JDK classes); nothing security-relevant changed.
- Tests: build-configuration only; no unit test is practical for Gradle script arithmetic, and the
  properties output serves as the check.

## Review conclusion

No material issues found.
