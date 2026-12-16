---
title: Build memory defaults: RAM-aware test forks, short Gradle daemon idle timeout
status: done
owner: dell26/agent-1
deps: []
touches: [server/gradle.properties,server/build.gradle.kts,android/gradle.properties,docs/OPERATIONS.md,docs/ARCHITECTURE.md]
prio: 2
lease_until: 
---
## Goal
A build or test run on any machine (teammates' laptops, 16-32 GB RAM) stays within a sane memory budget by
default, so a few agents can't freeze a laptop. On 2026-12-16 two agents filled 32 GB on the lead's laptop:
two concurrent server test runs with 4 test JVMs each (2 GB heap per JVM), plus Gradle/Kotlin daemons left
idle for up to 3 h. The runner now limits all agents' memory on Linux (agents.py `--mem-limit`,
docs/OPERATIONS.md "Memory limit"); this task makes the project's own build defaults smaller, which also helps
on macOS/Windows where the runner can't limit. Machine-local workarounds (`COCKPIT_TEST_FORKS=2`,
`org.gradle.daemon.idletimeout` in `~/.gradle/gradle.properties`) then become unnecessary.

## Acceptance criteria
- [x] `server/gradle.properties` and `android/gradle.properties` set `org.gradle.daemon.idletimeout=900000` (15 min), with a comment why
  - verified (2026-12-16 22:12+0100 by dell26/agent-1): grep idletimeout server/gradle.properties android/gradle.properties -> both set org.gradle.daemon.idletimeout=900000 with a 2-line comment (15 min vs Gradle's 3 h default, idle daemons holding RAM)
- [x] The default number of parallel server test JVMs (`testForks` in `server/build.gradle.kts`) depends on physical RAM as well as cores (portable, e.g. `com.sun.management.OperatingSystemMXBean.totalMemorySize`), budgeting ~3 GB per test JVM and leaving room for the build daemons and other agents: on a 32 GB / 16-core machine the default is at most 2, on 16 GB it is 1. `-PtestForks` and `COCKPIT_TEST_FORKS` still override it; the comment explains the formula
  - verified (2026-12-16 22:20+0100 by dell26/agent-1): server/build.gradle.kts testForks = min(cores/4, physical RAM (com.sun.management.OperatingSystemMXBean.totalMemorySize)/4/3GiB) clamped 1..4, comment explains it; cd server && ./gradlew -q properties | grep testForks on 16-core/31640 MB machine -> testForks: 2; -PtestForks=3 -> 3; -PtestForks=0 -> 1; COCKPIT_TEST_FORKS=1 -> 1; arithmetic 16 GB (15.x GiB/4/3) -> 1
- [x] `docs/OPERATIONS.md` "Memory limit" and `docs/ARCHITECTURE.md` (where test parallelism / Gradle settings are described) say the defaults now live in the repo; `COCKPIT_TEST_FORKS=2` is removed from the OPERATIONS.md start commands, and the note about `~/.gradle/gradle.properties` says it is no longer needed
  - verified (2026-12-16 22:12+0100 by dell26/agent-1): grep COCKPIT_TEST_FORKS/gradle.properties docs/OPERATIONS.md docs/ARCHITECTURE.md -> OPERATIONS 'Memory limit' items 2+3 say fork default and idletimeout live in the repo, ~/.gradle/gradle.properties no longer needed; COCKPIT_TEST_FORKS=2 removed from dashboard systemd-run and agents start commands (0 matches); ARCHITECTURE test bullet describes the RAM/cores formula and the idle timeout
- [x] `sh scripts/check.sh` passes; the server test task logs or exposes the chosen fork count so it can be checked (e.g. `./gradlew -q properties` or a `--info` line), and the evidence names the value seen on the machine that ran it
  - verified (2026-12-16 22:20+0100 by dell26/agent-1): sh scripts/check.sh at 69f20208 -> all checks passed (EXIT 0); cd server && ./gradlew -q properties | grep testForks -> testForks: 2, and ./gradlew test --info --tests '*OpenApiContractTest*' -> 'Server tests: 2 parallel test JVM(s) (physical RAM: 31640 MB)' on a 16-core 32 GB machine
- done by dell26/agent-1: `sh scripts/check.sh` passed in 330s on e1aad7c14; criteria verified 4/4
