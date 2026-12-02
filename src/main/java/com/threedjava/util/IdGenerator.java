package com.threedjava.util;

/** Monotonic integer id source. */
public final class IdGenerator {
    private int next = 0;
    public int next() { return next++; }
    public int peek() { return next; }
    public void reset() { next = 0; }
}
