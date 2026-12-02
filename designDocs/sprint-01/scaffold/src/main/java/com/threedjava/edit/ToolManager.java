package com.threedjava.edit;

/** Tracks the active tool. */
public final class ToolManager {

    private Tool activeTool;

    public void setActiveTool(Tool tool) {
        if (activeTool != null) activeTool.deactivate();
        this.activeTool = tool;
        // caller supplies context on activation
    }

    public void setActiveTool(Tool tool, ToolContext context) {
        if (activeTool != null) activeTool.deactivate();
        this.activeTool = tool;
        if (tool != null) tool.activate(context);
    }

    public Tool activeTool() { return activeTool; }
}
