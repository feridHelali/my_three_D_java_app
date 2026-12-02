# Sprint 1 Backlog

Format: `ID | Priority | Points | Story`. **MoSCoW**: M=must, S=should, C=could, W=won't(this sprint).
Points are relative (Fibonacci-ish). Acceptance criteria = **AC**; tasks = `T`. 

Sprint committed total: **42 pts**. 

---

## S1-01 — Pure-JDK project scaffold that compiles  · M · 2

**Story:** As a dev, I have a pure-JDK 17 project layout that compiles with `javac` (no external
deps), so I can build offline and iterate quickly.

**AC**
- `com.threedjava.*` package tree created under `src/main/java`.
- `build.sh` compiles `main` + `test` into `build/classes`, `-Xlint`, no warnings, no internet.
- Optional `pom.xml` (Maven) present but not required; **zero external dependencies**.
- `.gitignore`, `README`, `package-info.java`s.

**T** create tree; write `build.sh`; write `pom.xml`; verify `javac` clean.

---

## S1-02 — 3D math core  · M · 3

**Story:** As a mesh designer, I have verified immutable 3D math so all geometry is correct.

**AC**
- `Vec3` immutable: add/sub/mul/div, dot, cross, length, normalize, lerp, rotate(axis,angle),
  min/max, distance, equals/hashCode; `Vec2`, `Vec4`; constants; `MathUtil` (EPS, clamp, lerp,
  isFinite).
- `Mat4` column-major: identity, translation, scaling, rotation(axis,angle), `multiply`,
  `transformPoint`, `transform(Vec4)`, perspective, orthographic, `lookAt`, `transpose`.
- `Bounds` AABB; `Ray`.
- **Z-up**; right-handed; unit tests in `SelfTest`.

**T** implement classes; add projection sanity checks; verify `lookAt` + perspective round trip.

---

## S1-03 — Mesh data model  · M · 3

**Story:** As a mesh designer, I have a `Mesh` of shared vertices, CCW n-gon faces, and rebuilt
edges with recomputed normals, so editing tools have a reliable substrate.

