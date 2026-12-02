package com.threedjava.edit;

import com.threedjava.scene.Scene;

/** What a {@link Tool} needs: scene + command stack. Viewport attached by app layer. */
public final class ToolContext {

    public final Scene scene;
    public final CommandStack commandStack;

    public ToolContext(Scene scene, CommandStack commandStack) {
        this.scene = scene;
        this.commandStack = commandStack;
    }
}
