# Sprint 37 Status (rolling)

## Landed (pushed)
- **Transform UX (S37.1/S37.3):** live mode/axis/plane/snap/numeric overlay + status hints, axis toggle, plane constraint (Grab/Scale), numeric preview (object+element), empty/invalid numeric reset, confirm/cancel flow, transform overlay in viewport.
- **Workflow/parity (S37.1/S37.2):** duplicate-then-grab (`Shift+D`), clear transforms (`Alt+G/R/S`), hide/unhide (`H/Alt+H/Shift+H`), box select add/subtract, circle select MVP (`C`), lasso select MVP (`Shift+J`), select linked (`L/Ctrl+L`), grow/shrink (`Ctrl+=/-`, `Ctrl+Numpad +/-`), numpad view presets, Shift+A add popup, delete all selected objects in object mode.
- **Selection/object polish:** frame selected after primitive add, frame+select after OBJ/STL/glTF import, apply animation frame after scene load/restore, active selection ensured after scene load, unique object names on `addMesh`, consistent selection after delete active.
- **UI/properties (S37.4):** status shows sel/total + edit V/E/F selected counts, transform readout + editable Pos/Rot/Scale fields + Apply, modifier stack list controls (toggle/remove/up/down/apply all), hidden/modifier/keyframe markers in outliner, snap/header hints, outliner context menu (rename/duplicate/delete/hide/hide others/unhide/frame).
- **Snap/origin actions:** View > Snap menu (selection to grid/cursor, cursor to selected/world origin), Object > Origin includes Geometry to Origin; Selection to Cursor applies to all selected objects (object mode).
- **S35 glTF (landed in parallel):** export vertex normals, animation TRS import/export MVP, embedded texture import hardening, preserve top-level TRS on import, preserve flattened world transforms for nested nodes via decomposition+bake fallback, import applies frame 0, `.gltf/.glb` extension ensured.
- **S34 robustness (landed in parallel):** bevel/knife invalid-input guards, boolean oblique-ray inside test, degenerate-face skip, disjoint AABB fast path, safe-fail empty-result handling, QEM-lite decimate cleanup, edge-bevel MVP mode, boolean plane-split + conservative tri-tri straddle segment split with caps/safe-fail, boolean input weld/clean, boolean kernel sanity/disjoint SelfTests.
- **Hardening:** guards during active transform for disruptive commands, duplicate copies animation track (undoable), timeline fps/frameCount spinner sync.

## S35 hierarchy groundwork (landed)
- `SceneObject` parent/child links + `modelMatrix()` parent composition + `setParent(..., keepWorld)`.
- `Transform.fromMatrix()` decomposition (safe-fail on shear/zero scale).
- glTF export emits node children/root hierarchy from parent links.
- glTF import sets parent links for mesh-bearing nodes (keeps legacy flatten when no mesh-bearing ancestor; folds intermediate non-mesh node transforms into local relative transform).
- SceneIO v3 persists parent index links (backward compatible load).
- Outliner shows nested parent/child hierarchy.
- Object > Parent: Set Parent to Active / Clear Parent (keep transform, undoable).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 458 passed / 0 failed).

## Remaining
- **S37.1b:** finer precision modifier (Shift) behavior vs snap-invert policy decision; orientation/pivot parity in numeric/plane modes.
- **S37.2b:** select similar/more-less parity; lasso/circle refinement.
- **S37.4b:** richer modifier-parameter editing, more outliner actions (collections/grouping groundwork).
- **S35 follow-up:** outliner drag-drop parenting and broader hierarchy UX/polish (empty-node glTF parents now imported as placeholders).
- **S34 follow-up:** coplanar-face handling / more robust boolean classification (risky; kernel remains conservative MVP).
- **S37.5b:** more command-flow tests, manual smoke pass on Win/Linux.
