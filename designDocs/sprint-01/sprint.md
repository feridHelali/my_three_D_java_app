# Sprint 1 — Sprint Plan

## Identity

- **Sprint ID:** `S01`
- **Name:** Scaffold the mesh editor core
- **Product:** `three_d_java` — minimal Blender-style 3D mesh editor (pure JDK 17)
- **Sprint length:** 2 weeks (10 working days)
- **Repo state at start:** empty project directory; no code yet.

## Sprint goal

> Stand up a **compiling, runnable, testable** pure-JDK scaffold of a Blender-style mesh editor.
> After Sprint 1 a developer can `javac` the project, run a Swing window showing a **wireframe
> viewport** with **Z-up grid + axes**, **add primitives**, **orbit/pan/zoom**, apply **basic
> mesh-enhancement operations**, **undo/redo** any edit, and **export OBJ** — with the mesh core
> verified by a headless self-test. **No shading, no shadows, no rendering pipeline.**

## Why this sprint

We are starting from an empty repository. Before adding any user-facing editing tooling we need a
**solid, verified core**: correct 3D math, a clean mesh data model, primitive generators, a command
stack, a software wireframe renderer, and a minimal Swing shell. Everything in later sprints
(extrude/inset tools, selection modes, boolean, import, etc.) is cheaper once these foundations are
in place and covered by tests.

## Scope

### In scope (committed)

1. **Project scaffold** — pure JDK 17, no external deps; `javac` build script; optional `pom.xml`.
2. **3D math core** — `Vec2`, `Vec3`, `Vec4`, `Mat4`, `Bounds`, `Ray`, `MathUtil`.
3. **Mesh data model** — `Mesh`, `Vertex`, `Edge`, `Face`; shared vertices; CCW winding; rebuilt
   edge list; recomputed normals; Z-up.
4. **Primitive factory** — Cube, Box, Plane, Circle, UV Sphere, Ico Sphere, Cylinder, Cone, Torus,
   Grid (Blender names + defaults).
5. **Mesh-enhancement operations** — `MeshOps`: Extrude Face, Inset Face, Subdivide (linear),
   Triangulate, Flip Normals, Recalculate Normals, Mirror, Array, Merge/Weld vertices by distance,
   Merge meshes. (Scaffold-grade correctness; robustness hardening deferred.)
6. **Scene + object model** — `Scene`, `SceneObject`, `Transform`, `PrimitiveType`, `Camera`.
7. **Undo/redo** — `Command`, `CommandStack`, `AddPrimitiveCommand`, `RemoveObjectCommand`,
   `TransformCommand`, `MeshEditCommand`.
8. **Tool scaffolding** — `Tool`, `ToolManager`, `SelectTool`, `MoveTool`, `RotateTool`,
   `ScaleTool`, `ExtrudeTool`, `InsetTool`, `SubdivideTool` (compiling skeletons; interaction
   wiring light). 
9. **Rendering (no shading/shadows)** — `Renderer`, `WireframeRenderer`, `Viewport`, `ScreenPoint`,
   software projection, grid + axes, selection highlight; optional flat (unlit) fill flag.
10. **Picking** — screen-space object picking (`Picker`).
11. **IO** — OBJ export; minimal OBJ import scaffold.
12. **Swing UI scaffold** — `Main`, `MainFrame`, `ViewportPanel`, menus (File/Edit/Add/Mesh/View),
    toolbar, simple outliner; mouse orbit/pan/zoom; shortcuts (Ctrl+Z/Ctrl+Y, Ctrl+S, G/R/S,
    Tab toggle edit mode placeholder).
13. **Headless self-test** — `com.threedjava.SelfTest` verifying mesh counts, ops, undo, projection.
14. **Docs** — this sprint set in `designDocs/sprint-01/`.

### Out of scope (explicitly NOT this sprint)

