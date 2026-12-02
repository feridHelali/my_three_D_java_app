# Proposed 3D-modelling features (Sprint 3+)

You said you can propose other features, incl. **oriented techniques** and **buildings**. Here are
concrete proposals, all **without shading/shadows/rendering**, pure-Java, and **not** a full
professional modelling tool.

## Clarifying "oriented techniques"

I read **"oriented techniques"** as **orientation** for modelling/transforms. Proposals:

### A. Transform orientation
- **`TransformOrientation`** enum: `GLOBAL`, `LOCAL`, `NORMAL`, `VIEW`, `CURSOR`. 
- Move/rotate/scale **relative to** chosen orientation. 
- **World vs local** toggle. 
- **Pivot**: object origin / selection center / 3D cursor / individual origins. 
- **Axis constraints** X/Y/Z (+ view). 

### B. Normal / face orientation
- **Flip normals**; **recalculate normals**. 
- **Orient faces consistently** (propagate winding across shared edges; boundary heuristics). 
- **Front/back** display hint (not shading). 
- **Align object to view**; **align object to active face**. 
- **Mesh orientation check** (report inconsistent faces). 

### C. Snapping & precision
- **Grid snap** (translate/scale); **angle snap** (15°/45°/90°; Sprint 2 scaffold); **increment**;
  **vertex/edge/face snap**; **snap invert**; **absolute grid**. 
- **Round to increments**. 

### D. Construction
- **3D cursor**; **cursor to selection**; **selection to cursor**; **cursor to origin**. 
- **Mirror** across axis + **weld seam**; **array**; **mirror + array** symmetry. 

---

## Building-oriented modelling

A lightweight **architectural** layer (still a mesh editor; no shading/shadows; no CAD-grade
constraints). 

### Building primitives (mesh generators; Z-up)
- **Wall** (length × height × thickness; optional segments). 
- **Floor** / **slab**. 
- **Roof** (flat / shed / gable / hip scaffold). 
- **Column** / **pillar**. 
- **Stairs** (step count/rise/run; straight scaffold). 
- **Door opening**; **window opening**; **Room** (4 walls + floor + optional ceiling). 
- **Fence** scaffold. 

### Building operations (use existing mesh ops; no shading)
- **Extrude wall** from a base edge / rectangle. 
- **Inset** for **window/door** openings (inset + extrude cut scaffold). 
- **Wall thickness** (inset/offset; or mirror + merge). 
- **Floor from outline**. 
- **Roof from wall top** scaffold. 
- **Repeat** floor/module (**array**). 
- **Mirror** symmetry. 
- **Grid-snap** building. 
- **Profile extrude** (extrude a 2D profile along a path; scaffold). 
- **Knife** (cut) scaffold. 

### What we won't do
No shading/shadows/materials; no rendering; no full architectural CAD; no constraints solver; no
auto-room detection; no lighting. 

---

## Proposed sequencing

- **S03 (this sprint):** element mode + orientation core + building-oriented scaffolds. 
- **S04:** bevel/loop-cut/extrude variants/Catmull-Clark. 
- **S05:** half-edge + boolean + robust kernel. 
