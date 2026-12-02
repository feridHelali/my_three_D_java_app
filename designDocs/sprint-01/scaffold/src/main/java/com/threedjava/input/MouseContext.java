package com.threedjava.input;

/**
 * Snapshot of the situation when a mouse button is pressed, used by
 * {@link ContextualMouseButton} to decide which button starts rotation and what rotates.
 */
public record MouseContext(
        boolean hasSelection,
        boolean overSelectedObject,
        boolean overGizmo,
        boolean overEmptySpace,
        boolean editMode,
        boolean rotateToolActive,
        boolean snapHeld,
        MouseButton activeButton
) {

    /** Convenience builder with safe defaults. */
    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private boolean hasSelection;
        private boolean overSelectedObject;
        private boolean overGizmo;
        private boolean overEmptySpace = true;
        private boolean editMode;
        private boolean rotateToolActive;
        private boolean snapHeld;
        private MouseButton activeButton = MouseButton.NONE;

        public Builder hasSelection(boolean v) { this.hasSelection = v; return this; }
        public Builder overSelectedObject(boolean v) { this.overSelectedObject = v; return this; }
        public Builder overGizmo(boolean v) { this.overGizmo = v; return this; }
        public Builder overEmptySpace(boolean v) { this.overEmptySpace = v; return this; }
        public Builder editMode(boolean v) { this.editMode = v; return this; }
        public Builder rotateToolActive(boolean v) { this.rotateToolActive = v; return this; }
        public Builder snapHeld(boolean v) { this.snapHeld = v; return this; }
        public Builder activeButton(MouseButton v) { this.activeButton = v; return this; }

        public MouseContext build() {
            return new MouseContext(hasSelection, overSelectedObject, overGizmo, overEmptySpace,
                    editMode, rotateToolActive, snapHeld, activeButton);
        }
    }
}
