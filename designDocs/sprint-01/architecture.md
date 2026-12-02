# Architecture — Sprint 1

A minimal, layered, pure-JDK 17 architecture for a **Blender-style 3D mesh editor** whose scope is
*design meshes from primitives + a few enhancement tools*, **with no shading, no shadows, and no
rendering pipeline**. Optimize for correctness, testability, and clarity.

## 1. Goals & constraints

**Goals**
- Correct, testable 3D math + mesh core (independent of any UI/renderer).
- Blender-style primitives + a small, well-defined set of mesh-enhancement operations.
- Clean separation: `math` ← `mesh` ← `scene` ← `edit` ← `render` ← `app`.
- Robust undo/redo via a command stack.
- Software wireframe rendering; **no shading/shadows/materials/lights**.
- Pure JDK; zero external dependencies; runs anywhere `javac` + `java` exist.

**Constraints**
- JDK 17. Swing/AWT only. `javac` build. Deterministic. Small readable classes.

## 2. Non-goals (recap)

No shading, shadows, materials, lights, rendering pipeline; no full professional modelling; no UV,
rigging, animation, sculpting, modifiers, curves, boolean (yet), half-edge (yet). See
[requirements.md](requirements.md#4-out-of-scope).

## 3. Layered architecture

```
                 +-----------------------------+
   app           | MainFrame / ViewportPanel / |   Swing UI, menus, shortcuts
                 | Main                        |
                 +-----------------------------+
                              |
                 +-----------------------------+
   render        | Renderer, WireframeRenderer,|   software projection, wireframe,
                 | Viewport, ScreenPoint,      |   grid+axes, selection; NO shading
                 | Picker, RenderStyle         |
                 +-----------------------------+
                              |
                 +-----------------------------+
   edit          | Command, CommandStack,      |   undo/redo; concrete commands;
                 | *Command, Tool, ToolManager,|   tool state machine; ToolContext
                 | tools.*                     |
                 +-----------------------------+
                              |
                 +-----------------------------+
   scene         | Scene, SceneObject,         |   object model; transforms; camera;
                 | Transform, Camera,          |   primitive enum glue; edit mode
                 | PrimitiveType, EditMode     |
                 +-----------------------------+
                              |
                 +-----------------------------+
   mesh          | Mesh, Vertex, Edge, Face,   |   shared-vertex mesh; rebuild;
                 | PrimitiveFactory, MeshOps,  |   normals; primitives; enhancement ops
                 | Axis                        |
                 +-----------------------------+
                              |
                 +-----------------------------+
   math          | Vec2, Vec3, Vec4, Mat4,     |   immutable math; no AWT/Swing types
                 | Bounds, Ray, MathUtil       |
                 +-----------------------------+

   io            | ObjExporter, ObjImporter    |   sits above mesh/scene; no AWT
   util          | IdGenerator, ...            |
```

**Dependency rule:** lower layers never depend on higher ones; `math`/`mesh`/`scene` never import
`java.awt`/`javax.swing`. `app` is the only layer that touches Swing.

## 4. Package map (root `com.threedjava`)

```
com.threedjava
 ├── math        Vec2 Vec3 Vec4 Mat4 Bounds Ray MathUtil
 ├── mesh        Mesh Vertex Edge Face PrimitiveType PrimitiveFactory MeshOps Axis
 ├── scene       Scene SceneObject Transform Camera EditMode
 ├── edit        Command CommandStack *Command Tool ToolContext ToolManager
 │    └── tools  SelectTool MoveTool RotateTool ScaleTool ExtrudeTool InsetTool SubdivideTool
 ├── render      Renderer WireframeRenderer Viewport ScreenPoint Picker RenderStyle
 ├── io          ObjExporter ObjImporter
 ├── app         Main MainFrame ViewportPanel
 ├── util        IdGenerator
 └── (root)      SelfTest
```

## 5. Core data model

### Coordinate conventions
- **Z-up** (Blender). Grid on XY plane (Z=0). Camera `up = UNIT_Z`.
- **Winding:** front faces **CCW** viewed from outside; front-face normal = CCW normal.
- **Units:** 1.0; no real-world scale. **Handedness:** right-handed.

### `Mesh` (shared-vertex, rebuilt-edge)
```
Mesh
 ├── List<Vertex> vertices     // shared; index == id (stable within a rebuild)
 ├── List<Face>   faces        // ordered int[] verts (CCW), n-gon; index == id
 └── List<Edge>   edges        // rebuilt; unique undirected; ids per rebuild

Vertex { int id; Vec3 position; Vec3 normal; boolean selected; }
Face   { int id; int[] verts; Vec3 normal; Vec3 center; boolean selected; }
Edge   { int id; int a,b; int f0,f1; boolean selected; }   // f1==-1 => boundary
```
- **Invariant:** after any structural edit call `rebuild()`: renumber ids, rebuild unique edges
  (`edgeKey(min,max)`), assign `f0/f1`, recompute normals. `edges()` auto-rebuilds if dirty.
- **Normals:** face normal via **Newell's method**; vertex normal = normalized sum of incident face
  normals; `recomputeNormals()`.
- **No half-edge in Sprint 1.** Edge adjacency is rebuilt. Half-edge is a documented upgrade for
  robust S2 operations (loop cut, bevel, boolean).

### Transforms
`Transform { Vec3 position; Vec3 rotation; Vec3 scale; }` rotation = **XYZ euler, radians**;
`toMatrix() = T · Rx · Ry · Rz · S`. `SceneObject.modelMatrix()`. Object-local mesh; world = model ×
local.

### Camera
`Camera { Vec3 target; double distance; double yaw,pitch; double fovY; boolean orthographic;
double orthoScale; double near,far; Vec3 up=UNIT_Z; }`
`eye()` from yaw/pitch/distance around target (Z-up); `viewMatrix = lookAt(eye,target,up)`;
`projectionMatrix(aspect)` = perspective | orthographic; `viewProjection(aspect)`; `orbit/pan/zoom`;
`frame(Bounds)`. 

## 6. Rendering — **no shading, no shadows**

- **`Renderer`** interface; **`WireframeRenderer`** implementation on `java.awt.Graphics2D`.
- **Software projection** (no GPU, no shaders): `world → model → view → clip → NDC → screen`.
  ```
  Vec4 clip = (proj · view · model) · (x,y,z,1)
  ndc  = clip.xyz / clip.w            // perspective divide
  sx   = (ndc.x + 1)/2 * width
  sy   = (1 - ndc.y)/2 * height
  ```
  `w = clip.w`; **skip points/edges with `w <= 0`** (behind camera) for scaffold simplicity; no
  full polygon clipping in Sprint 1. 
- **What is drawn:** wireframe edges; vertex markers; **grid** (XY, Z=0); **RGB axes** (X red, Y
  green, Z blue); selection highlight; optional **unlit flat fill** (`RenderStyle.flatFill`, no
  lighting) — **never shadows**; background color; antialiasing. 
- **No** shader pipeline, no materials, no lights, no shadow maps, no depth buffer (wireframe uses
  per-edge `w` test + optional simple triangle depth test in `Picker`, not a rendered z-buffer).
- **`Viewport`**: width/height/camera; `viewProjection()`; `projectToScreen(...) → ScreenPoint`
  (`x,y,depth,behindCamera`); resize. 
- **`Picker`**: screen-space object picking — project triangulated faces, 2D point-in-triangle,
  choose nearest `depth`. 

## 7. Mesh-enhancement tools (`MeshOps`)

Pure functions `Mesh -> void` (mutate + `rebuild()`); each is wrapped by `MeshEditCommand` for
undo. Scaffold-grade correctness; robustness deferred. Z-up; CCW preserved.

| Op | Effect |
|----|--------|
| `extrudeFace(mesh,face,distance|amount)` | move cap out along normal; add side quads |
| `insetFace(mesh,face,amount)` | inner face + connecting ring |
| `subdivideLinear(mesh)` | each n-gon → n quads; `V+E+F` verts |
| `triangulate(mesh)` | n-gon → n−2 tris (fan) |
| `flipNormals(mesh)` | reverse winding |
| `recalculateNormals(mesh)` | `recomputeNormals()` |
| `mirror(mesh,axis,weldSeam)` | duplicate mirrored; reverse winding; optional weld |
| `array(mesh,count,offset)` | N copies, offset; `arrayTransform(mesh,count,Mat4)` |
| `mergeVerticesByDistance(mesh,eps)` | weld; remap; drop degenerate |
| `merge(target,other)` | append meshes |

**PrimitiveFactory** (Blender names/defaults; Z-up; centered): `cube(2)`, `box(w,h,d)`,
`plane(size,subX,subY)`, `circle(r,seg,fill)`, `uvSphere(r,seg,rings)`, `icoSphere(r,subdiv)`,
`cylinder(r,h,seg,caps)`, `cone(r,h,seg,cap)`, `torus(major,minor,majSeg,minSeg)`,
`grid(sizeX,sizeY,subX,subY)`. `PrimitiveType` enum + `create(type)`.

## 8. Edit model: Command stack + Tools

### Commands (undo/redo)
```
Command { void execute(); void undo(); String name(); }
CommandStack { execute(c); undo(); redo(); canUndo/canRedo; clear; }   // new op clears redo
```
- `AddPrimitiveCommand(scene,type,name)`
- `RemoveObjectCommand(scene,obj)`
- `TransformCommand(obj, before, after)`
- `MeshEditCommand(obj,name, Consumer<Mesh> edit)` — **snapshot** `before`/`after` `Mesh.copy()`.
- (`CompositeCommand` reserved.)
**Sprint-1 undo = mesh/object snapshots**; command-level merging deferred.

### Tools
```
Tool { String id(); String name(); default activate/deactivate(ToolContext); }
ToolManager { setActiveTool; activeTool; }
```
Skeletons: `SelectTool`, `MoveTool`, `RotateTool`, `ScaleTool`, `ExtrudeTool`, `InsetTool`,
`SubdivideTool`. Sprint 1 wires scaffolding; full interactive gizmos are S2. `ToolContext` carries
scene + command stack + viewport.

## 9. Scene model

`Scene { List<SceneObject>; Camera; active; addPrimitive(type,name); add/remove; worldBounds; }`
`SceneObject { int id; String name; Mesh mesh; Transform transform; boolean visible,selected; }`
`EditMode { OBJECT, EDIT }` — scaffold flag; element editing S2. 

## 10. IO

- **`ObjExporter`**: `v x y z`, `f a b c …` (1-indexed), `o name`, `g`, world-transformed verts.
- **`ObjImporter`**: scaffold parse `v`/`f`/`o` (+`vn` ignore), fan-triangulate n-gons, rebuild.
- Native scene format / STL / glTF: deferred.

## 11. Swing UI scaffold (`app`)

- **`Main`**: `SwingUtilities.invokeLater`, `--smoke`/headless self-test path, launch `MainFrame`.
- **`MainFrame`**: `JFrame`; menu bar **File** (New/Open/Export OBJ/Exit), **Edit**
  (Undo/Redo/Delete/Select All), **Add** (all primitives), **Mesh** (all enhancement ops),
  **View** (Frame All/Frame Selection/Perspective/Ortho/Grid/Flat-fill); toolbar; split panes;
  **outliner** `JList`; status bar. 
- **`ViewportPanel`**: `JPanel`, `paintComponent` → `WireframeRenderer`; `MouseListener`,
  `MouseMotionListener`, `MouseWheelListener` (left=orbit, middle/shift=pan, wheel=zoom, click=
  pick); `addComponentListener` resize; key bindings. 

## 12. Threading

Sprint 1: single-threaded on the **Swing EDT**; core is side-effect-light & thread-agnostic.
Long ops can move off-EDT later (`SwingWorker`).

## 13. Testing & verification

- Core is UI-free ⇒ headless tests. **`com.threedjava.SelfTest`**: plain-Java asserts (no JUnit
  needed offline) verifying: `Vec3`/`Mat4`; cube 8/6/12; plane subdivision; cylinder/cone/torus
  counts; icosphere; extrude/inset/subdivide/triangulate/mirror/array/weld counts; normals;
  command-stack undo/redo; projection round-trip; picking. Prints `ALL SELF-TESTS PASSED`.
- Optional JUnit5 wired in `pom.xml` (not required). 

## 14. Build & run

```bash
# repo root (source in src/)
./build.sh                                              # javac -> build/classes + build/test-classes; runs SelfTest
./run.sh                                                # build if needed + launch Swing UI
java -cp build/classes:build/test-classes com.threedjava.SelfTest   # headless verification
java -cp build/classes com.threedjava.app.Main          # Swing UI
```
`pom.xml` provided for Maven users; **no external dependencies**. See [scaffold.md](scaffold.md).

## 15. Future evolution (post Sprint 1)

Half-edge mesh; element-mode editing (vertex/edge/face); bevel; loop cut; edge/vertex extrude;
Catmull-Clark; boolean CSG; robust geometry kernel; full tool/gizmo interaction; snapping; box
select; multi-select; native scene persistence; OBJ import completeness; STL/glTF; optional
**unlit** flat shading (still no shadows/shader pipeline); `SwingWorker` async; undo merging. 

**Hard line retained:** the product stays a *mesh designer*, not a renderer — no shading/shadows.
