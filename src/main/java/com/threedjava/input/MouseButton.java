package com.threedjava.input;

/** Mouse buttons. {@link #NONE} = no button. */
public enum MouseButton {
    NONE,
    LEFT,
    MIDDLE,
    RIGHT;

    /** Map a Swing button constant (1=LEFT,2=MIDDLE,3=RIGHT; 0=none). */
    public static MouseButton fromSwing(int swingButton) {
        return switch (swingButton) {
            case 1 -> LEFT;
            case 2 -> MIDDLE;
            case 3 -> RIGHT;
            default -> NONE;
        };
    }
}
