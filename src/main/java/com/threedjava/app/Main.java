package com.threedjava.app;

import javax.swing.SwingUtilities;

/** Entry point. Launches the Swing UI. Headless core verification lives in {@code com.threedjava.SelfTest}. */
public final class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}
