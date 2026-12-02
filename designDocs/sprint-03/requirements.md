# Sprint 3 Requirements

## Element mode
- **FR-EM-1:** `EditMode.EDIT`. 
- **FR-EM-2:** select vertex / edge / face; hover; multi-select; selection mode; convert. 
- **FR-EM-3:** element transforms. 
- **FR-EM-4:** element-level ops. 

## Orientation techniques
- **FR-OR-1:** `TransformOrientation`. 
- **FR-OR-2:** flip normals; recalc normals; orient faces (consistent). 
- **FR-OR-3:** align-to-view; align-to-face. 
- **FR-OR-4:** snapping. 
- **FR-OR-5:** pivot. 
- **FR-OR-6:** world vs local. 

## Building-oriented modelling (proposed)
- **FR-BLD-1:** grid snap. 
- **FR-BLD-2:** wall/floor/roof/column/stairs/door/window/room. 
- **FR-BLD-3:** extrude walls; inset windows/doors. 
- **FR-BLD-4:** mirror/array. 
- **FR-BLD-5:** profile extrude. 
- **FR-BLD-6:** knife scaffold. 

## Non-functional
Pure JDK 17; no shading/shadows; core no AWT; deterministic; `-Xlint:all -Werror`. 

## Out of scope
S05 half-edge/boolean; robust non-manifold; shading; rendering; full architectural CAD.
