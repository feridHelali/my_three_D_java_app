# Sprint 50 Status (rolling)

## Goal
Blender parity (workflow polish): small operator/outliner/properties polish and decomposition.

## Landed
- **S50 plan:** created sprint plan/roadmap entry.
- **S50.1a:** command search (F3) now routes through `runActionById` (consistent last-action/log recording).
- **S50.2a:** outliner Hide/Unhide updates status bar.
- **S50.3a:** moved `showQuickAddMenu` to `ObjectCommands`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] F3 command search records last action/operator log
- [ ] Outliner hide/unhide updates status bar
- [ ] Quick Add menu still works

## Follow-ups (S51)
- More operator UX / adjustable-op coverage
- More outliner/properties parity polish
- Continue MainFrame/ViewportPanel decomposition
