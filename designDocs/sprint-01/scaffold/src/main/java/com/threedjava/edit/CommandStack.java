package com.threedjava.edit;

import java.util.ArrayDeque;
import java.util.Deque;

/** Undo/redo command stack. Executing a new command clears the redo stack. */
public final class CommandStack {

    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();

    /** Execute and record {@code command}. */
    public void execute(Command command) {
        command.execute();
        undo.push(command);
        redo.clear();
    }

    public boolean undo() {
        if (undo.isEmpty()) return false;
        Command c = undo.pop();
        c.undo();
        redo.push(c);
        return true;
    }

    public boolean redo() {
        if (redo.isEmpty()) return false;
        Command c = redo.pop();
        c.execute();
        undo.push(c);
        return true;
    }

    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }

    public int undoSize() { return undo.size(); }
    public int redoSize() { return redo.size(); }

    public String peekUndoName() { return undo.isEmpty() ? null : undo.peek().name(); }
    public String peekRedoName() { return redo.isEmpty() ? null : redo.peek().name(); }

    public void clear() { undo.clear(); redo.clear(); }
}
