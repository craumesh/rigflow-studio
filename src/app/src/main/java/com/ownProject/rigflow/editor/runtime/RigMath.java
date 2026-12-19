package com.ownProject.rigflow.editor.runtime;

import java.lang.reflect.Array;

/**
 * RigFlow trigonometry and checked array-copy utilities used by bone, constraint,
 * attachment, and timeline runtime evaluation.
 */
public final class RigMath {
    public static final float DEG_TO_RAD = (float)(Math.PI / 180.0);
    public static final float RAD_TO_DEG = (float)(180.0 / Math.PI);

    private RigMath() {
    }

    public static float cosDeg(float degrees) {
        return (float)Math.cos(degrees * DEG_TO_RAD);
    }

    public static float sinDeg(float degrees) {
        return (float)Math.sin(degrees * DEG_TO_RAD);
    }

    public static float atan2(float y, float x) {
        return (float)Math.atan2(y, x);
    }

    public static void copyArray(Object src, int srcPos, Object dest, int destPos, int length) {
        if (src == null) {
            throw new IllegalArgumentException("src cannot be null.");
        }
        if (dest == null) {
            throw new IllegalArgumentException("dest cannot be null.");
        }
        try {
            System.arraycopy(src, srcPos, dest, destPos, length);
        } catch (ArrayIndexOutOfBoundsException ex) {
            throw new ArrayIndexOutOfBoundsException(
                "Src: " + Array.getLength(src) + ", " + srcPos
                + ", dest: " + Array.getLength(dest) + ", " + destPos
                + ", length: " + length);
        }
    }
}
