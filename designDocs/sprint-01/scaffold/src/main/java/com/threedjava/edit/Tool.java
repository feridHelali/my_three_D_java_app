package com.threedjava.edit;

/** A modelling tool. Compiling scaffold; full interactive wiring is Sprint 2. */
public interface Tool {

    String id();
    String name();

    default void activate(ToolContext context) { }
    default void deactivate() { }
}
