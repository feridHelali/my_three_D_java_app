package com.threedjava.input;

/** What a rotation gesture should affect, decided contextually. */
public enum RotationTarget {
    /** Rotate the camera view. */
    VIEW,
    /** Rotate selected object(s). */
    OBJECT,
    /** Rotate selected element(s) (edit mode). */
    ELEMENT,
    /** Nothing to rotate. */
    NONE
}
