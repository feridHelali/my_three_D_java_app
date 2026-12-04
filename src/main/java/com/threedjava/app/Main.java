package com.threedjava.app;

import javax.swing.SwingUtilities;

/** Entry point. Launches the Swing UI. Headless core verification lives in {@code com.threedjava.SelfTest}. */
public final class Main {

    public static void main(String[] args) {
        int mcpPort = -1;
        for (int i = 0; i < args.length; i++) {
            if ("--mcp-tcp".equals(args[i]) && i + 1 < args.length) {
                try { mcpPort = Integer.parseInt(args[++i]); } catch (NumberFormatException ignored) { }
            }
        }
        final int port = mcpPort;
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
            if (port > 0) frame.startMcpTcp(port);
        });
    }
}
