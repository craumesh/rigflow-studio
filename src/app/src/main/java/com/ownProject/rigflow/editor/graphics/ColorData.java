package com.ownProject.rigflow.editor.graphics;

public final class ColorData {
    public static int floatToIntColor(float packedColor) {
        int intBits = Float.floatToRawIntBits(packedColor);
        intBits |= (int)((intBits >>> 24) * 1.003937f) << 24;
        return intBits;
    }
}

