# Sprint 39 — R1+E1 Architecture & UX Foundations

## Goal
Make the codebase easier to evolve toward Blender by reducing `MainFrame`/`ViewportPanel` coupling and adding Blender-like operator/redo-last foundations, without changing existing behavior.

## Scope (in)

### S39.1 (R1) MainFrame decomposition (no behavior change)
- Extract cohesive controllers/helpers from `MainFrame`:
  - `SceneCommands` / object actions (duplicate/delete/rename/join/parent/hide)
  - `ImportExportController` (OBJ/STL/glTF/scene load-save)
  - `OutlinerController` (refresh, selection sync, context menu actions wiring)
  - `MenuBuilder` / action registration (incremental)
- Keep `MainFrame` as composition root.
- No UI/behavior changes; `./build.sh` green after each extraction.

### S39.2 (R1) ViewportPanel decomposition (no behavior change)
- Extract:
  - `ViewportOverlayRenderer` (HUD/transform overlay/header)
  - `ViewportInputController` / key binding groups
  - `ViewportPickingService` / selection helpers
  - `TransformDragController` (precision/snap/drag state)
- Keep behavior identical.

### S39.3 (R1) MeshOps/Test modularization (safe)
- Split `MeshOps` into focused classes/packages (boolean/select/cleanup/topology) with thin delegators to preserve API.
- Split `SelfTest` into domain test classes + runner.

### S39.4 (E1) Operator/UX foundations
- Minimal operator registry (id, label, run, enabled/context) used by menus/keymap/MCP.
- Command search (`F3` / menu) over registered actions.
- Redo-last / operator options panel (F9) for last adjustable op (start with transform/primitive/mesh op params).
- Status/hint consistency pass.

## Out of scope
- Full BMesh/topology rewrite.
- Full Blender keymap parity.
- New rendering backend.

## Exit criteria
- `MainFrame`/`ViewportPanel` are significantly smaller and responsibility-split.
- `MeshOps`/SelfTest split without regressions.
- Operator search + redo-last MVP available.
- `./build.sh` green; docs/status updated.
