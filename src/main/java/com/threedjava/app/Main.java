package com.threedjava.app;

import javax.swing.SwingUtilities;
import java.io.File;
import java.io.PrintStream;

/** Entry point. Launches the Swing UI. Headless core verification lives in {@code com.threedjava.SelfTest}. */
public final class Main {

    public static void main(String[] args) throws Exception {
        int mcpPort = -1;
        String logPath = null;
        for (int i = 0; i < args.length; i++) {
            if ("--mcp-tcp".equals(args[i]) && i + 1 < args.length) {
                try { mcpPort = Integer.parseInt(args[++i]); } catch (NumberFormatException ignored) { }
            } else if ("--log".equals(args[i]) && i + 1 < args.length) {
                logPath = args[++i];
            }
        }
        if (logPath != null && !logPath.isBlank()) {
            File f = new File(logPath);
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            PrintStream ps = new PrintStream(f, "UTF-8");
            System.setOut(ps);
            System.setErr(ps);
        }
        final int port = mcpPort;
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
            if (port > 0) frame.startMcpTcp(port);
        });
    }
}
