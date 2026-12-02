# Requirements — Sprint 1

## 1. Product context & persona

**Product:** `three_d_java`, a minimal Blender-style 3D **mesh** editor in pure Java.

**Persona — "Mesh Designer":** a hobbyist/indie developer or 3D-curious engineer who wants to
*build simple 3D meshes from primitives*, tweak them with a few enhancement operations, and export
them — **without** a shading system, shadows, rendering pipeline, or a full professional modelling
suite. They run on a stock JDK 17 desktop (Linux/macOS/Windows).

**Mimicking Blender — what we copy:** Z-up coordinate system; CCW front-face winding; grid + RGB
axis gizmo; primitive names & defaults (Cube, UV Sphere, Ico Sphere, Cylinder, Cone, Torus, Plane,
Circle, Grid); shortcuts (G/R/S, Tab, Ctrl+Z/Ctrl+Y); object-vs-edit-mode *concept*; undo/redo;
OBJ interop. **What we deliberately skip:** see [Out of scope](#out-of-scope).

## 2. Functional requirements

Priority: **M** = must (Sprint 1), **S** = should, **C** = could, **W** = won't (this sprint).
Each maps to stories in [backlog.md](backlog.md).

### 2.1 Application & project
- **FR-APP-1 (M):** Runs on stock JDK 17 as a Swing desktop app; no external runtime dependencies.
- **FR-APP-2 (M):** `javac` build with no Maven/Gradle required; `build.sh`; optional `pom.xml`.
- **FR-APP-3 (S):** Window title, menu bar, toolbar, main viewport, outliner; clean exit.
- **FR-APP-4 (C):** Preferences persisted locally. **(W this sprint.)**

### 2.2 3D math
- **FR-MATH-1 (M):** Immutable `Vec3` (+`Vec2`,`Vec4`): add/sub/scale, dot, cross, length,
  normalize, lerp, rotate (axis-angle), min/max, distance.
- **FR-MATH-2 (M):** `Mat4` column-major: identity, translation, scaling, rotation(axis,angle),
  `multiply`, `transformPoint`, `transform`, perspective, orthographic, `lookAt`.
- **FR-MATH-3 (M):** `Bounds` (AABB): include, center, size, radius, empty; `Ray`.
- **FR-MATH-4 (M):** Constants; epsilon helpers; clamp/lerp. **Z-up.**

### 2.3 Mesh data model
- **FR-MESH-1 (M):** `Mesh` = shared `Vertex` list + ordered `Face` (n-gon `int[]`, CCW) + rebuilt
  `Edge` list; ids stable within a rebuild.
- **FR-MESH-2 (M):** Vertex `position`, `normal`, `selected`; Face `normal`, `center`, `selected`;
  Edge `a`,`b`,`f0`,`f1`,`selected`,`isBoundary`.
- **FR-MESH-3 (M):** `rebuild()` renumbers, rebuilds edges (`edgeKey`), recomputes normals
  (Newell face normals + accumulated vertex normals).
- **FR-MESH-4 (M):** `copy()`, `clear`, `bounds`, transform (`translate`/`rotate`/`scale`/
  `transform(Mat4)`).
- **FR-MESH-5 (M):** Units = 1.0; no enforced real-world scale; finite checks. 

### 2.4 Primitives ("Add" menu; Blender names + defaults)
- **FR-PRIM-1 (M):** **Cube** (size 2.0) — 8 verts / 6 quads / 12 edges.
- **FR-PRIM-2 (M):** **Box** (w/h/d) variant.
- **FR-PRIM-3 (M):** **Plane** (size 2.0; subdivisions X/Y) on XY.
- **FR-PRIM-4 (M):** **Circle** (radius 1.0; segments; fill flag) on XY.
- **FR-PRIM-5 (M):** **UV Sphere** (radius 1.0; segments; rings; Z-up poles).
- **FR-PRIM-6 (M):** **Ico Sphere** (radius 1.0; subdivisions; projected to sphere).
- **FR-PRIM-7 (M):** **Cylinder** (radius 1.0; height 2.0; segments; caps) along Z.
- **FR-PRIM-8 (M):** **Cone** (radius 1.0; height 2.0; segments; cap) along Z.
- **FR-PRIM-9 (M):** **Torus** (major 1.0; minor 0.25; major/minor segments) on XY.
- **FR-PRIM-10 (M):** **Grid** (size; subdivisions) on XY. 
- **FR-PRIM-11 (M):** All primitives centered at origin; `PrimitiveType` enum; `PrimitiveFactory`.
- **FR-PRIM-12 (M):** Primitives are pure-Java generated meshes; no external asset files.

### 2.5 Mesh-enhancement operations ("Mesh" menu) — `MeshOps`
Scaffold-grade correctness; robustness deferred. Each is a `Command` for undo and rebuilds topology
+ normals. All operate on the whole mesh or a chosen face in Sprint 1; element-mode selection is S2.
- **FR-OP-EXTRUDE (M):** **Extrude Face** — move cap out along face normal `distance`, create side
  quads. 
- **FR-OP-INSET (M):** **Inset Face** — inner face + connecting ring, `amount`. 
- **FR-OP-SUBDIVIDE (M):** **Subdivide (linear)** — each n-gon → n quads via edge midpoints +
  face center; verts `V + E + F`. 
- **FR-OP-TRIANGULATE (M):** **Triangulate** — n-gon → n−2 triangles (fan). 
- **FR-OP-FLIP (M):** **Flip Normals** — reverse winding. 
- **FR-OP-RECALC (M):** **Recalculate Normals**. 
- **FR-OP-MIRROR (M):** **Mirror** across X/Y/Z; optional weld seam. 
- **FR-OP-ARRAY (M):** **Array** — N copies; offset translation (and matrix-step variant). 
- **FR-OP-WELD (M):** **Merge / Weld by distance** (`epsilon`); drop degenerate faces. 
- **FR-OP-MERGE (S):** **Merge meshes** combine. 
- **FR-OP-EXTRUDE-EDGE/VERTEX (W→S2):** edge/vertex extrude. 
- **FR-OP-BEVEL (W→S2):** bevel. 
- **FR-OP-LOOPCUT (W→S2):** loop cut. 
- **FR-OP-BOOLEAN (W→S2):** CSG union/subtract/intersect. 
- **FR-OP-SMOOTH-SUBDIV (W→S2):** Catmull-Clark.

### 2.6 Scene & object model
- **FR-SCENE-1 (M):** `Scene` list of `SceneObject`; add/remove; active; world bounds.
- **FR-SCENE-2 (M):** `SceneObject`: name, mesh, `Transform`, visible, selected; `modelMatrix`.
- **FR-SCENE-3 (M):** `Transform`: position, rotation (XYZ euler, radians), scale; `toMatrix` =
  T·R·S. 
- **FR-SCENE-4 (M):** `Camera` (see 2.7). 
- **FR-SCENE-5 (M):** Object-mode vs edit-mode flag (scaffold; element editing S2). 

### 2.7 Camera & viewport (no shading/shadows)
- **FR-CAM-1 (M):** Orbit/tumble around target (yaw/pitch), **pan**, **zoom** (dolly); distance;
  clamp pitch.
- **FR-CAM-2 (M):** **Perspective** + **orthographic**; `fovY`; near/far; `lookAt`.
- **FR-CAM-3 (M):** **Frame** selection / **frame all** (fit `Bounds`). 
- **FR-CAM-4 (M):** Z-up; default Blender-like 3/4 view. 
- **FR-RENDER-1 (M):** **Wireframe** rendering; no shading; no shadows; no materials; no lights.
- **FR-RENDER-2 (M):** **Grid** on XY (Z=0); **RGB axes** (X red, Y green, Z blue); origin.
- **FR-RENDER-3 (M):** Selection highlight (object + element); vertex/edge markers.
- **FR-RENDER-4 (S):** Optional **unlit flat fill** toggle (no shading); never shadows.
- **FR-RENDER-5 (M):** Software projection world→view→clip→NDC→screen; skip `w<=0`; resize handling.
- **FR-RENDER-6 (S):** Antialiasing; background color. 

### 2.8 Picking / selection
- **FR-SEL-1 (M):** Click to select object (screen-space triangle test; nearest depth).
- **FR-SEL-2 (M):** Select none / select all; clear selection.
- **FR-SEL-3 (S):** Box select. **(W→S2.)**
- **FR-SEL-4 (W→S2):** Element selection modes: vertex / edge / face. 

### 2.9 Undo / redo — command stack
- **FR-UNDO-1 (M):** `Command` `execute`/`undo`; `CommandStack` push/undo/redo; redo cleared on new.
- **FR-UNDO-2 (M):** Commands: AddPrimitive, RemoveObject, Transform, MeshEdit (snapshot).
- **FR-UNDO-3 (M):** Ctrl+Z / Ctrl+Y (+Ctrl+Shift+Z) shortcuts. 
- **FR-UNDO-4 (S):** Edit menu Undo/Redo with names. 

### 2.10 Tools (scaffold)
- **FR-TOOL-1 (M):** `Tool` interface + `ToolManager`; compiling skeletons. 
- **FR-TOOL-2 (S):** Select; Move (G); Rotate (R); Scale (S); Extrude; Inset; Subdivide. 
- **FR-TOOL-3 (W→S2):** Full interactive gizmos, snapping, axis constraints. 

### 2.11 IO / interop
- **FR-IO-1 (M):** **OBJ export** (`v`/`f`, 1-indexed, `o name`, `g`). 
- **FR-IO-2 (S):** **OBJ import** scaffold (v/f/o). 
- **FR-IO-3 (W→S2):** Native scene save/load; STL; glTF; image export. 

### 2.12 UI scaffold (Swing)
- **FR-UI-1 (M):** `Main`, `MainFrame`, `ViewportPanel`. 
- **FR-UI-2 (M):** Menus File/Edit/Add/Mesh/View; toolbar; simple outliner `JList`. 
- **FR-UI-3 (M):** Mouse: left-drag orbit, middle/shift-drag pan, wheel zoom, click select.
- **FR-UI-4 (S):** Keyboard shortcuts (G/R/S, Tab, Ctrl+Z/Y, Ctrl+S, F frame, A select all, X delete,
  Shift+A add). 

## 3. Non-functional requirements

- **NFR-1 Pure JDK 17:** no external libraries; only `java.*` / `javax.swing`. Compiles with
  `javac -Xlint -Werror`. 
- **NFR-2 Determinism:** primitives + ops deterministic; no `Random` in core. 
- **NFR-3 Testability:** core is UI-independent; headless `SelfTest`; no `Graphics` in mesh/scene. 
- **NFR-4 Performance (scaffold target):** smooth orbit/wireframe for meshes ≤ ~50k verts on a
  2018+ laptop; O(V+E+F) render; avoid per-frame allocations where easy. 
- **NFR-5 Robustness:** guard `w=0`, empty mesh, degenerate faces; finite checks; never crash on
  empty scene. 
- **NFR-6 Portability:** no OS-specific paths; no native code. 
- **NFR-7 **No shading/shadows:** no shader pipeline; no light/material/shadow concepts in core.** 
- **NFR-8 Maintainability:** small single-purpose classes; immutable `Vec*`; `rebuild()` invariant;
  clear package layering (math ← mesh ← scene ← edit ← render ← app). 
- **NFR-9 Licensing:** generated meshes are original; no bundled third-party assets. 
- **NFR-10 Documentation:** README + this sprint set; Javadoc on public API. 

## 4. Out of scope

Explicitly **not** in Sprint 1 (and for this product scope generally unless re-scoped):

**Rendering / shading / shadows (user exclusion):**
- Shading of any kind; flat-shading is optional-unlit only; **no shadows**; no lights; no materials;
  no shaders; no render-to-texture; no rendering pipeline; no raytracing; no OpenGL/Vulkan/JavaFX.

**Full professional modelling tool (user exclusion):**
- No UV unwrapping / texturing; no rigging/armatures/skinning; no animation/keyframes; no sculpting;
  no modifier stack; no curves/NURBS/metaballs; no Grease Pencil; no physics/cloth/softbody; no
  particles; no procedural/shader nodes; no multi-user collaboration.

**Not in Sprint 1 (deferred):**
- Element-mode (vertex/edge/face) interactive editing; box select; snapping; gizmos; axis
  constraints; loop cut; bevel; edge/vertex extrude; Catmull-Clark; boolean CSG; robust geometry
  kernel; half-edge topology; non-manifold repair; native scene persistence; STL/glTF; image
  export; localization; theming; packaging/installers; plugins; preferences persistence.

## 5. Constraints

- JDK 17; no internet dependency at build; no external JARs. 
- Pure software rendering (`java.awt.Graphics2D`). 
- Keep core (`math`/`mesh`/`scene`) free of any Swing/AWT types. 
- Keep the scaffold small and readable; prefer clarity over completeness. 

## 6. Assumptions

- Single-threaded UI + core for Sprint 1 (Swing EDT); core stays thread-agnostic for later. 
- Meshes are small-to-medium; no streaming. 
- CCW front faces; Z-up; meters-agnostic units. 

## 7. Blender mimicry map

| Blender concept | Our Sprint-1 equivalent | Notes |
|-----------------|-------------------------|-------|
| Z-up, meters | Z-up, unit = 1.0 | no real-world scale |
| CCW front faces | CCW | `recomputeNormals` |
| Add ▸ Mesh (Cube, UV Sphere, Ico Sphere, Cylinder, Cone, Torus, Plane, Circle, Grid) | `PrimitiveFactory` + `PrimitiveType` | Blender defaults |
| Object Mode / Edit Mode | `EditMode` flag | element editing S2 |
| G / R / S | Move/Rotate/Scale tools + shortcuts | scaffold |
| Extrude / Inset / Subdivide / Mirror / Array / Merge / Flip Normals / Recalc | `MeshOps` | scaffold-grade |
| Undo/Redo | `CommandStack` | snapshot for mesh edits |
| 3D Viewport: orbit/pan/zoom, grid, axes, frame, ortho/persp | `Camera` + `WireframeRenderer` + `Viewport` | **no shading/shadows** |
| Select object | `Picker` | screen-space |
| Export OBJ | `ObjExporter` | + import scaffold |
