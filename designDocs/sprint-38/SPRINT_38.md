# Sprint 38 — Transform Precision + Hierarchy/Boolean Polish

## Goal
Close the next high-value Blender-feel gaps after S37/S35 groundwork: make transform precision behavior intentional, make object hierarchy usable in daily workflows, and improve boolean correctness only where it can be made deterministic.

## Scope (in)
- **S38.1 Transform precision/snap policy (priority)**
  - Decide and document Shift behavior during modal transform:
    - Option A (Blender-like): `Shift` = precision (slow), `Ctrl` = snap toggle (current code uses Shift for snap invert).
    - Option B (compat): keep Shift as snap-invert, add separate precision modifier/key.
  - Implement chosen policy consistently in move/rotate/scale (mouse drag + numeric mode where applicable).
  - Update status bar/overlay hints and SelfTests for policy.

- **S38.2 Hierarchy UX polish**
  - Outliner drag-drop parenting (reparent with keep-world default).
  - Clear visual marker for Empty/placeholder objects (no mesh / empty mesh).
  - Parent/child selection helpers polish (select hierarchy/children already landed; add menu parity where useful).
  - Ensure duplicate/delete/hide/frame behave sensibly for hierarchies.

- **S38.3 Boolean coplanar policy (controlled, risky)**
  - Add tri-state classification for face probes: `INSIDE / OUTSIDE / ON_SURFACE`.
  - Define explicit coplanar policy per op (same/opposite normal, which side keeps face).
  - Add targeted SelfTests: identical cubes, touching coplanar faces, shared-face subtraction.
  - Keep safe-fail fallback; do not claim full CSG kernel.

- **S38.4 Hardening/docs**
  - SelfTests for precision policy and hierarchy operations.
  - Update `designDocs/sprint-37/STATUS.md` or create S38 status; update ROADMAP.
  - Manual smoke checklist (Win/Linux): transform precision, outliner parenting, glTF hierarchy import, boolean coplanar cases.

## Out of scope
- Full non-manifold boolean/CGAL-class CSG kernel.
- Full Blender parent types (bone/vertex/curve parenting).
- Drag-drop scene graph with constraints/collections.

## Exit criteria
- Transform precision behavior is documented and consistent (no hidden conflict with snap).
- Outliner parenting can be done via drag-drop (with undo and keep-world).
- Boolean coplanar cases covered by tests pass, or are explicitly safe-failed with no crashes/regressions.
- `./build.sh` green; docs/status updated.
