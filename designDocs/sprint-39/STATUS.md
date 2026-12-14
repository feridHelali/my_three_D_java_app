# Sprint 39 Status (rolling)

## Planned
- S39.1 MainFrame decomposition (continue)
- S39.2 ViewportPanel decomposition
- S39.3 MeshOps/Test modularization
- S39.4 Operator/UX foundations

## Landed
- **S39.1 (started):** extracted hierarchy selection actions from `MainFrame` into `HierarchyActions` (no behavior change).
- **S39.1b:** extracted outliner tree refresh + context menu + drag-drop parenting wiring into `OutlinerController` (MainFrame delegates; package-private wiring kept pragmatic).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
