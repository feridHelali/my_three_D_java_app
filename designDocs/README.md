# designDocs

Design documentation for **three_d_java**, a minimal Blender-style 3D *mesh* editor written in pure
Java (JDK 17, no external dependencies).

The product goal for this codebase is intentionally narrow:

> **Design 3D meshes from primitives with a few mesh-enhancement tools.**
> No shading. No shadows. No rendering pipeline. Not a full professional modelling suite.

## Layout

```
designDocs/
  README.md                 <- you are here
  sprint-01/                <- Sprint 1: "Scaffold the mesh editor core"
    README.md               <- sprint index
    sprint.md               <- sprint plan (goal, scope, capacity, ceremonies, risks, metrics)
    requirements.md         <- functional + non-functional requirements, in/out of scope
    architecture.md         <- architecture, package map, data model, rendering, undo/tools
    backlog.md              <- user stories, acceptance criteria, estimates, tasks, priorities
    scaffold.md             <- concrete Java scaffold blueprint + build/verify instructions
    definition-of-done.md   <- Definition of Done checklist
  sprint-02/                <- Sprint 2: interactive transforms + rotation + contextual mouse button
  ROADMAP.md                <- full sub-sprint breakdown
```

**Source code lives at repo root in [`src/`](../src/)** (`src/main/java`); tests in `tests/`, **not**
inside `designDocs`. `designDocs` is documentation only. Build: [`build.sh`](../build.sh) +
[`run.sh`](../run.sh) at repo root; optional [`pom.xml`](../pom.xml).

## Sprints

| Sprint | Folder | Theme |
|--------|--------|-------|
| Sprint 1 | [`sprint-01/`](sprint-01/) | Scaffold a pure-Java Blender-style **mesh** editor: math core, mesh model, primitives, minimal enhancement tools, wireframe viewport, undo/redo, OBJ export. |
| Sprint 2 | [`sprint-02/`](sprint-02/) | Interactive transform tools + rotation control with contextual mouse button. |

## Conventions used in these docs

- **Units:** 1 unit = 1.0; no fixed real-world scale.
- **Up axis:** **Z-up** (mimics Blender). Grid lies on the XY plane.
- **Winding:** front faces are **counter-clockwise (CCW)** when viewed from outside.
- **Primitives:** centered at the origin, sensible default sizes (e.g. cube size 2.0 like Blender).
- **No shading / no shadows:** rendering is wireframe + optional flat fills only; nothing in the
  scaffold depends on lights, materials, or a shader pipeline.
- **Pure JDK 17:** `java`, `javac`, `javax.swing`, `java.awt`. No Maven/Gradle required (a
  `pom.xml` is provided for convenience but the canonical build is `javac`, see
  [`build.sh`](../build.sh)).
