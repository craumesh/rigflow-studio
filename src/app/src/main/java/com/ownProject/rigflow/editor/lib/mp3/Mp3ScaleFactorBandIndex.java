package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3ScaleFactorBandIndex {
    public int[] longBands;
    public int[] shortBands;

    public Mp3ScaleFactorBandIndex() {
        this.longBands = new int[23];
        this.shortBands = new int[14];
    }

    public Mp3ScaleFactorBandIndex(int[] longBounds, int[] shortBounds) {
        this.longBands = longBounds;
        this.shortBands = shortBounds;
    }
}

