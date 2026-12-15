# Sprint 43 Status (rolling)

## Goal
Blender parity (next): operator adjust coverage, small UX polish, decomposition.

## Landed
- **S43 plan:** created sprint plan/roadmap entry.
- **S43.1a:** adjust-last param capture/replay for mesh Merge by Distance (`mesh.merge_by_distance`).
- **S43.1b:** adjust-last param capture/replay for Weld, Shrink/Fatten, Decimate mesh ops.
- **S43.2a:** viewport overlay/status bar show hidden state for active object.
- **S43.3a:** split basic math/primitive/mesh/undo self-tests into `SelfTestBasics`.
- **S43.3b:** split IO/import/export self-test into `SelfTestIoRender`.
- **S43.3c:** split Sprint 28 control/render/edit-selection self-tests into `SelfTestSprint28`.
- **S43.3d:** split gizmo/elements/sprint5 tests into `SelfTestScene` (SelfTest runner now mostly delegators).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] Shift+F9 adjusts merge-by-distance/weld/shrink-fatten/decimate with prefilled values
- [ ] Hidden active object shows `Hidden`/`HIDDEN` in status and viewport overlay

## Follow-ups (S44)
- More operator-adjust coverage / better last-op UI
- Outliner/property polish (parent field, visibility affordances)
- Continue MainFrame/ViewportPanel decomposition
