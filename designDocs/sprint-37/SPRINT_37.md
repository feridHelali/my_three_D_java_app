# Sprint 37 — Blender Feel MVP+ (Big Sprint)

## Goal
Make the editor feel meaningfully closer to Blender in daily mesh-editing workflows, while keeping the project's narrow scope: pure JDK 17, no shading/shadows/render-pipeline expansion, deterministic mesh ops, and MVP-but-solid UX.

## Why this sprint
Sprints 1-36 delivered a capable wireframe mesh editor (primitives, edit mode, modifiers, animation, MCP, glTF/OBJ/STL, basic render). The biggest remaining gap is *workflow feel*: modal transform feedback, selection parity, discoverable commands, and small but frequent Blender habits.

## Sub-sprints

### S37.1 — Modal Transform UX (Blender feel)
**Scope**
- Rich status hints during active transform (mode, axis, snap, numeric buffer, confirm/cancel hint).
- Show transform mode/axis/numeric in viewport overlay while transforming.
- Improve numeric input flow for transforms (visible buffer, backspace, minus, decimals, Enter apply, Esc cancel).
- Axis constraint toggles during transform (X/Y/Z; same key toggles off) with clear status.
- Confirm with LMB/Enter, cancel with RMB/Esc (consistent).

**Exit criteria**
- G/R/S shows live mode + axis + numeric value in status/overlay.
- Numeric entry works for object transforms and element transforms (axis-constrained MVP).
- Cancel restores state; confirm produces single undo step.

### S37.2 — Selection & Edit Workflow Parity
**Scope**
- A toggle select all/none in object + edit mode (context aware).
- Ctrl+I invert selection (object/edit).
- Ctrl+L select linked, Ctrl+= grow, Ctrl+- shrink (already present; expose consistently in menus/status).
- Alt+A deselect all shortcut.
- Delete menu (X/Delete) with context-aware options (object/delete, vertices/edges/faces in edit mode) and cleaner defaults.
- Select menu polish: expose loop/ring/linked/sharp/grow/shrink/invert.

**Exit criteria**
- Common Blender selection shortcuts behave predictably.
- Delete flow is context-aware and undoable.

### S37.3 — Scene & Object MVP Enhancements
**Scope**
- Apply transforms (Location/Rotation/Scale/All) verified and easy to reach.
- Origin helpers: Origin to Geometry, Origin to Cursor (MVP), Geometry to Origin.
- Shade Smooth / Flat quick toggles (object and menu) with clear state.
- Duplicate (Shift+D) places object and immediately enters move/grab (Blender-like) MVP.
- Join (Ctrl+J) and Separate (P) discoverability/polish.

**Exit criteria**
- Object menu covers common Blender operations.
- Apply/Origin operations are undoable and do not corrupt meshes.

### S37.4 — Viewport/UI Polish
**Scope**
- Improve viewport header/status: show object name, vert/edge/face counts, selection counts, tool.
- Outliner quick actions: visibility toggle, active highlight, rename (F2) discoverability.
- Add-mesh menu/toolbar parity (Shift+A) labels and categories.
- Properties panel: transform editable fields + apply buttons (MVP).
- Snap toggle visible (Shift+Tab) with on-screen indicator.

**Exit criteria**
- New users can discover core actions without hunting.
- UI state reflects scene/edit/selection state after each command.

### S37.5 — Hardening, Tests, Docs
**Scope**
- Add/adjust SelfTest coverage for mesh ops/commands touched (selection ops, apply transform, origin, delete behavior where pure).
- Manual smoke checklist in sprint doc.
- Update GAP_ANALYSIS and ROADMAP status notes.
- Keep build green (`./build.sh`).

**Exit criteria**
- `./build.sh` passes (lint + SelfTest).
- Sprint doc lists what landed and what is deferred.

## Deferred (not this sprint)
- Full Blender modifier parity / node materials / UV editor.
- Full CSG boolean robustness.
- glTF animation import/export completeness.
- GPU/render pipeline.

## Manual smoke checklist
- G/R/S on object: move mouse, press X/Y/Z, type number, Enter confirms, Esc cancels.
- G/R/S in edit mode on selected verts: axis + numeric works, undo restores.
- A toggles select all/none; Ctrl+I inverts; Ctrl+L selects linked; Ctrl+= / Ctrl+- grow/shrink.
- X deletes object in object mode; in edit mode offers vertex/edge/face delete.
- Shift+D duplicates and enters grab.
- Apply Location/Rotation/Scale updates transform; mesh stays correct.
- Origin to Geometry keeps object visually in place.

## Landed (MVP pass)

### S37.1 — Modal Transform UX
- [x] Status bar now shows transform mode, axis constraint, SNAP, numeric value, and confirm/cancel hint while transforming.
- [x] Viewport bottom overlay shows active transform (mode/axis/value/snap/proportional radius) during G/R/S.
- [x] Axis constraint toggles off when pressing the same axis again (X/Y/Z) during transform/knife.
- [x] Cancel/axis changes refresh status bar (`onChange`).

### S37.2 — Selection & Edit Workflow
- [x] Verified existing: A toggle select all/none, Alt+A deselect, Ctrl+I invert, Ctrl+L select linked, Ctrl+= / Ctrl+- grow/shrink, X delete context-aware.
- [x] Select menu already exposes linked/loop/sharp/random/non-manifold/boundary.

### S37.3 — Scene & Object MVP Enhancements
- [x] Shift+D duplicate now enters Grab immediately after duplication (Blender-like placement flow).
- [x] Verified existing: Apply Location/Rotation/Scale/All, Origin to Geometry/Cursor, Shade Smooth/Flat.

### S37.4 — Viewport/UI Polish
- [x] Status/overlay give clearer transform feedback.
- [x] Existing viewport header shows view/orientation/pivot and object stats.

### S37.5 — Hardening
- [x] `./build.sh` passes (`ALL SELF-TESTS PASSED`, 394 passed / 0 failed).

## Next pass (follow-up)
- Mouse-confirm transform with LMB click (explicit click-to-confirm state machine) and RMB-cancel during modal transform.
- Make numeric entry visible during drag for element-mode transforms consistently.
- Add "Frame Selected" shortcut (`.` / Numpad .) and `Shift+C` cursor-to-origin in viewport.
- Object-mode delete confirmation option / undo naming polish.
- More SelfTest coverage for new command flows (duplicate+grab cancel safety, axis toggle state).

### S37.1/S37.4 follow-up (continued)
- [x] Numeric input during transform/slide now refreshes status bar live (onChange on key typed/backspace).
- [x] `Shift+Tab` toggles snap (in addition to Shift+S) and refreshes status.
- [x] `Home` frames all; `Numpad .` (`DECIMAL`) frames selected (in addition to `.` / `F` behavior).

### Continued passes (synced)
- [x] Live numeric preview for object-mode and element-mode G/R/S (session preview + commit path).
- [x] Numeric buffer backspace/empty reset restores original preview state.
- [x] `Alt+G/R/S` clear location/rotation/scale (object mode, undoable).
- [x] Plane constraint for Grab (`Shift+X/Y/Z`, viewport/status/overlay feedback).
- [x] Guarded Delete/Tab/1/2/3 during active transform/slide.
- [x] Viewport undo/redo bindings (`Ctrl+Z`, `Ctrl+Shift+Z`, `Ctrl+Y`).
- [x] Proportional edit toggle (`O`), idle `Z` wireframe-overlay toggle.
- [x] Status bar shows selected/total object count.
- [x] SelfTest coverage added for numeric preview (`401 passed / 0 failed`).
