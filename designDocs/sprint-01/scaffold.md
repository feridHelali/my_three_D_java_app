# Scaffold Blueprint — Sprint 1

Concrete, compilable pure-JDK 17 scaffold. The real project lives in
[`scaffold/`](scaffold/). Root package **`com.threedjava`**. **No external dependencies.**
**No shading / no shadows / no rendering pipeline.** **Z-up.** **CCW front faces.**

## Directory tree

```
scaffold/
  pom.xml                                  # optional Maven build (no external deps)
  build.sh                                 # canonical javac build + runs SelfTest
  README.md
  .gitignore
  src/
    main/java/com/threedjava/
      SelfTest.java                        # headless core verification (main)
      math/
        Vec2.java  Vec3.java  Vec4.java  Mat4.java  Bounds.java  Ray.java  MathUtil.java
      mesh/
        Mesh.java  Vertex.java  Edge.java  Face.java
        PrimitiveType.java  PrimitiveFactory.java  MeshOps.java  Axis.java
      scene/
        Scene.java  SceneObject.java  Transform.java  Camera.java  EditMode.java
      edit/
        Command.java  CommandStack.java
        AddPrimitiveCommand.java  RemoveObjectCommand.java
        TransformCommand.java  MeshEditCommand.java
        Tool.java  ToolContext.java  ToolManager.java
        tools/
          SelectTool.java MoveTool.java RotateTool.java ScaleTool.java
          ExtrudeTool.java InsetTool.java SubdivideTool.java
      render/
        Renderer.java  WireframeRenderer.java  Viewport.java  ScreenPoint.java
        Picker.java  RenderStyle.java
      io/
        ObjExporter.java  ObjImporter.java
      app/
        Main.java  MainFrame.java  ViewportPanel.java
      util/
        IdGenerator.java
    # packages documented via package-info.java
  src/test/java/com/threedjava/   (optional JUnit5; SelfTest is the offline fallback)
```

## Key skeletons

### `math/Vec3.java`
```java
package com.threedjava.math;
public final class Vec3 {
    public static final Vec3 ZERO, ONE, UNIT_X, UNIT_Y, UNIT_Z;
    public final double x, y, z;
    public Vec3(double x, double y, double z) { this.x=x; this.y=y; this.z=z; }
    public Vec3 add(Vec3 o); public Vec3 sub(Vec3 o);
    public Vec3 mul(double s); public Vec3 mul(Vec3 o); public Vec3 div(double s); public Vec3 neg();
    public double dot(Vec3 o); public Vec3 cross(Vec3 o);
    public double length(); public double lengthSquared(); public Vec3 normalized();
    public Vec3 lerp(Vec3 o, double t); public double distance(Vec3 o);
    public Vec3 min(Vec3 o); public Vec3 max(Vec3 o);
    public Vec3 rotate(Vec3 axis, double angleRad);       // Rodrigues
    public Vec3 transform(Mat4 m);
    public Vec3 clamp(double min, double max);
    // equals / hashCode / toString
}
```

### `math/Mat4.java`
```java
package com.threedjava.math;
public final class Mat4 {                 // column-major double[16]
    public final double[] m;
    public static Mat4 identity();
    public static Mat4 translation(Vec3 t);
    public static Mat4 scaling(Vec3 s);
    public static Mat4 rotation(Vec3 axis, double angleRad);
    public static Mat4 perspective(double fovYRad, double aspect, double near, double far);
    public static Mat4 orthographic(double l,double r,double b,double t,double n,double f);
    public static Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up);   // Z-up caller
    public Mat4 multiply(Mat4 o);                                 // this · o
    public Vec4 transform(Vec4 v);
    public Vec3 transformPoint(Vec3 v);                           // w=1, perspective divide
    public Vec3 transformVector(Vec3 v);                          // no translation
    public Mat4 transpose();
}
```

