# Sprint 39 Status (rolling)

## Goal (R1+E1)
Refactor/decompose hotspots and add small Blender-like UX/operator foundations (no behavior regressions).

## Landed
- **S39.1 (R1 MainFrame decomposition):** extracted `HierarchyActions`, `OutlinerController`, `ImportExportController`, `ObjectCommands` (hide/rename/duplicate/join/separate/delete/add-primitive/modifiers) and selection-context actions; `MainFrame` now delegates many responsibilities.
- **S39.2 (R1 ViewportPanel decomposition):** extracted `ViewportOverlay`, `ViewportTransformController` (Shift precision / Ctrl snap toggle drag policy + drag state), and `ViewportSelectionController` (box/circle/lasso selection logic).
- **S39.3 (R1 MeshOps/Test modularization, staged):** extracted `MeshSelectionOps`; extracted boolean kernel into `MeshBoolean` (entry + classification/ray + split helpers) with `MeshOps.booleanOp` delegator/API preserved. Started `SelfTest` split (`SelfTestIoRender`, `SelfTestAnimation`; `SelfTest` remains runner).
- **S39.4 (E1 UX/operator foundations):** F3 command search uses id-backed `AppAction` registry; added Repeat Last Action (F9), last-action status hint, and more command coverage (undo/redo/select/snap/frame).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] Outliner: select/rename/duplicate/delete/hide/unhide/reparent drag-drop, context actions
- [ ] Transform: G/R/S confirm/cancel, axis/plane, Shift precision, Ctrl snap toggle
- [ ] Selection: box/circle/lasso in object + edit modes; select all/invert/clear
- [ ] Command search (F3): filter by name/id, run action, F9 repeats last action
- [ ] Import/export: OBJ/STL/glTF/glb/scene open/save still work
- [ ] Boolean ops: union/difference/intersect on overlapping and touching coplanar cases

## Follow-ups (next sprint)
- Continue MainFrame/ViewportPanel extraction (materials/menu wiring, input handlers)
- Split remaining `SelfTest` groups (mesh ops/CSG/transform) 
- Real operator registry reuse for menus/keymap/MCP IDs (not just search list)
- Redo-last/operator-adjust panel (F9 Blender-style adjust, beyond repeat)