**AC**
- `Mesh`, `Vertex`, `Face`, `Edge` as in [architecture](architecture.md#5-core-data-model).
- `addVertex`, `addFace`, `removeFace`, `clear`, `clearFaces`, `face`, `vertex`, `vertices`,
  `faces`, `edges`.
- `rebuild()` renumbers + rebuilds unique edges (`edgeKey`) + `recomputeNormals` (Newell +
  accumulate); `isBoundary`.
- `copy()`, `bounds`, `translate`, `rotate`, `scale`, `transform(Mat4)`.
- Invariants tested; empty-mesh safe.

**T** implement; rebuild logic; normals; copy; tests.

---

## S1-04 — Blender-style primitives  · M · 5

**Story:** As a mesh designer, I can add primitives (Blender names/defaults), centered at origin,
Z-up, CCW.

**AC**
- `PrimitiveType` + `PrimitiveFactory`: **Cube(2)**, **Box(w,h,d)**, **Plane(size,subX,subY)**,
  **Circle(r,seg,fill)**, **UV Sphere(r,seg,rings)**, **Ico Sphere(r,subdiv)**,
  **Cylinder(r,h,seg,caps)**, **Cone(r,h,seg,cap)**, **Torus(major,minor,majSeg,minSeg)**,
  **Grid(sizeX,sizeY,subX,subY)**.
- Correct counts where applicable (cube 8/6/12; etc.); closed manifolds; no degenerate faces;
  deterministic; `rebuild()` called.

**T** implement each; verify counts; verify no zero-area faces.

---

## S1-05 — Mesh-enhancement operations  · M · 5

**Story:** As a mesh designer, I can apply mesh-enhancement operations to improve my mesh, each
undoable.

**AC**
- `MeshOps`: **Extrude Face**, **Inset Face**, **Subdivide (linear)**, **Triangulate**,
  **Flip Normals**, **Recalculate Normals**, **Mirror (X/Y/Z + weld)**, **Array (N + offset /
  matrix-step)**, **Merge/Weld by distance**, **Merge meshes**. (Requirements FR-OP-*.)
- Rebuild + normals after each; topology stays valid; counts tested (e.g. subdivide `V+E+F`;
  triangulate `n−2`; extrude `+4` faces; mirror `×2`).
- Exposed in **Mesh** menu; wrapped in `MeshEditCommand`.

**T** implement ops; tests; wire menu actions.

---

## S1-06 — Scene & object model + transforms  · M · 3

**Story:** As a mesh designer, I have a scene of objects with transforms.

**AC**
- `Scene`, `SceneObject`, `Transform` (pos/rot/scale; `toMatrix=T·R·S`; XYZ euler radians).
- add/remove/active; `modelMatrix`; `worldBounds`; `EditMode` scaffold.
- `PrimitiveType` → `SceneObject`.

**T** implement; tests.

---

## S1-07 — Undo/redo command stack  · M · 3

**Story:** As a mesh designer, I can undo and redo any edit.

**AC**
- `Command` (`execute`/`undo`/`name`); `CommandStack` (`execute`,`undo`,`redo`,`canUndo`,
  `canRedo`, redo-cleared-on-new, `clear`).
- `AddPrimitiveCommand`, `RemoveObjectCommand`, `TransformCommand`, `MeshEditCommand` (snapshot).
- Ctrl+Z / Ctrl+Y (+Ctrl+Shift+Z); Edit menu; tested headlessly.

**T** implement stack + commands; shortcuts; tests.

---

## S1-08 — Wireframe viewport (no shading/shadows)  · M · 5

**Story:** As a mesh designer, I have a wireframe 3D viewport with grid + axes and selection
highlight, and explicitly **no shading/shadows**.

**AC**
- `Renderer` + `WireframeRenderer` on `Graphics2D`; software projection; wireframe edges; vertex
  markers; **grid XY Z=0**; **RGB axes**; selection highlight; background; AA.
- **No** shading/shadows/materials/lights/shader pipeline.
- Optional `RenderStyle.flatFill` **unlit** toggle.
- `w<=0` skipped; empty scene safe; resize safe.

**T** implement renderer; `Viewport.projectToScreen`; `ScreenPoint`; grid/axes; tests.

---

## S1-09 — Camera orbit/pan/zoom + frame + ortho/persp  · M · 2

**Story:** As a mesh designer, I can navigate the viewport.

**AC**
- `Camera`: orbit (yaw/pitch, clamped), pan, zoom, distance; **perspective** + **orthographic**;
  `fovY`; near/far; `lookAt`; **Z-up**; `frame(Bounds)`; `frameAll`.
- Mouse: left-drag orbit, middle/shift-drag pan, wheel zoom.

**T** implement; `ViewportPanel` wiring; test `viewMatrix`/`projectionMatrix`.

---

## S1-10 — Object picking / selection  · M · 2

**Story:** As a mesh designer, I can click to select an object; clear/select-all.

**AC**
- `Picker.pickObject(scene,viewport,sx,sy)` screen-space triangle test; nearest depth; null if
  none.
- Click select; clear selection; select all; selection highlight.

**T** implement; test.

---

## S1-11 — Minimal Swing app shell  · M · 3

**Story:** As a mesh designer, I have a runnable app window with menus/toolbar/outliner/viewport.

**AC**
- `Main`, `MainFrame`, `ViewportPanel`. Menus File/Edit/Add/Mesh/View; toolbar; outliner `JList`;
  status bar. Runs on EDT; `--smoke` headless path. 
- Compiles; launches (on a display).

**T** build frame; wire actions to `CommandStack`; viewport panel.

---

## S1-12 — OBJ export  · M · 2

**Story:** As a mesh designer, I can export my mesh to a standard `.obj`.

**AC**
- `ObjExporter.export(Mesh,path[,name])` + `export(Scene,path)`; `v`/`f` 1-indexed; `o`; `g`;
  world transform applied; valid output; File ▸ Export OBJ; Ctrl+S. 

**T** implement; test output parseable.

---

## S1-13 — Headless self-test  · M · 3

**Story:** As a dev, I have a `SelfTest` verifying the core without a display.

**AC**
- `com.threedjava.SelfTest` plain-Java asserts covering math, mesh, primitives, ops, undo,
  projection, picking; prints `ALL SELF-TESTS PASSED`; exit code 0; no JUnit required; run in
  `build.sh`. 

**T** implement; wire.

---

## S1-14 — designDocs sprint set  · M · 1

**Story:** As a stakeholder, I have this sprint documented.

**AC** `designDocs/sprint-01/` with sprint/requirements/architecture/backlog/scaffold/DoD + scaffold
project. 

---

## Product backlog (beyond Sprint 1, ordered)

### High value next (Sprint 2 candidates)
- **S2-EDIT-MODE** element editing: vertex/edge/face selection + transform; `EditMode`. · 8
- **S2-EXTRUDE/INSET tools** interactive; gizmos; axis constraints; snapping. · 5
- **S2-BEVEL** bevel vertices/edges/faces. · 5
- **S2-LOOPCUT** loop cut / ring cut. · 5
- **S2-EXTRUDE-EDGE/VERTEX** · 3
- **S2-CATMULL-CLARK** smooth subdivision. · 3
- **S2-BOOLEAN** CSG union/subtract/intersect. · 8
- **S2-BOXSELECT** + multi-select. · 3
- **S2-ORBIT-PRESETS** front/right/top/back/left/bottom + numeric pad. · 2
- **S2-NATIVE-SAVE** native scene format. · 5

### Lower / later
- OBJ import full; STL export/import; glTF export. · 5
- Half-edge topology upgrade. · 8
- Robust geometry kernel / non-manifold handling. · 8
- **Unlit** flat shading polish (still **no shadows**, no shader pipeline). · 3
- Undo grouping / merging; named history. · 3
- `SwingWorker` async long ops. · 3
- Localization; theming; accessibility; packaging/installers. · 5
- Plugins; preferences persistence. · 5

## Explicitly NOT planned (user scope exclusion)
- Shading / materials / lights / shadows / rendering pipeline / shaders. 
- Full professional modelling: UV, rigging, animation, sculpting, modifiers, curves, Grease Pencil,
  physics, particles, procedural nodes.
