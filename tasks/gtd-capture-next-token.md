---
title: Capture syntax >next: straight to Next Actions (server)
status: done
owner: dell26/agent-1
deps: []
touches: [server/src/main/kotlin/ch/sonensei/cockpit/gtd,server/src/test/kotlin/ch/sonensei/cockpit/gtd,api/openapi.yaml,web/src/app/api/generated]
prio: 2
lease_until: 
---
## Goal
Quick capture gets a `>next` token that sends the captured task straight to Next Actions instead of the Inbox, for an action
that is already clear when it is captured (SPEC.md §4.5, already updated, don't edit it). Server part; web preview and the
Android offline parser follow in `web-capture-next-token` and `and-capture-next-token`.

## Acceptance criteria
- [x] `CaptureParser`: a `>next` token (case-insensitive; same token rules as the others: starts the title line or follows
      whitespace, trailing punctuation stays text, only the title line is parsed) sets the list to NEXT and is removed from the
      title. `>` followed by anything else stays text (`a > b`, `->`, `>>`, `>nextweek`). With both `^` and `>next` the first list
      token in the title line wins and the other stays text; a title line of only tokens takes the next line as title, as today
  - verified (2026-11-29 08:57+0100 by dell26/agent-1): cd server && ./gradlew test --tests '*CaptureParser*' -> CaptureParserTests (4 new >next tests: case, punctuation, near misses a > b/->/>>/>nextweek, first list token wins, title-line only, tokens-only line) + CaptureParserEdgeCaseTests (12 new) all pass; CaptureParser.kt 100% line/branch coverage
  - verified (2026-11-29 09:07+0100 by dell26/agent-1): cd server && ./gradlew check -> BUILD SUCCESSFUL; CaptureParserTests (30: >next case-insensitive, trailing punctuation stays text, near misses a > b / -> / >> / >nextweek stay text, first list token of ^ and >next wins, only title line parsed, tokens-only line takes next line as title) + CaptureParserEdgeCaseTests (18) all pass
- [x] `POST /api/v1/capture` creates the task in NEXT for such text (idempotency by id unchanged) and the preview endpoint
      returns `list = NEXT`; OpenAPI descriptions name the new token and value, `api/openapi.yaml` and
      `web/src/app/api/generated/` are regenerated (see `api/README.md`)
  - verified (2026-11-29 09:07+0100 by dell26/agent-1): cd server && ./gradlew check -> BUILD SUCCESSFUL; CaptureWebTests (40, incl. 'next creates the task in next actions, idempotently, and preview shows it': preview list=NEXT, POST /api/v1/capture with id twice -> list NEXT, DB row NEXT) + CaptureEdgeCaseWebTests (24) pass; OpenApiContractTest (UPDATE_OPENAPI drift check) passes with the committed api/openapi.yaml naming >next/NEXT; npm --prefix web run api:gen -> git status clean (generated client current)
- [x] Unit tests in `CaptureParserTests` for the cases above plus a controller/service test for create and preview;
      `cd server && ./gradlew check` and `sh scripts/check.sh` pass
  - verified (2026-11-29 09:09+0100 by dell26/agent-1): CaptureParserTests has the >next cases, CaptureWebTests covers create (idempotent by id) and preview; cd server && ./gradlew check -> BUILD SUCCESSFUL; sh scripts/check.sh -> all checks passed (tfp, server, web 5023 tests, android)
- done by dell26/agent-1: `sh scripts/check.sh` passed in 109s on 2dfc74cfe; criteria verified 3/3
