# Sprint 1 — "Scaffold the mesh editor core"

A pure-Java (JDK 17) scaffold of a minimal Blender-style **3D mesh editor**. Scope is deliberately
narrow: *design 3D meshes with primitives + a few enhancement tools.* No shading, no shadows, no
rendering pipeline, not a full professional modelling tool.

## Artifacts

| File | What it is |
|------|------------|
| [sprint.md](sprint.md) | Sprint plan: goal, scope in/out, capacity, committed stories, ceremonies, risks, metrics. |
| [requirements.md](requirements.md) | Functional + non-functional requirements; what we mimic from Blender and what we skip. |
| [architecture.md](architecture.md) | Layered architecture, package map, mesh data model, rendering, tools + undo, picking, IO, scaffold tree. |
| [backlog.md](backlog.md) | User stories with acceptance criteria, estimates, tasks, priorities; sprint + product backlog. |
| [scaffold.md](scaffold.md) | Concrete scaffold blueprint, file tree, skeletons, build & verify instructions. |
| [definition-of-done.md](definition-of-done.md) | Definition of Done checklist. |
| [scaffold/](scaffold/) | **The scaffolded pure-Java project** (compiles with `javac`; `build.sh` provided). |

## Sprint goal (one sentence)

Stand up a **compiling, runnable, testable** pure-JDK scaffold of a Blender-style mesh editor whose
core (math + mesh + primitives + enhancement ops + command-stack undo + wireframe viewport) is
complete and verified, so Sprint 2 can build real editing tools on top of it.

## Try the scaffold

```bash
cd designDocs/sprint-01/scaffold
./build.sh                 # compiles main + tests with javac into build/classes
java -cp build/classes com.threedjava.app.Main        # launch Swing UI (needs a display)
java -cp build/classes com.threedjava.SelfTest        # headless core verification
```