See [requirements.md](requirements.md#out-of-scope) for the full list. Headline exclusions:

- **Shading, materials, lights, shadows, any rendering/rasterizer/raytracer pipeline.** Wireframe
  (+ optional unlit flat fill) only. (User: "no need for shadering, shadows".)
- **A full professional modelling tool.** No UV unwrapping, no rigging/armatures, no animation, no
  sculpting, no modifiers stack, no curves/NURBS, no Grease Pencil, no physics, no procedural
  nodes. (User: "no need for a 3D modelling tool".)
- **Full half-edge topology.** Sprint 1 uses shared-vertex + rebuilt-edge `Mesh`. Half-edge is a
  documented future upgrade.
- **Boolean CSG** (union/subtract/intersect) — backlog; needs robust geometry. 
- **Robust geometry kernel** (exact predicates, self-intersection repair, non-manifold handling).
- **OpenGL/Vulkan/JavaFX rendering.** Pure `java.awt.Graphics2D` software rendering.
- **Persistence format beyond OBJ.** No native scene format, no cloud, no autosave in Sprint 1.
- **Localization, theming, accessibility audit, packaging/installers, plugins.**

## Committed stories (summary; full detail in [backlog.md](backlog.md))

| ID | Story | Pts |
|----|-------|-----|
| S1-01 | As a dev, I have a pure-JDK project scaffold that compiles with `javac`. | 2 |
| S1-02 | As a mesh designer, I have a verified 3D math core (`Vec3`/`Mat4`/`Bounds`). | 3 |
| S1-03 | As a mesh designer, I have a `Mesh` model (vertices/edges/faces, CCW, Z-up, normals). | 3 |
| S1-04 | As a mesh designer, I can add Blender-style primitives. | 5 |
| S1-05 | As a mesh designer, I can apply mesh-enhancement ops. | 5 |
| S1-06 | As a mesh designer, I have a scene/object model + transforms. | 3 |
| S1-07 | As a mesh designer, I can undo/redo any edit. | 3 |
| S1-08 | As a mesh designer, I have a wireframe viewport (no shading/shadows) + grid/axes. | 5 |
| S1-09 | As a mesh designer, I can orbit/pan/zoom the camera. | 2 |
| S1-10 | As a mesh designer, I can select objects by clicking. | 2 |
| S1-11 | As a mesh designer, I have a minimal Swing app shell (menus/toolbar/outliner). | 3 |
| S1-12 | As a mesh designer, I can export OBJ. | 2 |
| S1-13 | As a dev, I have a headless self-test verifying the core. | 3 |
| S1-14 | As a dev, I have the designDocs sprint set. | 1 |

**Committed total:** **42 story points** (calibrated for a 2-week sprint; see capacity).

## Capacity & team

- Team size assumed: **1–2 developers** + 1 product owner (part-time). No separate QA in Sprint 1;
  self-test substitutes. 
- ~70% focus factor on a 2-week sprint ⇒ effective capacity ~42 points for a solo dev. Adjust
  committed points down if team is smaller.

## Definition of Done

See [definition-of-done.md](definition-of-done.md). In short: compiles clean with `javac -Xlint`,
no warnings; self-test passes; no shading/shadow code; docs updated; no external deps added.

## Ceremonies

- **Sprint planning** — commit the stories above; pull tasks from [backlog.md](backlog.md).
- **Daily** — sync on blockers; keep the build green.
- **Sprint review** — demo launching `Main`, adding primitives, an enhancement op, undo/redo, OBJ
  export; run `SelfTest`.
- **Retrospective** — record notes in [Retrospective](#retrospective-placeholder).

## Risks & mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Wireframe projection bugs (winding, near-plane clipping) | Viewport broken | Keep projection pure & unit-tested; skip edges with `w<=0`; add `SelfTest` projection checks. |
| Scope creep into shading/full modelling | Misses scaffold goal | Hard "Out of scope" list; reviewers reject shading/shadow work. |
| Face normals wrong after ops | Bad renders/ops | Recompute normals in `rebuild()`; flip-normals op; tests. |
| Undo snapshot memory | Long edit sessions | Snapshot undo for Sprint 1; document command-level undo as future. |
| No Maven/Gradle available offline | Build friction | Canonical `javac` `build.sh`; optional `pom.xml`; zero external deps. |
| Z-up vs Y-up confusion | Broken math/primitives | Document Z-up; consistent camera `up=UNIT_Z`; tests. |

## Success metrics

- `./build.sh` compiles `main` + `test` cleanly on JDK 17. 
- `java ... SelfTest` prints `ALL SELF-TESTS PASSED`.
- `Main` launches; a window shows Z-up grid + a cube; primitives can be added; wireframe orbits;
  one enhancement op applied; undo/redo restores; OBJ export writes valid file.
- 0 external runtime dependencies; 0 shading/shadow code.

## Retrospective (placeholder)

_To be filled at sprint end._

- **What went well:** 
- **What didn't:** 
- **Action items:** 
