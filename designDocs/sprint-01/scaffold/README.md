# three_d_java — scaffolded pure-Java mesh editor

Minimal Blender-style **3D mesh editor** on **pure JDK 17** (no external dependencies).
Scope: **design 3D meshes from primitives + a few mesh-enhancement tools.**
**No shading. No shadows. No rendering pipeline. Not a full professional modelling tool.**

- **Z-up**, right-handed; **CCW front faces**; unit = 1.0.
- Layered: `math` ← `mesh` ← `scene` ← `edit` ← `render` ← `app`. Core is UI-free.
- Undo/redo via `CommandStack`; mesh edits are snapshot `MeshEditCommand`s.
- Wireframe `WireframeRenderer` (+ optional **unlit** flat fill); grid + RGB axes.
- **OBJ** export + import scaffold.

## Build & run (no Maven/Gradle needed)

```bash
./build.sh                                              # javac -> build/classes, then SelfTest
java -cp build/classes com.threedjava.SelfTest          # headless core verification
java -cp build/classes com.threedjava.app.Main          # Swing UI (needs a display)
```

Maven alternative (if you have it): `mvn -q compile`, `mvn -q exec:java -Dexec.mainClass=com.threedjava.app.Main`.

## What's here

`math` `Vec2 Vec3 Vec4 Mat4 Bounds Ray MathUtil` ·
`mesh` `Mesh Vertex Edge Face PrimitiveType PrimitiveFactory MeshOps Axis` ·
`scene` `Scene SceneObject Transform Camera EditMode` ·
`edit` `Command CommandStack *Command Tool ToolManager tools.*` ·
`render` `Renderer WireframeRenderer Viewport ScreenPoint Picker RenderStyle` ·
`io` `ObjExporter ObjImporter` · `app` `Main MainFrame ViewportPanel` ·
`SelfTest` headless verification.

See `designDocs/sprint-01/scaffold.md` and `architecture.md` in the parent sprint for details.
