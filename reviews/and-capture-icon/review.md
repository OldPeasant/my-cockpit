# Code Review

Date: 2026-11-29

Task: and-capture-icon - Android: tray-with-arrow icon for the Capture button

Scope: commits of the task since base 8992d81504af0793e911dae758b85d871691ae0c through the final revision e66784056 (`git diff 8992d815..e66784056`); committed changes only. Second pass focused on the delta `git diff e26e6aee5..e66784056 -- android`. Working tree was clean at review time.

Requirements:
- tasks/and-capture-icon.md acceptance criteria 1-3
- AGENTS.md project notes (conventions, lint contract)
- Existing code conventions in android/app/src/main/java/ch/sonensei/cockpit/capture/entry

Git range:
- Branch: main
- HEAD: e66784056e7283085542cc33a91e99d4826a6a69
- Base/start: 8992d81504af0793e911dae758b85d871691ae0c
- Commits reviewed: 3 (16a7ff495 board-only; e26e6aee5 production change and first test; e66784056 two additional tests plus helper reports)

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of acceptance criteria

1. CaptureButton.kt: both placements (FloatingActionButton and IconButton) render the shared private `CaptureIcon`, which now draws `Icons.Outlined.MoveToInbox` (via `CaptureIconVector`). `Icons.Outlined.Add` is no longer imported in the file. Badge (`CaptureButtonTags.BADGE`, `badgeText`, cleared semantics), content descriptions (`R.string.capture_button` / `R.plurals.capture_button_pending`) and the FAB/ACTION test tags are unchanged; a new `ICON` tag plus a `CaptureIconKey` semantics property were added on the icon only. Met.
2. Other capture entry points checked:
   - Shell (ui/CockpitShell.kt:159, :165): only uses `CaptureButton(...)` in both placements, so it inherits the new icon.
   - Home-screen widget (capture/entry/CaptureWidget.kt:126): `R.drawable.ic_capture_inbox` (inbox outline), not a "+".
   - Quick-settings tile (AndroidManifest.xml, CaptureTileService): `android:icon="@drawable/ic_capture_inbox"`; CaptureTileService.kt sets no other icon.
   - App shortcut (res/xml/shortcuts.xml): `@drawable/ic_capture_inbox`.
   - Share entry / capture sheet (capture/share/CaptureSheet.kt, ShareActivity.kt): no Add icon (AttachFile, InsertDriveFile, Checklist and destination icons only).
   - Dashboard: no Add icon in dashboard/.
   - Remaining `Icons.Outlined.Add` uses (TaskCreate "Add to list" FAB, Projects, Bookmarks, Habits, Calendar editor, Contacts, Links, Passkeys) are those screens' own Add actions and keep their "+", as required.
   Met.
3. CaptureButtonTest.kt `both placements show the move-to-inbox icon, not a plus` renders both placements, finds the single icon node under each button tag in the unmerged tree, and asserts `CaptureIconKey == Icons.Outlined.MoveToInbox` and not `Icons.Outlined.Add`. The key is set from the same value passed to `Icon`, so this checks the vector actually drawn. Met. Gradle was not run in this review on request; the parent runs the suite.

## Delta review (e26e6aee5..e66784056)

Only `android/app/src/test/java/ch/sonensei/cockpit/capture/entry/CaptureButtonTest.kt` changed under android/ (plus reports under reviews/). No production code changed, so the production findings above still apply unchanged.

- `in the real shell every screen's capture button draws the move-to-inbox icon` (CaptureButtonTest.kt:139): navigates the real `CockpitShell` through every `CockpitDestination`, picks the expected button tag from the existing `OWN_FAB` set, asserts exactly one `ICON` node under it carrying `Icons.Outlined.MoveToInbox`, and that there is exactly one `ICON` node on screen overall. This strengthens criterion 3 by covering the shell integration path, not just the isolated `CaptureButtonContent`. It mirrors the pattern of the existing `every screen has exactly one capture button ...` test (same navController setup, same `OWN_FAB` source of truth), so it stays consistent with neighbouring tests.
- `the icon change keeps the badge and the description in both placements` (CaptureButtonTest.kt:159): asserts the FAB and ACTION content descriptions ("Capture to Inbox" / "Capture to Inbox, 5 to sync") and that exactly one badge exists, under the ACTION button (FAB has count 0). The assertions are behavioural and correct against the production code (badge only when count is above 0, description from the plural resource). It partly overlaps with existing description tests, but adds the both-placements-in-one-composition check, which is a reasonable regression guard for criterion 1 ("badge and description unchanged").
- All used APIs (`hasAnyAncestor`, `SemanticsMatcher.expectValue`, `onAllNodes(..., true)`, `NavHostController`, `rememberNavController`) were already imported by e26e6aee5; no new imports, dependencies or suppressions. No tests were removed or weakened.

No new findings from the delta.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Widget, tile and shortcut use a different capture glyph than the in-app button**
    - File: `android/app/src/main/res/drawable/ic_capture_inbox.xml:2`
    - Category: Quality
    - Problem: The in-app button now shows Material "Move to inbox" (tray with arrow), while the widget, quick-settings tile and launcher shortcut use `ic_capture_inbox`, the plain Material "inbox" outline (tray without arrow). Neither is a "+", so criterion 2 is satisfied; the two glyphs are just not identical.
    - Why it matters: The goal is a recognisable capture symbol; one glyph across all capture entry points would be a little more consistent. Optional, not required by the criteria.
    - Suggested fix: Optionally replace the path data in `ic_capture_inbox.xml` with the Material "move_to_inbox" outlined path (and update its comment), or leave as is and record the choice.

## Review conclusion

No material issues found.
