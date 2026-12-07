# Fix Report

Date: 2026-12-07

Task: and-inbox-project-inline (Android Inbox: inline Project chip row)

Scope: current task; findings TW-1 (tests.md), CR-2, CR-4, CR-5 (review.md), approved by the parent worker.

## Fixed findings

### TW-1 — Non-project action after a failed project-clearing action restores the old project

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxRepository.kt`

Problem:
`withProject` for actions that do not use the project took `clarified[...]?.projectId ?: task.projectId`. When a
newer saved version had cleared the project (projectId null), the elvis fell back to the stale cached
`task.projectId`, so "Done" after a failed "Next" re-attached the old project.

Fix:
When a newer saved version exists, its projectId is used as-is (including null); only without one does it fall
back to `task.projectId`.

Validation:
- `InboxRepositoryTest > done after a failed next that cleared the project keeps it cleared` — Pass

### CR-4 — confirmLabel fallback silently used the tickler label

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxScreen.kt`

Problem:
The `else` branch of `InboxActionKind.confirmLabel()` returned the tickler label for kinds that never show a
date/text prompt, hiding a programming error behind a misleading label.

Fix:
WAITING, SCHEDULE and TICKLER map explicitly; the `else` branch now calls `error("... needs no prompt")`, matching
`InboxPrompt.action()`.

Validation:
- `./gradlew ktlintCheck` and InboxScreenTest — Pass

### CR-5 — The set of project-using actions was defined twice

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxActions.kt`
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModel.kt`

Problem:
`InboxAction.usesProject()` and `InboxActionKind.usesProject()` listed Next/Waiting/Schedule/Someday separately and
could drift apart.

Fix:
Added an exhaustive `InboxAction.kind()` mapping (sealed `when`, no else). `InboxAction.usesProject()` is now
`kind().usesProject()`; `InboxActionKind.usesProject()` checks a single private `PROJECT_KINDS` set, the only
definition.

Validation:
- `testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*'` — Pass

### CR-2 — Projects empty state still referred to the removed "To project" action

Files changed:
- `android/app/src/main/res/values/strings_projects_lists.xml`
- `android/app/src/main/res/values-de/strings_projects_lists.xml`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/projects/ProjectsScreenTest.kt`

Problem:
`projects_empty` (EN and DE) told users to use "To project", which this task removed.

Fix:
EN: "No projects yet. Create one with + or file an inbox item under “+ New project…” in its “Project” row."
DE: "Noch keine Projekte. Erstelle eines mit + oder wähle bei einem Eingangseintrag in der Zeile „Projekt“
„+ Neues Projekt…“." The labels match `inbox_project` / `inbox_project_new`. The ProjectsScreenTest assertion was
updated to the new EN text (the test checks the displayed string, so it changes with the copy, not weakened).

Validation:
- `testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.projects.*'` — Pass

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.inbox.*' --tests 'ch.sonensei.cockpit.gtd.projects.*'` — Pass (20 test classes, 434 tests, 0 failures, 0 errors, 0 skipped; ktlintFormat made no further changes, ktlintCheck clean)

Full test suite:
- Not run (the parent worker runs `.taskcheck`)

Lint/type-check/build:
- ktlintCheck — Pass; Kotlin compile of main and unit test sources — Pass

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
