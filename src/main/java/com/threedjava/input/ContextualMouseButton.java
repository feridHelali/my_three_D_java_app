package com.threedjava.input;

/**
 * "Contextual mouse button" policy for **rotation control**.
 *
 * <p>Decides, from a {@link MouseContext}, **which** {@link MouseButton} starts rotation and
 * **what** rotates ({@link RotationTarget}). Nothing is hard-coded to a single button; the mapping
 * is configurable via {@link #setRotationButton} and the {@code *Rotation*} rules, with
 * Blender-style defaults.
 *
 * <h2>Defaults</h2>
 * <ul>
 *   <li>If hovering a **gizmo** handle, {@link MouseButton#LEFT} drags it (rotation target =
 *       OBJECT in object mode, ELEMENT in edit mode).</li>
 *   <li>If the **Rotate tool** is active and something is selected, {@link MouseButton#LEFT}
 *       rotates it (OBJECT/ELEMENT); empty space falls back to VIEW orbit.</li>
 *   <li>If something is selected and you press {@link MouseButton#MIDDLE} over it, it rotates the
 *       selection (OBJECT/ELEMENT); **MIDDLE-drag otherwise orbits the VIEW** (Blender-style).</li>
 *   <li>Otherwise {@link MouseButton#LEFT} orbits the **VIEW** (preserves Sprint-1 behavior).</li>
 * </ul>
 *
 * <p>{@link #rotationButton(MouseContext)} returns the resolved button for **object rotation**
 * specifically; {@link #viewOrbitButton()} is the button that orbits the view. Both coexist.
 */
public final class ContextualMouseButton {

    // view orbit (Blender MMB) vs object rotation are tracked separately.
    private MouseButton viewOrbitButton = MouseButton.MIDDLE;

    // configurable object-rotation button preference; null => use contextual defaults.
    private MouseButton forcedRotationButton = null;

    /** Which button orbits the **view** (not object rotation). Default MIDDLE (Blender). */
    public MouseButton viewOrbitButton() { return viewOrbitButton; }
    public void setViewOrbitButton(MouseButton b) { this.viewOrbitButton = b == null ? MouseButton.MIDDLE : b; }

    /** Force object-rotation to a specific button, or null for contextual defaults. */
    public void setRotationButton(MouseButton b) { this.forcedRotationButton = b; }
    public MouseButton forcedRotationButton() { return forcedRotationButton; }

    // ---------------------------------------------------------------- policy

    /** The button that starts **object/element rotation** in this context. */
    public MouseButton rotationButton(MouseContext ctx) {
        if (forcedRotationButton != null) return forcedRotationButton;
        if (ctx == null) return MouseButton.NONE;
        if (ctx.overGizmo()) return MouseButton.LEFT;
        if (ctx.rotateToolActive()) return MouseButton.LEFT;
        if (ctx.hasSelection() && ctx.overSelectedObject()) return MouseButton.MIDDLE;
        // default: object rotation not offered here -> the button would orbit the view instead
        return viewOrbitButton;
    }

    /** True if {@code button} would start rotation in this context. */
    public boolean startsRotation(MouseButton button, MouseContext ctx) {
        if (button == null || button == MouseButton.NONE) return false;
        if (rotationTarget(ctx) == RotationTarget.VIEW) return false; // view orbit, not object rotation
        return button == rotationButton(ctx);
    }

    /** What rotation would affect in this context. */
    public RotationTarget rotationTarget(MouseContext ctx) {
        if (ctx == null) return RotationTarget.NONE;

        // explicit rotate tool + selection => object/element rotation
        if (ctx.rotateToolActive()) {
            if (!ctx.hasSelection()) return RotationTarget.VIEW;
            return ctx.editMode() ? RotationTarget.ELEMENT : RotationTarget.OBJECT;
        }

        // gizmo => object/element rotation
        if (ctx.overGizmo()) return ctx.editMode() ? RotationTarget.ELEMENT : RotationTarget.OBJECT;

        // pressing the contextual button over a selected object => object/element rotation
        MouseButton btn = rotationButton(ctx);
        if (ctx.activeButton() == btn && ctx.hasSelection() && ctx.overSelectedObject()) {
            return ctx.editMode() ? RotationTarget.ELEMENT : RotationTarget.OBJECT;
        }

        // pressing view-orbit button => view rotation
        if (ctx.activeButton() == viewOrbitButton || ctx.overEmptySpace() || !ctx.hasSelection()) {
            return RotationTarget.VIEW;
        }

        // selection exists; not over it; not a known rotation trigger
        return ctx.hasSelection() ? (ctx.editMode() ? RotationTarget.ELEMENT : RotationTarget.OBJECT)
                                  : RotationTarget.VIEW;
    }

    /** Convenience: which target would `button` rotate in this context? */
    public RotationTarget rotationTargetFor(MouseButton button, MouseContext ctx) {
        if (ctx == null) return RotationTarget.NONE;
        MouseContext withButton = new MouseContext(
                ctx.hasSelection(), ctx.overSelectedObject(), ctx.overGizmo(), ctx.overEmptySpace(),
                ctx.editMode(), ctx.rotateToolActive(), ctx.snapHeld(), button);
        return rotationTarget(withButton);
    }
}
