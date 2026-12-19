package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LameScaleFactorBands {
    int[] longBounds = new int[23];
    int[] shortBounds = new int[14];
    int[] psfb21Bounds = new int[7];
    int[] psfb12Bounds = new int[7];

    public LameScaleFactorBands() {
    }

    public LameScaleFactorBands(int[] longValues, int[] shortValues, int[] psfb21Values, int[] psfb12Values) {
        EditorGlobals.arrayCopy(longValues, 0, this.longBounds, 0, Math.min(longValues.length, this.longBounds.length));
        EditorGlobals.arrayCopy(shortValues, 0, this.shortBounds, 0, Math.min(shortValues.length, this.shortBounds.length));
        EditorGlobals.arrayCopy(psfb21Values, 0, this.psfb21Bounds, 0, Math.min(psfb21Values.length, this.psfb21Bounds.length));
        EditorGlobals.arrayCopy(psfb12Values, 0, this.psfb12Bounds, 0, Math.min(psfb12Values.length, this.psfb12Bounds.length));
    }
}

