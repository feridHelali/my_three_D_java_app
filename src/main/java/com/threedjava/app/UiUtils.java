package com.threedjava.app;

import javax.swing.JOptionPane;

/** S47.3a: small UI helpers extracted from MainFrame. */
final class UiUtils {
    private UiUtils() {}

    static void openContainingFolder(String path) {
        try {
            java.io.File f = new java.io.File(path);
            java.io.File dir = f.isDirectory() ? f : f.getParentFile();
            if (dir == null) return;
            if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(dir);
        } catch (Exception ignored) { }
    }

    static void showErrorDialog(java.awt.Component parent, String title, Throwable t) {
        String msg = t.getMessage() == null ? t.toString() : t.getMessage();
        if (msg.length() > 4000) msg = msg.substring(0, 4000) + "\n... (truncated)";
        javax.swing.JTextArea area = new javax.swing.JTextArea(msg, 12, 60);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(area);
        scroll.setPreferredSize(new java.awt.Dimension(700, 300));
        JOptionPane.showMessageDialog(parent, scroll, title, JOptionPane.ERROR_MESSAGE);
    }

    static double askDouble(java.awt.Component parent, String label, double def) {
        String s = JOptionPane.showInputDialog(parent, label, String.valueOf(def));
        if (s == null || s.isBlank()) return def;
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }

    static void cleanupFrames(java.nio.file.Path dir, int start, int end) {
        for (int f = start; f <= end; f++) {
            try { java.nio.file.Files.deleteIfExists(dir.resolve(String.format("frame_%05d.png", f))); } catch (Exception ignored) {}
        }
        try { java.nio.file.Files.deleteIfExists(dir); } catch (Exception ignored) {}
    }

    static String shortMsg(Throwable t) {
        String m = t.getMessage();
        if (m == null) return t.getClass().getSimpleName();
        m = m.replaceAll("\\s+", " ").trim();
        return m.length() > 180 ? m.substring(0, 180) + "..." : m;
    }
}
