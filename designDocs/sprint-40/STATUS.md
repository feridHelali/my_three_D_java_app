# Sprint 40 Status (rolling)

## Goal (E1 continued)
Operator/redo-last foundations and continued decomposition toward Blender-like workflows.

## Landed
- **S40 plan:** created sprint plan/roadmap entry.
- **S40.1a:** command search shows action IDs (`label [id]`) and matches by name/id for discoverability.
- **S40.1b:** extracted central action registry provider (`AppActions.build`) reused by MainFrame/F3.
- **S40.1c:** added "List Action IDs" dialog (Help/menu/command registry) for discoverability/MCP-friendly reference.
- **S40.2a (MVP):** added `Adjust Last Action` (Shift+F9) and last-action ID tracking. MVP adjust supports re-picking primitive for last `add.*` action; other actions fall back to repeat.
- **S40.2b:** adjust-last supports more action families (`transform.proportional.radius`, snap grid/toggle, `animation.add.marker`); added `view.set.snap.grid` action.
- **S40.3a:** extracted `applyTransformActive` and `booleanOp` into `ObjectCommands` (MainFrame delegates).
- **S40.3b (cont.):** split half-edge/CSG and mesh-ops robustness self-tests into `SelfTestGeometry` (SelfTest runner unchanged).
- **S40.3c:** removed duplicate `joinSelectedObjects` implementation from MainFrame; Ctrl+J now delegates to `ObjectCommands.joinSelected()`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] F3 search finds actions by label/id; Enter runs action
- [ ] F9 repeats last action; Shift+F9 adjusts supported actions (add primitive / proportional radius / snap grid / marker)
- [ ] Help > List Action IDs shows id/label list
- [ ] Ctrl+J join still works (delegated path)
- [ ] Boolean/transform apply still work after extraction

## Follow-ups (S41)
- Real redo-last adjustable operator properties (per-op params, not prompt-only)
- Reuse action registry for menus/keymap/MCP command IDs
- Continue MainFrame/ViewportPanel/SelfTest decomposition
- Gizmo/transform parity and outliner polish
