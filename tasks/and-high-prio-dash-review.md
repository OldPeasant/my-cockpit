---
title: Android: High prio dashboard widget and weekly review block
status: todo
owner:
deps: [dash-review-high-prio-server,and-high-prio]
touches: [android/app/src/main/java/ch/sonensei/cockpit/dashboard,android/app/src/main/java/ch/sonensei/cockpit/review,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/dashboard,android/app/src/test/java/ch/sonensei/cockpit/review]
prio: 2
---
## Goal
Android: the "High prio" dashboard widget (SPEC.md §8.7) and the "High prio" block in weekly review step 6 (SPEC.md §8.6),
matching the web.

## Acceptance criteria
- [ ] Dashboard shows a "High prio" section after Today: open high-prio tasks (title, list, age), oldest flag first,
  tapping opens the task; empty state "No high-prio tasks"; respects the shared layout setting (hidden/order) like the
  other widgets
- [ ] Review step 6 starts with a "High prio" block: keep / unflag / done per task, then the existing part unchanged
- [ ] Reuses the badge from `and-high-prio`; tests for section (list, empty, failure) and review block;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
