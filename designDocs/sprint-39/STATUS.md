# Sprint 39 Status (rolling)

## Planned
- S39.1 MainFrame decomposition (continue)
- S39.2 ViewportPanel decomposition (continue)
- S39.3 MeshOps/Test modularization (continue)
- S39.4 Operator/UX foundations (continue)

## Landed
- **S39.1 (started):** extracted hierarchy selection actions from `MainFrame` into `HierarchyActions` (no behavior change).
- **S39.1b:** extracted outliner tree refresh + context menu + drag-drop parenting wiring into `OutlinerController` (MainFrame delegates; package-private wiring kept pragmatic).
- **S39.1c:** extracted scene load/save + OBJ/STL/glTF import/export actions into `ImportExportController` (MainFrame delegates). glTF scene import now reapplies parent links by name.
- **S39.1d:** extracted hide/rename/duplicate object actions into `ObjectCommands` (MainFrame delegates).
- **S39.1e:** extracted join/separate/delete-selected object commands into `ObjectCommands` (MainFrame delegates).
- **S39.1f:** extracted add-primitive + modifier add/manage actions into `ObjectCommands` (MainFrame delegates).
- **S39.1g:** extracted select-all/clear/invert selection-context actions into `HierarchyActions` (MainFrame delegates).
- **S39.2a:** extracted viewport HUD/overlay painting from `ViewportPanel` into `ViewportOverlay` (no behavior change; package-private field access for now).
- **S39.2b:** extracted transform drag policy/state application into `ViewportTransformController` (Shift precision / Ctrl snap toggle) with `DragState`; `ViewportPanel` delegates.
- **S39.2c:** extracted box/circle/lasso selection logic into `ViewportSelectionController` (delegators in `ViewportPanel`).
- **S39.3a (started):** extracted selection ops (`growSelection`/`shrinkSelection`/`selectLinked`) into `MeshSelectionOps` with `MeshOps` delegators.
- **S39.3b (started):** extracted `booleanOp` entry point into `MeshBoolean` (delegator in `MeshOps`); boolean helper methods made package-private for staged extraction.
- **S39.3c:** moved boolean classification/ray helpers (`PointClass`, classify/pointInside/ray/edge distance) into `MeshBoolean`.
- **S39.3d:** moved remaining boolean split helpers (`pointInTri`, seg-plane intersect, tri split, pair/plane split passes) into `MeshBoolean`. `MeshOps` keeps API delegator/enum.
- **S39.3e (started):** split IO/render and animation/MCP/atoms test blocks into `SelfTestIoRender` and `SelfTestAnimation` (SelfTest remains runner/entrypoint; helpers package-private).
- **S39.4a (started):** command-action registry helper (`buildCommandActions`) reused by command search; added **Repeat Last Action (F9)** MVP and menu/binding.
- **S39.4b:** added `AppAction` (id/label/run) and converted command registry to id-backed actions; F3 search matches label/id; added a few common actions (undo/redo/repeat/hide).
- **S39.4c:** command discoverability polish (status bar shows last action, more id-backed actions including select/snap).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
