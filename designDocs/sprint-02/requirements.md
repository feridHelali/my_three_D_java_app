# Sprint 2 Requirements

## Rotation control
- **FR-ROT-1:** Rotate selected object(s); produces `TransformCommand`; undo/redo.
- **FR-ROT-2:** Principal-axis constraints X/Y/Z; free; view-axis scaffold.
- **FR-ROT-3:** Pivot: object origin; selection center; world origin; (cursor scaffold).
- **FR-ROT-4:** **Snapping** to increment (default 15°); snap invert modifier scaffold; numeric
  entry scaffold. 
- **FR-ROT-5:** `RotationController` pure-Java; testable; no AWT in core. 

## Contextual mouse button
- **FR-CMB-1:** `ContextualMouseButton` policy decides which `MouseButton` starts rotation. 
- **FR-CMB-2:** `startsRotation(button, ctx)`. 
- **FR-CMB-3:** `rotationTarget(ctx) -> RotationTarget{VIEW,OBJECT,ELEMENT,NONE}`. 
- **FR-CMB-4:** `MouseContext`: hasSelection, overSelectedObject, overGizmo, overEmptySpace,
  editMode, rotateToolActive, snapHeld, activeButton. 
- **FR-CMB-5:** Configurable mapping; sensible **Blender-style defaults**; no hard-coded button. 
- **FR-CMB-6:** View-orbit vs object-rotate chosen by context; preserves Sprint-1 orbit fallback. 

## Transform tools (object mode)
- **FR-TOOL-MOVE/SCALE/ROTATE** scaffolds filled; `ToolManager`. 
- **FR-SHORTCUT** G/R/S; X/Y/Z; Shift snap invert (scaffold). 

## Non-functional
- Pure JDK 17; no external deps; core no AWT/Swing; deterministic; `-Xlint:all -Werror`. 
- **No shading/shadows.** 

## Out of scope
Element-mode (S03); boolean (S05); gizmo rendering polish; physics; shading/shadows.
