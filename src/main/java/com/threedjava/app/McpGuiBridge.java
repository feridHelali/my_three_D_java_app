package com.threedjava.app;

import com.threedjava.mcp.McpServer;

/** S44.3a: extracted GUI MCP TCP wiring (no behavior change). */
final class McpGuiBridge {
    private McpGuiBridge() {}

    static void start(MainFrame frame, int port) {
        McpServer server = new McpServer(frame.scene, frame.timelinePanel.animation);
        server.setRenderStyle(frame.viewportPanel.renderer().style);
        server.setOnSolarBodies(list -> { frame.solarBodies.clear(); frame.solarBodies.addAll(list); });
        server.setCommandStack(frame.commandStack, r -> {
            try { javax.swing.SwingUtilities.invokeAndWait(r); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        server.setUndoRedo(() -> javax.swing.SwingUtilities.invokeLater(() -> { frame.viewportPanel.undo(); frame.refreshOutliner(); frame.viewportPanel.repaint(); }),
                           () -> javax.swing.SwingUtilities.invokeLater(() -> { frame.viewportPanel.redo(); frame.refreshOutliner(); frame.viewportPanel.repaint(); }));
        server.setOnChange(() -> javax.swing.SwingUtilities.invokeLater(() -> {
            frame.refreshOutliner();
            frame.timelinePanel.syncUi();
            frame.viewportPanel.repaint();
        }));
        server.setActionBridge(
                () -> {
                    java.util.List<String[]> out = new java.util.ArrayList<>();
                    for (AppAction a : frame.buildCommandActions()) out.add(new String[]{a.id, a.label});
                    return out;
                },
                id -> {
                    final boolean[] ok = {false};
                    try {
                        javax.swing.SwingUtilities.invokeAndWait(() -> ok[0] = frame.runActionById(id));
                    } catch (Exception e) { return false; }
                    return ok[0];
                }
        );
        server.setLastActionInfo(() -> {
            String id = frame.lastActionId();
            return new String[]{frame.lastActionName(), id, frame.lastActionParam(id)};
        });
        server.setOperatorLogInfo(frame::operatorLogSnapshot);
        Thread t = new Thread(() -> {
            try { server.serveTcp(port); }
            catch (java.net.BindException e) { System.err.println("MCP TCP port " + port + " already in use (is another server running?). Skipping MCP TCP."); }
            catch (Exception e) { System.err.println("MCP TCP server error: " + e.getMessage()); }
        }, "mcp-tcp");
        t.setDaemon(true);
        t.start();
    }
}