### `math/Bounds.java`
```java
package com.threedjava.math;
public final class Bounds {               // AABB
    public void include(Vec3 p); public void include(Bounds b);
    public boolean isEmpty(); public Vec3 center(); public Vec3 size(); public double radius();
    public Vec3 min(); public Vec3 max(); public static Bounds empty();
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
    public java.util.List<Vertex> vertices(); public java.util.List<Face> faces();
    public java.util.List<Edge> edges();              // auto-rebuild if dirty
    public void rebuild();                            // renumber + rebuild edges + recomputeNormals
    public void recomputeNormals();                   // Newell + accumulate
    public static long edgeKey(int a, int b);
    public Bounds bounds(); public Mesh copy();
    public void translate(Vec3 d); public void rotate(Vec3 axis,double rad,Vec3 pivot);
    public void scale(Vec3 s, Vec3 pivot); public void transform(Mat4 m);
    public boolean isEmpty();
}
```
`Vertex{int id; Vec3 position; Vec3 normal; boolean selected;}` ·
`Face{int id; int[] verts; Vec3 normal; Vec3 center; boolean selected;}` ·
`Edge{int id; int a,b; int f0,f1; boolean selected; boolean isBoundary();}`

### `mesh/PrimitiveFactory.java`
```java
package com.threedjava.mesh;
public final class PrimitiveFactory {
    public static Mesh cube(double size);                 // 8/6/12
    public static Mesh box(double w,double h,double d);
    public static Mesh plane(double size,int subX,int subY);
    public static Mesh circle(double radius,int segments,boolean fill);
    public static Mesh uvSphere(double radius,int segments,int rings);
    public static Mesh icoSphere(double radius,int subdivisions);
    public static Mesh cylinder(double radius,double height,int segments,boolean caps);
    public static Mesh cone(double radius,double height,int segments,boolean cap);
    public static Mesh torus(double majorRadius,double minorRadius,int majorSeg,int minorSeg);
    public static Mesh grid(double sizeX,double sizeY,int subX,int subY);
    public static Mesh create(PrimitiveType type);        // Blender defaults
}
```

### `mesh/MeshOps.java`
```java
package com.threedjava.mesh;
public final class MeshOps {
    public static void extrudeFace(Mesh m,int face,double distance);
    public static void extrudeFace(Mesh m,int face,com.threedjava.math.Vec3 amount);
    public static void insetFace(Mesh m,int face,double amount);
    public static void subdivideLinear(Mesh m);
    public static void triangulate(Mesh m);
    public static void flipNormals(Mesh m);
    public static void recalculateNormals(Mesh m);
    public static void mirror(Mesh m,Axis axis,boolean weldSeam);
    public static void array(Mesh m,int count,com.threedjava.math.Vec3 offset);
    public static void arrayTransform(Mesh m,int count,com.threedjava.math.Mat4 step);
    public static int  mergeVerticesByDistance(Mesh m,double epsilon);
    public static void merge(Mesh target,Mesh other);
}
```

### `scene`
```java
package com.threedjava.scene;
public final class Transform { public com.threedjava.math.Vec3 position,rotation,scale;
    public com.threedjava.math.Mat4 toMatrix(); public Transform copy(); }
public final class SceneObject { public int id; public String name; public Mesh mesh;
    public final Transform transform; public boolean visible,selected;
    public com.threedjava.math.Mat4 modelMatrix(); }
public final class Scene { public SceneObject addPrimitive(PrimitiveType t,String name);
    public void add(SceneObject o); public void remove(SceneObject o);
    public java.util.List<SceneObject> objects(); public Camera camera(); /*active, bounds*/ }
public final class Camera { public com.threedjava.math.Vec3 target; public double distance,yaw,pitch,fovY,orthoScale,near,far;
    public boolean orthographic; public com.threedjava.math.Vec3 up;
    public com.threedjava.math.Vec3 eye(); public com.threedjava.math.Mat4 viewMatrix();
    public com.threedjava.math.Mat4 projectionMatrix(double aspect);
    public com.threedjava.math.Mat4 viewProjection(double aspect);
    public void orbit(double dYaw,double dPitch); public void pan(double dx,double dy);
    public void zoom(double factor); public void frame(com.threedjava.math.Bounds b); }
public enum EditMode { OBJECT, EDIT }
```

