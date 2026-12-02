# Scaffold Blueprint — Sprint 1

Concrete, compilable pure-JDK 17 scaffold. **Source at repo root in `src/`, not inside
`designDocs`.** Root package **`com.threedjava`**. **No external dependencies.**
**No shading / no shadows / no rendering pipeline.** **Z-up.** **CCW front faces.**

## Repository layout (organised artifacts)

```
three_d_java/
  src/
    main/java/com/threedjava/                 # production code
      math/      Vec2 Vec3 Vec4 Mat4 Bounds Ray MathUtil
      mesh/      Mesh Vertex Edge Face PrimitiveType PrimitiveFactory MeshOps Axis
      scene/     Scene SceneObject Transform Camera EditMode
      edit/      Command CommandStack *Command Tool ToolContext ToolManager RotationController
                 tools/ SelectTool MoveTool RotateTool ScaleTool ExtrudeTool InsetTool SubdivideTool
      input/     MouseButton MouseContext RotationTarget ContextualMouseButton     (Sprint 2)
      render/    Renderer WireframeRenderer Viewport ScreenPoint Picker RenderStyle
      io/        ObjExporter ObjImporter
      app/       Main MainFrame ViewportPanel
      util/      IdGenerator
  tests/com/threedjava/                      # tests (separate from src/)
    SelfTest.java                              # headless core verification (no JUnit needed)
  build.sh                                    # javac build (main -> build/classes; test -> build/test-classes) + run tests
  run.sh                                      # build if needed + launch Swing app
  pom.xml                                     # optional Maven build (no external deps)
  build/                                      # generated artifacts (gitignored)
  .gitignore
  README.md                                   # root readme
  designDocs/                                 # documentation ONLY (no source)
```

## Key skeletons

### `math/Vec3.java`
```java
package com.threedjava.math;
public final class Vec3 {
    public static final Vec3 ZERO, ONE, UNIT_X, UNIT_Y, UNIT_Z;   // UNIT_Z = up
    public final double x, y, z;
    public Vec3(double x, double y, double z);
    public Vec3 add(Vec3 o); public Vec3 sub(Vec3 o);
    public Vec3 mul(double s); public Vec3 mul(Vec3 o); public Vec3 div(double s); public Vec3 neg();
    public double dot(Vec3 o); public Vec3 cross(Vec3 o);
    public double length(); public double lengthSquared(); public Vec3 normalized();
    public Vec3 lerp(Vec3 o, double t); public double distance(Vec3 o);
    public Vec3 min(Vec3 o); public Vec3 max(Vec3 o); public Vec3 clamp(double min,double max);
    public Vec3 rotate(Vec3 axis, double angleRad);                // Rodrigues
    public Vec3 transform(Mat4 m); public boolean isFinite(); public boolean approx(Vec3 o,double eps);
}
```

### `math/Mat4.java`
```java
package com.threedjava.math;
public final class Mat4 {                                          // column-major double[16]
    public static Mat4 identity();
    public static Mat4 translation(Vec3 t);
    public static Mat4 scaling(Vec3 s);
    public static Mat4 rotation(Vec3 axis, double angleRad);
    public static Mat4 perspective(double fovYRad, double aspect, double near, double far);
    public static Mat4 orthographic(double l,double r,double b,double t,double n,double f);
    public static Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up);     // Z-up caller
    public Mat4 multiply(Mat4 o);                                  // this · o
    public Vec4 transform(Vec4 v); public Vec3 transformPoint(Vec3 v); public Vec3 transformVector(Vec3 v);
    public Mat4 transpose();
}
```

### `mesh/Mesh.java`
```java
package com.threedjava.mesh;
public final class Mesh {
    public int addVertex(Vec3 p); public int addVertex(double x,double y,double z);
    public int addFace(int... verts);                 // CCW n-gon
    public void removeFace(int index); public void clear(); public void clearFaces();
    public Vertex vertex(int index); public Face face(int index);
    public java.util.List<Vertex> vertices(); public java.util.List<Face> faces(); public java.util.List<Edge> edges();
    public int vertexCount(); public int faceCount(); public int edgeCount(); public boolean isEmpty();
    public void rebuild();                            // renumber + rebuild edges + recomputeNormals
    public void recomputeNormals();                   // Newell + accumulate
    public static long edgeKey(int a, int b);
    public com.threedjava.math.Bounds bounds(); public Mesh copy();
    public void translate(Vec3 d); public void rotate(Vec3 axis,double rad,Vec3 pivot);
    public void scale(Vec3 s, Vec3 pivot); public void transform(com.threedjava.math.Mat4 m);
    public java.util.List<int[]> triangulated();
}
```

### `mesh/PrimitiveFactory.java` — Blender names + defaults, Z-up, centered, CCW
`cube(2)`, `box`, `plane`, `circle`, `uvSphere`, `icoSphere`, `cylinder`, `cone`, `torus`, `grid`,
`create(PrimitiveType)`. 

### `mesh/MeshOps.java`
`extrudeFace`, `insetFace`, `subdivideLinear`, `triangulate`, `flipNormals`, `recalculateNormals`,
`mirror(Axis,weld)`, `array`, `arrayTransform`, `mergeVerticesByDistance`, `merge`. Rebuild +
normals. 

### `scene`, `edit`, `render`, `io`, `app`, `input`
As in [architecture.md](architecture.md). 

## Build & run (pure JDK 17, no Maven/Gradle required)

```bash
# repo root
./build.sh                                              # javac -> build/classes + build/test-classes; runs SelfTest
./run.sh                                                # build if needed + launch Swing UI
java -cp build/classes com.threedjava.app.Main          # launch Swing UI
java -cp build/classes:build/test-classes com.threedjava.SelfTest   # headless verification
# Maven alternative: mvn -q compile ; mvn -q test
```

## `build.sh` contract
- `javac -Xlint:all -Werror`; main -> `build/classes`; test -> `build/test-classes`. 
- compiles `src/main/java/**`, then `tests/**`. 
- runs `java -cp build/classes:build/test-classes com.threedjava.SelfTest`. 
- prints `ALL SELF-TESTS PASSED`. **No external deps; no network.** 

## `run.sh` contract
- `./build.sh` if `build/classes` empty/missing; then `exec java -cp build/classes com.threedjava.app.Main "$@"`. 
- Swing needs a display. 

## Conventions
- `math`/`mesh`/`scene`/`edit`/`io` **no AWT/Swing**. `app` only Swing. 
- immutable `Vec*`; `rebuild()` invariant; CCW; **Z-up**; deterministic. 
- `MeshEditCommand` snapshot undo. 
- **No shading/shadows/materials/lights/shader pipeline.** 
