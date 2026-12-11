# three_d_java

Minimal **Blender-style 3D mesh editor** on **pure JDK 17** (no external dependencies).

Scope, intentionally narrow:

> **Design 3D meshes from primitives + a few mesh-enhancement tools.**
> **No shading. No shadows. No rendering pipeline. Not a full professional modelling tool.**

- **Z-up**, right-handed; **CCW front faces**; unit = 1.0.
- Blender-style **primitives**: Cube, Box, Plane, Circle, UV Sphere, Ico Sphere, Cylinder, Cone,
  Torus, Grid.
- **Mesh-enhancement tools**: extrude, inset, subdivide, triangulate, flip normals, recalc normals,
  mirror, array, weld/merge.
- **Interactive transforms**: move/rotate/scale; **rotation control with contextual mouse button**;
  undo/redo command stack.
- **Wireframe** software viewport + grid + RGB axes; orbit/pan/zoom; picking; **no shading/shadows**.
- **OBJ** export + import. 

## Build & run (pure JDK 17+; no Maven/Gradle needed)

Identical sources and identical build steps on **Ubuntu/Linux** and **Windows**.
Requires **JDK 17 or newer** — `--release 17` pins the language/API level, so JDK 17
and JDK 21/25 produce bytecode with the same semantics.

| Step | Ubuntu / Linux | Windows (PowerShell) | Windows (Git Bash) |
|------|----------------|----------------------|--------------------|
| Build + self-tests | `./build.sh` | `.\build.ps1` | `./build.sh` |
| Build if needed, run UI | `./run.sh` | `.\run.ps1` | `./run.sh` |
| Clean CI build | `./ci.sh` | *(use `git clean -xdf build` then `.\build.ps1`)* | `./ci.sh` |

```bash
./build.sh          # javac -Xlint:all -Werror -> build/classes + build/test-classes; runs SelfTest
./run.sh            # build if needed + launch Swing UI (needs a display)
```

```powershell
.\build.ps1         # same steps, same output layout
.\run.ps1           # same as above; no bash required
```

```bash
# headless verification (no display):
java -cp build/classes:build/test-classes com.threedjava.SelfTest     # Linux/macOS
java -cp "build\classes;build\test-classes" com.threedjava.SelfTest   # Windows
# launch UI directly:
java -cp build/classes com.threedjava.app.Main
# Maven alternative (if available): mvn -q compile && mvn -q test
```

Installing a JDK:

```bash
# Ubuntu
sudo apt install openjdk-17-jdk
# Windows
winget install --id EclipseAdoptium.Temurin.17.JDK
```

Line endings are enforced by `.gitattributes`: shell/Python scripts are always LF,
so a repository cloned on Windows still runs unchanged on Ubuntu.

## Project layout (organised artifacts)

```
src/main/java/com/threedjava/   production source (math/mesh/scene/edit/input/render/io/app/util)
tests/                          tests (SelfTest; separate from src/)
designDocs/                     documentation ONLY (sprints + ROADMAP); source is NOT inside designDocs
build.sh                        build script
run.sh                          run script
pom.xml                         optional Maven (no external deps)
README.md  LICENSE  CHANGELOG.md  .gitignore
```

## Documentation

- [`designDocs/README.md`](designDocs/README.md)
- [`designDocs/ROADMAP.md`](designDocs/ROADMAP.md) — full sub-sprint breakdown
- [`designDocs/sprint-01/`](designDocs/sprint-01/) — Sprint 1 (scaffold)
- [`designDocs/sprint-02/`](designDocs/sprint-02/) — Sprint 2 (transforms + rotation + contextual mouse button)

## Constraints

Pure JDK 17; no external runtime deps; core (`math/mesh/scene/edit/io`) has no AWT/Swing;
deterministic; `rebuild()` invariant; **no shading/shadows/materials/lights/shader pipeline**.
