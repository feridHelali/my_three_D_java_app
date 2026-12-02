# Sprint 4 Requirements

## Right-button world orbit
- **FR-RMB-1:** right-drag orbits world. 
- **FR-RMB-2:** left=select/transform; middle=pan; wheel=zoom. 

## 3-axis gizmo
- **FR-GZ-1:** three arrows X/Y/Z + center. 
- **FR-GZ-2:** command movement/rotation/scaling. 
- **FR-GZ-3:** Blender-style; **left corner** (`TOP_LEFT` default). 
- **FR-GZ-4:** `Gizmo.Mode`; `Corner`; `hitTest`. 

## Element commands
- **FR-EL-1:** `ElementMode` VERTEX/EDGE/FACE. 
- **FR-EL-2:** `ElementPicker`. 
- **FR-EL-3:** commands on selected **vertices/edges/faces**. 
- **FR-EL-4:** **hole** = boundary loop; `fillHole`. 

## Orientation
- **FR-OR-1:** `TransformOrientation`. 
- **FR-OR-2:** orient/flip/recalc normals. 
- **FR-OR-3:** align; snapping; pivot; world/local. 

## Building-oriented
- **FR-BLD-1..** `BuildingPrimitives`. 

## Non-functional
Pure JDK 17; no shading/shadows; `-Xlint:all -Werror`. 

## Out of scope
full gizmo drag; half-edge; boolean; shading; rendering; full CAD.
