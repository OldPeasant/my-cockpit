---
title: Web high prio badge and capture preview
status: done
owner: dell26/agent-1
deps: [gtd-high-prio]
prio: 2
parent: web-high-prio
lease_until: 
---
## Goal
Part of `web-high-prio` (Web: high prio badge, toggle, sorting and hint), which was split.
Goal: Show high prio as icon + text + age in every web task view, and `!!` in the capture preview (SPEC.md §5.3 "High prio display", §4.5). Touches web/src/app/features/gtd/ui, gtd/task-detail, gtd/projects, gtd/lists (logbook), features/capture.

## Acceptance criteria
- [x] A high-prio task shows an icon plus the text "High prio" (de: "Hohe Priorität") and its age ("High prio · 12 days"), not color only, in every task list (shared task row), project detail, task detail and Logbook
  - verified (2026-12-16 20:48+0100 by dell26/agent-1): cd web && npm run coverage (vitest, all specs) -> 5299 passed; high-prio-badge.spec (icon svg + 'High prio · 12 days'), task-row.spec (shared row of all lists), task-detail.spec, list-pages.spec (Logbook), projects-pages.spec (project detail) assert icon+text+age; de 'Hohe Priorität' checked against messages.de.xlf
- [x] Capture dialog preview shows `!!` as high prio (from CapturePreviewResponse.highPrio)
  - verified (2026-12-16 20:48+0100 by dell26/agent-1): cd web && npm run check (vitest) -> capture-dialog.spec 'shows !! as a high prio token' passes: preview highPrio=true renders '!! High prio' token, highPrio=false renders none; 5286 passed
- [x] Unit tests for the badge (label, age wording incl. 0/1/n days, de translation) and the capture preview; use the frontend-design skill for the badge; `cd web && npm run check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 20:59+0100 by dell26/agent-1): unit tests: high-prio-badge.spec (label, 0/1/n days, de vs messages.de.xlf), capture-dialog.spec (!! token); frontend-design skill applied to badge; final code 61b8b3010: sh scripts/check.sh -> all checks passed (web 5299 tests, lint clean, server+android checks), exit 0

## Notes
- Work done on `web-high-prio` before the split is on `origin/wip/web-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 20:43+0100 by dell26/agent-1): Badge uses Material 3 tertiary-container pill + double-chevron-up icon + text, label-small (frontend-design review: stay inside the app's M3 token system rather than a new accent); age 0 days reads 'High prio · today' (de 'seit heute'); task row shows the badge only when highPrioSince is set
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on bf73fb4e2; criteria verified 3/3
