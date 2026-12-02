package com.threedjava.app;

import javax.swing.SwingUtilities;

/** Entry point. {@code --smoke} runs headless core verification instead of launching UI. */
public final class Main {

    public static void main(String[] args) {
        boolean smoke = false;
        for (String a : args) if (a.equals("--smoke")) smoke = true;

        if (smoke) {
            int failures = com.threedjava.SelfTest.run();
            System.exit(failures == 0 ? 0 : 1);
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}
