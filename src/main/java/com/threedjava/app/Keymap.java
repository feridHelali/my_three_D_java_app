package com.threedjava.app;

import javax.swing.KeyStroke;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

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

    public Path defaultFile() { return Path.of(System.getProperty("user.home"), ".three_d_java_keymap.properties"); }

    public void save(Path file) throws IOException {
        Properties p = new Properties();
        for (var e : bindings.entrySet()) p.setProperty(e.getKey(), e.getValue() == null ? "" : e.getValue().toString());
        try (var w = Files.newBufferedWriter(file)) { p.store(w, "three_d_java keymap (MVP)"); }
    }

    public void load(Path file) throws IOException {
        if (!Files.exists(file)) return;
        Properties p = new Properties();
        try (var r = Files.newBufferedReader(file)) { p.load(r); }
        for (String name : p.stringPropertyNames()) {
            String v = p.getProperty(name, "").trim();
            if (v.isEmpty()) continue;
            KeyStroke ks = KeyStroke.getKeyStroke(v);
            if (ks != null) bindings.put(name, ks);
        }
    }
}
