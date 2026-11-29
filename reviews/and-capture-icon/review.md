# Code Review

Date: 2026-11-29

Task: and-capture-icon - Android: tray-with-arrow icon for the Capture button

Scope: commits of the task since base 8992d81504af0793e911dae758b85d871691ae0c (`git diff 8992d815..HEAD`); committed changes only. The uncommitted edit to CaptureButtonTest.kt in the working tree (concurrent test-writer) is not part of this review.

Requirements:
- tasks/and-capture-icon.md acceptance criteria 1-3
- AGENTS.md project notes (conventions, lint contract)
- Existing code conventions in android/app/src/main/java/ch/sonensei/cockpit/capture/entry

Git range:
- Branch: main
- HEAD: e26e6aee58cc083596570b5e1461775bae4c9ff0 (task commit, rebased from 82fce4464 with an identical android diff; the other commit in range, 16a7ff495, only touches tasks/)
- Base/start: 8992d81504af0793e911dae758b85d871691ae0c
- Commits reviewed: 2 (1 code commit, 1 board-only commit)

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
3. CaptureButtonTest.kt adds `both placements show the move-to-inbox icon, not a plus`: renders both placements, finds the single icon node under each button tag in the unmerged tree, and asserts `CaptureIconKey == Icons.Outlined.MoveToInbox` and not `Icons.Outlined.Add`. This checks the actual vector drawn (the key is set from the same value passed to `Icon`), in both placements, including with a badge. Existing badge/description tests are untouched. Per the parent agent, ktlintCheck, lintDebug and CaptureButtonTest pass; Gradle was not run in this review on request.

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
