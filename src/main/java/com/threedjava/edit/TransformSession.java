package com.threedjava.edit;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.mesh.Edge;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Vertex;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;
import com.threedjava.scene.TransformOrientation;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Interactive transform session for **Grab (G) / Rotate (R) / Scale (S)**. Mutates the object
 * or selected mesh elements live; produces a **single** undoable command on {@link #commit};
 * {@link #cancel} restores. Pure Java (no AWT).
 */
public final class TransformSession {

    public enum Mode { GRAB, ROTATE, SCALE }

    private final SceneObject object;
    private final Transform before;
    private final Mode mode;
    private Axis axis = null;
    private boolean planeConstraint = false; // Shift+X/Y/Z => exclude axis (plane)
    private boolean snap = false;
    private final double snapIncrementDeg;
    private double snapGrid;
    private final RotationController rotation = new RotationController();
    private TransformOrientation orientation = TransformOrientation.GLOBAL;
    // view basis (updated on drag)
    private Vec3 viewRight = Vec3.UNIT_X;
    private Vec3 viewUp = Vec3.UNIT_Y;
    private com.threedjava.scene.Pivot pivot = com.threedjava.scene.Pivot.OBJECT_ORIGIN;
    private Vec3 cursorWorld = Vec3.ZERO;

    // element-mode: transform selected mesh vertices instead of object transform
    private final boolean elementMode;
    private final int[] affectedVerts;
    private final Vec3[] beforeLocalPos;
    private final Vec3 elementCenterLocal;
    // proportional edit MVP (vertex grab only)
    private boolean proportional;
    private double proportionalRadius = 1.0;
    private final Vec3[] allBeforeLocal;

    public TransformSession(SceneObject object, Mode mode, Axis axis, boolean snap) {
        this(object, mode, axis, snap, TransformOrientation.GLOBAL);
    }

    public TransformSession(SceneObject object, Mode mode, Axis axis, boolean snap, TransformOrientation orientation) {
        this.object = object;
        this.before = object.transform.copy();
        this.mode = mode;
        this.axis = axis;
        this.snap = snap;
        this.snapIncrementDeg = rotation.snapIncrementDeg;
        this.snapGrid = 1.0;
        this.orientation = orientation == null ? TransformOrientation.GLOBAL : orientation;

        int[] verts = collectSelectedVerts(object);
        this.elementMode = verts.length > 0;
        this.affectedVerts = verts;
        this.beforeLocalPos = new Vec3[verts.length];
        Vec3 center = Vec3.ZERO;
        for (int i = 0; i < verts.length; i++) {
            Vec3 p = object.mesh.vertex(verts[i]).position;
            beforeLocalPos[i] = p;
            center = center.add(p);
        }
        this.elementCenterLocal = verts.length == 0 ? Vec3.ZERO : center.mul(1.0 / verts.length);
        this.allBeforeLocal = new Vec3[object.mesh.vertexCount()];
        for (int i = 0; i < allBeforeLocal.length; i++) this.allBeforeLocal[i] = object.mesh.vertex(i).position;
    }

    private static int[] collectSelectedVerts(SceneObject obj) {
        Set<Integer> set = new LinkedHashSet<>();
        for (Vertex v : obj.mesh.vertices()) if (v.selected) set.add(v.id);
        for (Edge e : obj.mesh.edges()) if (e.selected) { set.add(e.a); set.add(e.b); }
        for (Face f : obj.mesh.faces()) if (f.selected) for (int vi : f.verts) set.add(vi);
        int[] a = new int[set.size()]; int i = 0;
        for (int v : set) a[i++] = v;
        return a;
    }

    // ---------------------------------------------------------------- state

    public SceneObject object() { return object; }
    public Mode mode() { return mode; }
    public Transform before() { return before; }
    public Axis axis() { return axis; }
    public boolean snap() { return snap; }
    public void setSnapGrid(double g) { this.snapGrid = Math.max(1e-6, g); }
    public double snapGrid() { return snapGrid; }
    public boolean elementMode() { return elementMode; }
    public TransformOrientation orientation() { return orientation; }
    public void setOrientation(TransformOrientation o) { this.orientation = o == null ? TransformOrientation.GLOBAL : o; }
    public void setPivot(com.threedjava.scene.Pivot p, Vec3 cursorWorld) { this.pivot = p == null ? com.threedjava.scene.Pivot.OBJECT_ORIGIN : p; this.cursorWorld = cursorWorld == null ? Vec3.ZERO : cursorWorld; }
    public void setProportional(boolean enabled, double radius) { this.proportional = enabled; this.proportionalRadius = Math.max(0.001, radius); }
    public boolean planeConstraint() { return planeConstraint; }
    public void setAxis(Axis axis) { this.axis = axis; this.planeConstraint = false; }
    public void setPlaneConstraint(Axis axis) { this.axis = axis; this.planeConstraint = (axis != null); }
    public void clearAxis() { this.axis = null; this.planeConstraint = false; }
    public void setSnap(boolean snap) { this.snap = snap; }
    public void toggleSnap() { this.snap = !this.snap; }

    // ---------------------------------------------------------------- drag

    public void drag(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        this.viewRight = right; this.viewUp = up;
        if (elementMode) dragElements(dx, dy, worldPerPixel, right, up);
        else switch (mode) {
            case GRAB -> grabObject(dx, dy, worldPerPixel, right, up);
            case ROTATE -> rotateObject(dx, dy);
            case SCALE -> scaleObject(dx, dy);
        }
    }

    private void dragElements(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        switch (mode) {
            case GRAB -> grabElements(dx, dy, worldPerPixel, right, up);
            case ROTATE -> rotateElements(dx, dy);
            case SCALE -> scaleElements(dx, dy);
        }
    }

    private void grabObject(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        Vec3 move = right.mul(dx * worldPerPixel).add(up.mul(-dy * worldPerPixel));
        move = constrainVector(move);
        Vec3 newPos = before.position.add(move);
        if (snap && snapGrid > 0) newPos = snapVec(newPos, snapGrid);
        object.transform.position = newPos;
    }

    private void grabElements(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        Vec3 worldMove = right.mul(dx * worldPerPixel).add(up.mul(-dy * worldPerPixel));
        worldMove = constrainVector(worldMove);
        Mat4 invModel = object.modelMatrix().inverse();
        Vec3 localDelta = invModel.transformVector(worldMove);
        if (snap && snapGrid > 0) localDelta = snapVec(localDelta, snapGrid);

        if (proportional && mode == Mode.GRAB) {
            java.util.HashSet<Integer> selected = new java.util.HashSet<>();
            for (int v : affectedVerts) selected.add(v);
            double r = proportionalRadius;
            for (int i = 0; i < object.mesh.vertexCount(); i++) {
                Vec3 beforeP = allBeforeLocal[i];
                double w;
                if (selected.contains(i)) {
                    w = 1.0;
                } else {
                    double d = beforeP.distance(elementCenterLocal);
                    if (d >= r) continue;
                    double t = 1.0 - (d / r);
                    w = t * t * (3 - 2 * t); // smoothstep falloff
                }
                object.mesh.vertex(i).position = beforeP.add(localDelta.mul(w));
            }
        } else {
            for (int i = 0; i < affectedVerts.length; i++) {
                object.mesh.vertex(affectedVerts[i]).position = beforeLocalPos[i].add(localDelta);
            }
        }
        object.mesh.rebuild();
    }

    private void rotateObject(double dx, double dy) {
        double angle = (dx + dy) * 0.01;
        if (axis != null) {
            Vec3 delta = rotation.eulerDeltaForAxis(axis, angle);
            object.transform.rotation = before.rotation.add(delta);
        } else {
            object.transform.rotation = before.rotation.add(new Vec3(angle * 0.3, angle * 0.3, angle));
        }
        if (snap) object.transform.rotation = rotation.snapEuler(object.transform.rotation, snapIncrementDeg, true);
    }

    private Vec3 pivotLocal() {
        if (pivot == com.threedjava.scene.Pivot.CURSOR) return object.modelMatrix().inverse().transformPoint(cursorWorld);
        if (pivot == com.threedjava.scene.Pivot.WORLD_ORIGIN) return object.modelMatrix().inverse().transformPoint(Vec3.ZERO);
        return elementCenterLocal; // SELECTION_CENTER / OBJECT_ORIGIN / default
    }

    private void rotateElements(double dx, double dy) {
        double angle = (dx + dy) * 0.01;
        if (snap) angle = Math.toRadians(Math.round(Math.toDegrees(angle) / snapIncrementDeg) * snapIncrementDeg);
        Vec3 ax = axis == null ? Vec3.UNIT_Z : switch (axis) { case X -> Vec3.UNIT_X; case Y -> Vec3.UNIT_Y; case Z -> Vec3.UNIT_Z; };
        Vec3 pivotPt = pivotLocal();
        if (proportional) {
            java.util.HashSet<Integer> selected = new java.util.HashSet<>();
            for (int v : affectedVerts) selected.add(v);
            double r = proportionalRadius;
            for (int i = 0; i < object.mesh.vertexCount(); i++) {
                Vec3 beforeP = allBeforeLocal[i];
                double w;
                if (selected.contains(i)) w = 1.0;
                else { double d = beforeP.distance(elementCenterLocal); if (d >= r) continue; double t = 1.0 - (d / r); w = t*t*(3-2*t); }
                Vec3 p = beforeP.sub(pivotPt);
                Vec3 rr = rotateAroundAxis(p, ax, angle * w);
                object.mesh.vertex(i).position = pivotPt.add(rr);
            }
        } else {
            for (int i = 0; i < affectedVerts.length; i++) {
                Vec3 p = beforeLocalPos[i].sub(pivotPt);
                Vec3 rr = rotateAroundAxis(p, ax, angle);
                object.mesh.vertex(affectedVerts[i]).position = pivotPt.add(rr);
            }
        }
        object.mesh.rebuild();
    }

    private void scaleObject(double dx, double dy) {
        double factor = Math.max(0.01, 1.0 + (dx - dy) * 0.005);
        Vec3 newScale;
        if (axis != null) {
            double s = Math.max(0.01, switch (axis) {
                case X -> before.scale.x; case Y -> before.scale.y; case Z -> before.scale.z;
            } * factor);
            if (planeConstraint) {
                newScale = switch (axis) {
                    case X -> new Vec3(before.scale.x, before.scale.y * factor, before.scale.z * factor);
                    case Y -> new Vec3(before.scale.x * factor, before.scale.y, before.scale.z * factor);
                    case Z -> new Vec3(before.scale.x * factor, before.scale.y * factor, before.scale.z);
                };
            } else {
                newScale = switch (axis) {
                    case X -> new Vec3(s, before.scale.y, before.scale.z);
                    case Y -> new Vec3(before.scale.x, s, before.scale.z);
                    case Z -> new Vec3(before.scale.x, before.scale.y, s);
                };
            }
        } else {
            newScale = before.scale.mul(factor);
        }
        object.transform.scale = newScale;
    }

    private void scaleElements(double dx, double dy) {
        double factor = Math.max(0.01, 1.0 + (dx - dy) * 0.005);
        Vec3 pivotPt = pivotLocal();
        java.util.function.BiFunction<Vec3, Double, Vec3> scaled = (p, f) -> {
            if (axis == null) return p.mul(f);
            if (planeConstraint) {
                return switch (axis) {
                    case X -> new Vec3(p.x, p.y * f, p.z * f);
                    case Y -> new Vec3(p.x * f, p.y, p.z * f);
                    case Z -> new Vec3(p.x * f, p.y * f, p.z);
                };
            }
            return switch (axis) {
                case X -> new Vec3(p.x * f, p.y, p.z);
                case Y -> new Vec3(p.x, p.y * f, p.z);
                case Z -> new Vec3(p.x, p.y, p.z * f);
            };
        };
        if (proportional) {
            java.util.HashSet<Integer> selected = new java.util.HashSet<>();
            for (int v : affectedVerts) selected.add(v);
            double r = proportionalRadius;
            for (int i = 0; i < object.mesh.vertexCount(); i++) {
                Vec3 beforeP = allBeforeLocal[i];
                double w;
                if (selected.contains(i)) w = 1.0;
                else { double d = beforeP.distance(elementCenterLocal); if (d >= r) continue; double t = 1.0 - (d / r); w = t*t*(3-2*t); }
                Vec3 p = beforeP.sub(pivotPt);
                double fw = 1.0 + (factor - 1.0) * w;
                object.mesh.vertex(i).position = pivotPt.add(scaled.apply(p, fw));
            }
        } else {
            for (int i = 0; i < affectedVerts.length; i++) {
                Vec3 p = beforeLocalPos[i].sub(pivotPt);
                object.mesh.vertex(affectedVerts[i]).position = pivotPt.add(scaled.apply(p, factor));
            }
        }
        object.mesh.rebuild();
    }

    private static Vec3 rotateAroundAxis(Vec3 v, Vec3 axis, double angle) {
        // Rodrigues' rotation
        double c = Math.cos(angle), s = Math.sin(angle);
        return v.mul(c).add(axis.cross(v).mul(s)).add(axis.mul(axis.dot(v) * (1 - c)));
    }

    private Vec3 axisVector() {
        Vec3 a = switch (axis == null ? Axis.X : axis) {
            case X -> Vec3.UNIT_X; case Y -> Vec3.UNIT_Y; case Z -> Vec3.UNIT_Z;
        };
        if (orientation == TransformOrientation.LOCAL) {
            a = object.modelMatrix().transformVector(a).normalized();
        } else if (orientation == TransformOrientation.VIEW) {
            a = switch (axis == null ? Axis.X : axis) {
                case X -> viewRight;
                case Y -> viewUp;
                case Z -> viewRight.cross(viewUp).normalized();
            };
        } else if (orientation == TransformOrientation.NORMAL) {
            Vec3 n = averageSelectedNormalLocal();
            if (n.length() > 1e-9) {
                Vec3 worldN = object.modelMatrix().transformVector(n).normalized();
                // build basis: Z = normal, X = tangent, Y = bitangent
                Vec3 ref = Math.abs(worldN.dot(Vec3.UNIT_Y)) > 0.9 ? Vec3.UNIT_X : Vec3.UNIT_Y;
                Vec3 tx = ref.cross(worldN).normalized();
                Vec3 ty = worldN.cross(tx).normalized();
                a = switch (axis == null ? Axis.Z : axis) { case X -> tx; case Y -> ty; case Z -> worldN; };
            }
        }
        return a;
    }

    private Vec3 averageSelectedNormalLocal() {
        Vec3 sum = Vec3.ZERO;
        for (com.threedjava.mesh.Face f : object.mesh.faces()) if (f.selected) sum = sum.add(f.normal);
        if (sum.length() > 1e-9) return sum.normalized();
        for (com.threedjava.mesh.Edge e : object.mesh.edges()) if (e.selected) {
            Vec3 d = object.mesh.vertex(e.b).position.sub(object.mesh.vertex(e.a).position);
            sum = sum.add(d);
        }
        if (sum.length() > 1e-9) return sum.normalized();
        for (com.threedjava.mesh.Vertex v : object.mesh.vertices()) if (v.selected) sum = sum.add(v.normal);
        if (sum.length() > 1e-9) return sum.normalized();
        // fallback: object up
        return Vec3.UNIT_Z;
    }

    private Vec3 constrainVector(Vec3 v) {
        if (axis == null) return v;
        Vec3 a = axisVector();
        Vec3 along = a.mul(v.dot(a));
        return planeConstraint ? v.sub(along) : along;
    }

    private static Vec3 snapVec(Vec3 v, double inc) {
        return new Vec3(Math.round(v.x / inc) * inc, Math.round(v.y / inc) * inc, Math.round(v.z / inc) * inc);
    }

    /** Restore original state without ending the session (used when numeric buffer becomes empty). */
    public void resetPreview() {
        if (elementMode) {
            for (int i = 0; i < object.mesh.vertexCount() && i < allBeforeLocal.length; i++) object.mesh.vertex(i).position = allBeforeLocal[i];
            object.mesh.rebuild();
        } else {
            object.transform.copyFrom(before);
        }
    }

    // ---------------------------------------------------------------- numeric preview

    /**
     * Live-preview a numeric value (Blender-like). Resets to the original state then applies
     * the value. For GRAB value is distance along axis; for ROTATE degrees; for SCALE factor.
     * Supports object mode and element mode (selected vertices/edges/faces).
     */
    public void previewNumeric(double value) {
        if (elementMode) {
            previewNumericElements(value);
            return;
        }
        object.transform.copyFrom(before);
        switch (mode) {
            case GRAB -> {
                if (axis == null || planeConstraint) return; // ambiguous without single axis
                Vec3 a = axisVector();
                object.transform.position = before.position.add(a.mul(value));
            }
            case ROTATE -> {
                double rad = value; // numeric input is in radians (matches existing behavior)
                if (axis != null) {
                    Vec3 delta = rotation.eulerDeltaForAxis(axis, rad);
                    // keep orientation consistent with drag behavior
                    object.transform.rotation = before.rotation.add(delta);
                } else {
                    // default: rotate around Z (matches drag default)
                    object.transform.rotation = before.rotation.add(new Vec3(0, 0, rad));
                }
            }
            case SCALE -> {
                double f = value;
                if (axis == null) {
                    object.transform.scale = new Vec3(before.scale.x * f, before.scale.y * f, before.scale.z * f);
                } else if (planeConstraint) {
                    object.transform.scale = switch (axis) {
                        case X -> new Vec3(before.scale.x, before.scale.y * f, before.scale.z * f);
                        case Y -> new Vec3(before.scale.x * f, before.scale.y, before.scale.z * f);
                        case Z -> new Vec3(before.scale.x * f, before.scale.y * f, before.scale.z);
                    };
                } else {
                    object.transform.scale = switch (axis) {
                        case X -> new Vec3(before.scale.x * f, before.scale.y, before.scale.z);
                        case Y -> new Vec3(before.scale.x, before.scale.y * f, before.scale.z);
                        case Z -> new Vec3(before.scale.x, before.scale.y, before.scale.z * f);
                    };
                }
            }
        }
    }

    private void previewNumericElements(double value) {
        // reset affected verts to before state
        for (int i = 0; i < affectedVerts.length; i++) object.mesh.vertex(affectedVerts[i]).position = beforeLocalPos[i];
        if (proportional) {
            for (int i = 0; i < object.mesh.vertexCount() && i < allBeforeLocal.length; i++) object.mesh.vertex(i).position = allBeforeLocal[i];
        }
        switch (mode) {
            case GRAB -> {
                if (axis == null || planeConstraint) { object.mesh.rebuild(); return; }
                Vec3 d = switch (axis) { case X -> new Vec3(value,0,0); case Y -> new Vec3(0,value,0); case Z -> new Vec3(0,0,value); };
                if (proportional) {
                    java.util.HashSet<Integer> selected = new java.util.HashSet<>();
                    for (int vtx : affectedVerts) selected.add(vtx);
                    double r = proportionalRadius;
                    for (int i = 0; i < object.mesh.vertexCount(); i++) {
                        Vec3 beforeP = allBeforeLocal[i];
                        double w;
                        if (selected.contains(i)) w = 1.0;
                        else { double dd = beforeP.distance(elementCenterLocal); if (dd >= r) continue; double t = 1.0 - (dd / r); w = t*t*(3-2*t); }
                        object.mesh.vertex(i).position = beforeP.add(d.mul(w));
                    }
                } else {
                    for (int i = 0; i < affectedVerts.length; i++) object.mesh.vertex(affectedVerts[i]).position = beforeLocalPos[i].add(d);
                }
            }
            case ROTATE -> {
                double ang = value; // radians
                Vec3 ax = axis == null ? Vec3.UNIT_Z : switch (axis) { case X -> Vec3.UNIT_X; case Y -> Vec3.UNIT_Y; case Z -> Vec3.UNIT_Z; };
                Vec3 pivotPt = pivotLocal();
                if (proportional) {
                    java.util.HashSet<Integer> selected = new java.util.HashSet<>();
                    for (int vtx : affectedVerts) selected.add(vtx);
                    double r = proportionalRadius;
                    for (int i = 0; i < object.mesh.vertexCount(); i++) {
                        Vec3 beforeP = allBeforeLocal[i];
                        double w;
                        if (selected.contains(i)) w = 1.0;
                        else { double dd = beforeP.distance(elementCenterLocal); if (dd >= r) continue; double t = 1.0 - (dd / r); w = t*t*(3-2*t); }
                        Vec3 p = beforeP.sub(pivotPt);
                        Vec3 rr = rotateAroundAxis(p, ax, ang * w);
                        object.mesh.vertex(i).position = pivotPt.add(rr);
                    }
                } else {
                    for (int i = 0; i < affectedVerts.length; i++) {
                        Vec3 p = beforeLocalPos[i].sub(pivotPt);
                        Vec3 rr = rotateAroundAxis(p, ax, ang);
                        object.mesh.vertex(affectedVerts[i]).position = pivotPt.add(rr);
                    }
                }
            }
            case SCALE -> {
                double factor = value;
                java.util.function.Function<Double, Vec3> scaleVec = (f) -> {
                    if (axis == null) return new Vec3(f,f,f);
                    if (planeConstraint) {
                        return switch (axis) { case X -> new Vec3(1,f,f); case Y -> new Vec3(f,1,f); case Z -> new Vec3(f,f,1); };
                    }
                    return switch (axis) { case X -> new Vec3(f,1,1); case Y -> new Vec3(1,f,1); case Z -> new Vec3(1,1,f); };
                };
                Vec3 s = scaleVec.apply(factor);
                Vec3 pivotPt = pivotLocal();
                if (proportional) {
                    java.util.HashSet<Integer> selected = new java.util.HashSet<>();
                    for (int vtx : affectedVerts) selected.add(vtx);
                    double r = proportionalRadius;
                    for (int i = 0; i < object.mesh.vertexCount(); i++) {
                        Vec3 beforeP = allBeforeLocal[i];
                        double w;
                        if (selected.contains(i)) w = 1.0;
                        else { double dd = beforeP.distance(elementCenterLocal); if (dd >= r) continue; double t = 1.0 - (dd / r); w = t*t*(3-2*t); }
                        Vec3 p = beforeP.sub(pivotPt);
                        double fw = 1.0 + (factor - 1.0) * w;
                        Vec3 sv = scaleVec.apply(fw);
                        object.mesh.vertex(i).position = pivotPt.add(new Vec3(p.x*sv.x, p.y*sv.y, p.z*sv.z));
                    }
                } else {
                    for (int i = 0; i < affectedVerts.length; i++) {
                        Vec3 p = beforeLocalPos[i].sub(pivotPt);
                        object.mesh.vertex(affectedVerts[i]).position = pivotPt.add(new Vec3(p.x*s.x, p.y*s.y, p.z*s.z));
                    }
                }
            }
        }
        object.mesh.rebuild();
    }

    // ---------------------------------------------------------------- finish

    /** Commits the transform. Returns the committed command, or null if nothing changed. */
    public Command commit(CommandStack stack) {
        Command cmd = buildCommand();
        if (cmd == null || stack == null) return null;
        stack.execute(cmd);
        return cmd;
    }

    /** Builds the command for this transform without executing it. Returns null if unchanged. */
    public Command buildCommand() {
        if (elementMode) {
            if (proportional && elementMode) {
                java.util.ArrayList<Integer> ids = new java.util.ArrayList<>();
                java.util.ArrayList<Vec3> befores = new java.util.ArrayList<>();
                java.util.ArrayList<Vec3> afters = new java.util.ArrayList<>();
                for (int i = 0; i < object.mesh.vertexCount(); i++) {
                    Vec3 b = allBeforeLocal[i];
                    Vec3 a = object.mesh.vertex(i).position;
                    if (b.distance(a) > 1e-12) { ids.add(i); befores.add(b); afters.add(a); }
                }
                if (ids.isEmpty()) return null;
                int[] vIds = new int[ids.size()]; Vec3[] bpos = new Vec3[ids.size()]; Vec3[] apos = new Vec3[ids.size()];
                for (int i=0;i<ids.size();i++) { vIds[i]=ids.get(i); bpos[i]=befores.get(i); apos[i]=afters.get(i); }
                return new ElementMoveCommand(object, vIds, bpos, apos, name() + " (Proportional)");
            }
            Vec3[] afterPos = new Vec3[affectedVerts.length];
            for (int i = 0; i < affectedVerts.length; i++) afterPos[i] = object.mesh.vertex(affectedVerts[i]).position;
            // only commit if changed
            boolean changed = false;
            for (int i = 0; i < affectedVerts.length; i++) {
                if (beforeLocalPos[i].distance(afterPos[i]) > 1e-12) { changed = true; break; }
            }
            if (!changed) return null;
            return new ElementMoveCommand(object, affectedVerts, beforeLocalPos, afterPos, name());
        } else {
            Transform after = object.transform.copy();
            boolean changed = before.position.distance(after.position) > 1e-12
                    || before.rotation.distance(after.rotation) > 1e-12
                    || before.scale.distance(after.scale) > 1e-12;
            if (!changed) return null;
            return new TransformCommand(object, before, after, name());
        }
    }

    /** True when this session represents an object transform (not element/mesh vertex move). */
    public boolean isObjectTransform() { return !elementMode; }

    public void cancel() {
        if (elementMode) {
            if (proportional && elementMode) {
                for (int i = 0; i < object.mesh.vertexCount() && i < allBeforeLocal.length; i++) object.mesh.vertex(i).position = allBeforeLocal[i];
                object.mesh.rebuild();
                return;
            }
            for (int i = 0; i < affectedVerts.length; i++) object.mesh.vertex(affectedVerts[i]).position = beforeLocalPos[i];
            object.mesh.rebuild();
        } else {
            object.transform.copyFrom(before);
        }
    }

    public String name() {
        String base = switch (mode) { case GRAB -> "Grab"; case ROTATE -> "Rotate"; case SCALE -> "Scale"; };
        return base + (elementMode ? " Elements" : "") + " " + object.name;
    }

    /** Undoable element vertex-position command. */
    static final class ElementMoveCommand implements Command {
        private final SceneObject obj;
        private final int[] verts;
        private final Vec3[] before;
        private final Vec3[] after;
        private final String name;
        ElementMoveCommand(SceneObject obj, int[] verts, Vec3[] before, Vec3[] after, String name) {
            this.obj = obj; this.verts = verts; this.before = before; this.after = after; this.name = name;
        }
        @Override public void execute() { apply(after); }
        @Override public void undo() { apply(before); }
        @Override public String name() { return name; }
        private void apply(Vec3[] pos) {
            for (int i = 0; i < verts.length; i++) {
                if (verts[i] < obj.mesh.vertexCount()) obj.mesh.vertex(verts[i]).position = pos[i];
            }
            obj.mesh.rebuild();
        }
    }
}
