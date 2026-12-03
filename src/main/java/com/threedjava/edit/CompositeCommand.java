package com.threedjava.edit;

import java.util.ArrayList;
import java.util.List;

/** Groups commands into one undoable unit. */
public final class CompositeCommand implements Command {

    private final String name;
    private final List<Command> commands = new ArrayList<>();

    public CompositeCommand(String name) { this.name = name; }
    public CompositeCommand(String name, List<Command> commands) { this.name = name; this.commands.addAll(commands); }

    public void add(Command c) { commands.add(c); }

    @Override public void execute() { for (Command c : commands) c.execute(); }
    @Override public void undo() { for (int i = commands.size() - 1; i >= 0; i--) commands.get(i).undo(); }
    @Override public String name() { return name; }
}
