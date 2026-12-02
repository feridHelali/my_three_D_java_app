package com.threedjava.edit;

/** An undoable command. */
public interface Command {

    /** Apply / redo the effect. */
    void execute();

    /** Revert the effect. */
    void undo();

    /** Human-readable name (for menus/history). */
    String name();
}