### `edit` (commands + tools)
```java
package com.threedjava.edit;
public interface Command { void execute(); void undo(); String name(); }
public final class CommandStack { public void execute(Command c); public boolean undo(); public boolean redo();
    public boolean canUndo(); public boolean canRedo(); public void clear(); }
public final class AddPrimitiveCommand implements Command { /* scene,type,name */ }
public final class RemoveObjectCommand implements Command { /* scene,obj */ }
public final class TransformCommand implements Command { /* obj,before,after */ }
public final class MeshEditCommand implements Command {
    public MeshEditCommand(SceneObject obj,String name,java.util.function.Consumer<Mesh> edit); }
public interface Tool { String id(); String name(); default void activate(ToolContext c){} default void deactivate(){} }
public final class ToolManager { public void setActiveTool(Tool t); public Tool activeTool(); }
```

### `render` (no shading / no shadows)
```java
package com.threedjava.render;
public interface Renderer { void render(Scene scene, Viewport vp, java.awt.Graphics2D g); }
public final class WireframeRenderer implements Renderer { /* wireframe + grid + axes + selection */ }
public record ScreenPoint(double x,double y,double depth,boolean behindCamera){}
public final class Viewport { public int width,height; public Camera camera;
    public double aspect(); public com.threedjava.math.Mat4 viewProjection();
    public ScreenPoint projectToScreen(com.threedjava.math.Vec3 world, com.threedjava.math.Mat4 vp, com.threedjava.math.Mat4 model); }
public final class Picker { public static SceneObject pickObject(Scene s, Viewport vp, int sx, int sy); }
public final class RenderStyle { public boolean flatFill; public boolean grid; public boolean axes; public boolean vertices; }
```

### `io`
```java
package com.threedjava.io;
public final class ObjExporter { public static void export(Mesh m, java.nio.file.Path out, String name) throws java.io.IOException;
    public static void export(Scene s, java.nio.file.Path out) throws java.io.IOException; }
public final class ObjImporter { public static Mesh importMesh(java.nio.file.Path in) throws java.io.IOException; }
```

### `app`
```java
package com.threedjava.app;
public final class Main { public static void main(String[] args); }            // EDT; --smoke headless
public final class MainFrame extends javax.swing.JFrame { /* menus/toolbar/outliner/viewport */ }
public final class ViewportPanel extends javax.swing.JPanel { /* render + mouse + key */ }
```

## Build & run

```bash
cd scaffold
./build.sh                                              # javac -> build/classes, then SelfTest
java -cp build/classes com.threedjava.SelfTest          # headless verification
java -cp build/classes com.threedjava.app.Main          # Swing UI (needs a display)
# Maven alternative:  mvn -q compile && mvn -q exec:java -Dexec.mainClass=com.threedjava.app.Main
```

## What Sprint 1 implements vs leaves as TODO

**Implemented & verified:** full `math`; `Mesh` + rebuild + normals; all primitives; `MeshOps`
(extrude/inset/subdivide/triangulate/flip/recalc/mirror/array/weld/merge); scene + transforms +
camera; command stack + 4 commands; `WireframeRenderer` + `Viewport` + `Picker`; OBJ export +
import scaffold; Swing scaffold wiring; `SelfTest`.

**Compiling skeletons (light wiring, S2 to complete):** `Tool*`, `ToolManager`, `EditMode`, flat-fill
toggle, full interactive gizmos, element-mode editing.

**Explicitly absent:** shading, shadows, materials, lights, shader pipeline, rendering output,
half-edge, boolean, UV, rigging, animation, sculpting, modifiers, curves, native scene persistence.
