# Sprint 51 Status (rolling)

## Goal
Blender parity (workflow polish): small operator/outliner/properties polish and decomposition.

## Landed
- **S51 plan:** created sprint plan/roadmap entry.
- **S51.1a:** added `view.toggle.orbit.lines` action and routed menu through `runActionById` (logged/repeatable).
- **S51.2a:** outliner parent/clear-parent actions update status bar.
- **S51.3a:** extracted `cleanupFrames`/`shortMsg` helpers into `UiUtils`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] Orbit-lines toggle appears in command search/log and repeats
- [ ] Outliner parent/clear-parent updates status bar
- [ ] Render failure/cleanup path still works

## Follow-ups (S52)
- More operator UX / adjustable-op coverage
- More outliner/properties parity polish
- Continue MainFrame/ViewportPanel decomposition
