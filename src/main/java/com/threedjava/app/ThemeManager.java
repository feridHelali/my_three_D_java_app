package com.threedjava.app;

import com.threedjava.render.RenderStyle;

import java.awt.Component;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;

/**
 * Applies a {@link Theme} to Swing (LookAndFeel + colors) and to wireframe {@link RenderStyle}.
 *
 * <p>**macOS X (Aqua)**: on macOS uses {@code com.apple.laf.AquaLookAndFeel}; on other OSes
 * falls back to cross-platform/Nimbus + Aqua-like colors. Never requires shading/shadows.
 */
public final class ThemeManager {

    private Theme current = Theme.MACOS_X; // default: macOS Aqua

    public Theme current() { return current; }

    public void apply(Theme theme, Component root) {
        this.current = theme == null ? Theme.MACOS_X : theme;
        installLookAndFeel(current);
        applySwingColors(current);
        if (root != null) { root.repaint(); }
    }

    /** Render-style portion (viewport wireframe); returns a style configured for theme. */
    public RenderStyle renderStyle(Theme theme, RenderStyle base) {
        RenderStyle s = base == null ? new RenderStyle() : base;
        switch (theme == null ? Theme.best() : theme) {
            case MACOS_X -> macOsXRender(s);
            case DARK -> darkRender(s);
            case LIGHT -> lightRender(s);
        }
        return s;
    }

    public RenderStyle renderStyle(Theme theme) { return renderStyle(theme, new RenderStyle()); }

    // ---------------------------------------------------------------- LAF

    private void installLookAndFeel(Theme theme) {
        String[] candidates = switch (theme) {
            case MACOS_X -> new String[]{
                    "com.apple.laf.AquaLookAndFeel",                 // macOS X Aqua (macOS only)
                    "javax.swing.plaf.nimbus.NimbusLookAndFeel",      // fallback
                    UIManager.getCrossPlatformLookAndFeelClassName(),
            };
            case DARK -> new String[]{
                    "javax.swing.plaf.nimbus.NimbusLookAndFeel",
                    UIManager.getCrossPlatformLookAndFeelClassName(),
            };
            case LIGHT -> new String[]{
                    UIManager.getCrossPlatformLookAndFeelClassName(),
            };
        };
        for (String laf : candidates) {
            try {
                UIManager.setLookAndFeel(laf);
                return;
            } catch (Exception ignored) {
                // try next
            }
        }
    }

    private void applySwingColors(Theme theme) {
        Color windowBg, controlBg, text, accent, selectionBg, border;
        switch (theme) {
            case MACOS_X -> { // Aqua-ish
                windowBg = new Color(0xECECEC); controlBg = Color.WHITE; text = new Color(0x000000);
                accent = new Color(0x0063E1); selectionBg = new Color(0x0063E1); border = new Color(0xD1D1D1);
            }
            case DARK -> {
                windowBg = new Color(0x2B2B2B); controlBg = new Color(0x3C3C3C); text = new Color(0xE0E0E0);
                accent = new Color(0x4A88C7); selectionBg = new Color(0x2F5496); border = new Color(0x555555);
            }
            default -> {
                windowBg = new Color(0xF0F0F0); controlBg = Color.WHITE; text = Color.BLACK;
                accent = new Color(0x0063E1); selectionBg = new Color(0x0063E1); border = new Color(0xC0C0C0);
            }
        }

        UIManager.put("Panel.background", windowBg);
        UIManager.put("OptionPane.background", windowBg);
        UIManager.put("control", controlBg);
        UIManager.put("Button.background", controlBg);
        UIManager.put("Button.foreground", text);
        UIManager.put("Button.focus", accent);
        UIManager.put("ToggleButton.background", controlBg);
        UIManager.put("ToolBar.background", windowBg);
        UIManager.put("MenuBar.background", windowBg);
        UIManager.put("Menu.background", windowBg);
        UIManager.put("Menu.foreground", text);
        UIManager.put("MenuItem.background", controlBg);
        UIManager.put("MenuItem.foreground", text);
        UIManager.put("MenuItem.selectionBackground", selectionBg);
        UIManager.put("MenuItem.selectionForeground", Color.WHITE);
        UIManager.put("Menu.selectionBackground", selectionBg);
        UIManager.put("Menu.selectionForeground", Color.WHITE);
        UIManager.put("List.background", controlBg);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", selectionBg);
        UIManager.put("List.selectionForeground", Color.WHITE);
        UIManager.put("Tree.background", controlBg);
        UIManager.put("TextField.background", controlBg);
        UIManager.put("TextField.foreground", text);
        UIManager.put("SplitPane.background", windowBg);
        UIManager.put("TitledBorder.titleColor", text);
        UIManager.put("Label.foreground", text);
        UIManager.put("text", text);
        UIManager.put("textText", text);
        UIManager.put("controlText", text);
        UIManager.put("window", windowBg);
        UIManager.put("windowBorder", border);
        // macOS X typical font
        if (theme == Theme.MACOS_X) {
            Font f = new Font("SansSerif", Font.PLAIN, 13);
            UIManager.put("Button.font", f);
            UIManager.put("Label.font", f);
            UIManager.put("MenuItem.font", f);
            UIManager.put("Menu.font", f);
            UIManager.put("MenuBar.font", f);
            UIManager.put("List.font", f);
        }
    }

    // ---------------------------------------------------------------- render style

    private void macOsXRender(RenderStyle s) {
        s.background = new Color(0xE8E8E8);          // light canvas like Aqua; wireframe stays readable
        s.edge = new Color(0x2A2A2A);
        s.boundaryEdge = new Color(0x6A6A6A);
        s.edgeSelected = new Color(0x0063E1);        // macOS accent blue
        s.vertexColor = new Color(0x000000);
        s.vertexSelected = new Color(0x0063E1);
        s.objectSelected = new Color(0x0063E1);
        s.gridColor = new Color(0xCFCFCF);
        s.gridMajor = new Color(0xB8B8B8);
        s.flatFillColor = new Color(0xD8D8D8);       // UNLIT only; no shading/shadows
        // RGB axes preserved (Blender convention)
    }

    private void darkRender(RenderStyle s) {
        s.background = new Color(0x30, 0x30, 0x30);
        s.edge = new Color(0xD0, 0xD0, 0xD0);
        s.edgeSelected = new Color(0xFF, 0x9E, 0x3D);
        s.boundaryEdge = new Color(0x80, 0x80, 0x80);
        s.vertexColor = Color.WHITE;
        s.vertexSelected = new Color(0xFF, 0x9E, 0x3D);
        s.objectSelected = new Color(0xFF, 0xA0, 0x40);
        s.gridColor = new Color(0x55, 0x55, 0x55);
        s.gridMajor = new Color(0x70, 0x70, 0x70);
        s.flatFillColor = new Color(0x8A, 0x8A, 0x8A);
    }

    private void lightRender(RenderStyle s) { macOsXRender(s); }
}
