---
title: Web high prio badge and capture preview
status: in_progress
owner: dell26/agent-1
deps: [gtd-high-prio]
prio: 2
parent: web-high-prio
lease_until: 2026-12-16T20:00:27Z
---
## Goal
Part of `web-high-prio` (Web: high prio badge, toggle, sorting and hint), which was split.
Goal: Show high prio as icon + text + age in every web task view, and `!!` in the capture preview (SPEC.md §5.3 "High prio display", §4.5). Touches web/src/app/features/gtd/ui, gtd/task-detail, gtd/projects, gtd/lists (logbook), features/capture.

## Acceptance criteria
- [ ] A high-prio task shows an icon plus the text "High prio" (de: "Hohe Priorität") and its age ("High prio · 12 days"), not color only, in every task list (shared task row), project detail, task detail and Logbook
- [ ] Capture dialog preview shows `!!` as high prio (from CapturePreviewResponse.highPrio)
- [ ] Unit tests for the badge (label, age wording incl. 0/1/n days, de translation) and the capture preview; use the frontend-design skill for the badge; `cd web && npm run check` and `sh scripts/check.sh` pass

## Notes
- Work done on `web-high-prio` before the split is on `origin/wip/web-high-prio` (if it exists): merge it first if your part builds on it.
