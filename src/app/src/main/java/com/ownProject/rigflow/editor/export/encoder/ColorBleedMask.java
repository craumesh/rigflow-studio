package com.ownProject.rigflow.editor.export.encoder;

final class ColorBleedMask {
    final boolean[] blank;
    final int[] pending;
    final int[] changing;
    int pendingSize;
    int changingSize;

    ColorBleedMask(int[] rgb) {
        int size = rgb.length;
        this.blank = new boolean[size];
        this.pending = new int[size];
        this.changing = new int[size];
        for (int j = 0; j < size; ++j) {
            int argb = rgb[j];
            if (argb >>> 24 != 0) continue;
            this.blank[j] = true;
            this.pending[this.pendingSize] = j;
            ++this.pendingSize;
        }
    }
}

