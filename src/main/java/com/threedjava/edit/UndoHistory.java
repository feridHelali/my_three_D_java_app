package com.threedjava.edit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Named undo history view over a {@link CommandStack}-style stack. */
public final class UndoHistory {

    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();

    public void push(Command c) { undo.push(c); redo.clear(); }
    public boolean undo() { if (undo.isEmpty()) return false; Command c = undo.pop(); c.undo(); redo.push(c); return true; }
    public boolean redo() { if (redo.isEmpty()) return false; Command c = redo.pop(); c.execute(); undo.push(c); return true; }

    public List<String> undoNames() { List<String> n = new ArrayList<>(); for (Command c : undo) n.add(c.name()); return n; }
    public List<String> redoNames() { List<String> n = new ArrayList<>(); for (Command c : redo) n.add(c.name()); return n; }
    public int size() { return undo.size(); }
    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }
}
