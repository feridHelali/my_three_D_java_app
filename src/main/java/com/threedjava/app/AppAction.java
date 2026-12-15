package com.threedjava.app;

/** S39.4b: minimal operator/action descriptor. */
final class AppAction {
    final String id;
    final String label;
    final Runnable run;

    AppAction(String id, String label, Runnable run) {
        this.id = id; this.label = label; this.run = run;
    }
}
