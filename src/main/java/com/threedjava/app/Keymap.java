package com.threedjava.app;

import javax.swing.KeyStroke;
import java.util.HashMap;
import java.util.Map;

/** Keymap: action name -> KeyStroke. Customizable scaffold. */
public final class Keymap {

    private final Map<String, KeyStroke> bindings = new HashMap<>();

    public Keymap() { installDefaults(); }

    private void installDefaults() {
        bind("grab", KeyStroke.getKeyStroke('g'));
        bind("rotate", KeyStroke.getKeyStroke('r'));
        bind("scale", KeyStroke.getKeyStroke('s'));
        bind("undo", KeyStroke.getKeyStroke("control Z"));
        bind("redo", KeyStroke.getKeyStroke("control Y"));
        bind("redo2", KeyStroke.getKeyStroke("control shift Z"));
        bind("save", KeyStroke.getKeyStroke("control S"));
        bind("frame", KeyStroke.getKeyStroke('f'));
        bind("selectAll", KeyStroke.getKeyStroke("control A"));
        bind("delete", KeyStroke.getKeyStroke('x'));
        bind("add", KeyStroke.getKeyStroke("shift A"));
        bind("editMode", KeyStroke.getKeyStroke('\t'));
    }

    public void bind(String action, KeyStroke key) { bindings.put(action, key); }
    public KeyStroke keyFor(String action) { return bindings.get(action); }
    public Map<String, KeyStroke> bindings() { return bindings; }
}
