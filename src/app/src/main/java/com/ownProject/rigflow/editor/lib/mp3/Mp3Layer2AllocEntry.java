package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3Layer2AllocEntry {
    short bits;
    short quantStep;

    public Mp3Layer2AllocEntry(int bitCount, int step) {
        this.bits = (short)bitCount;
        this.quantStep = (short)step;
    }
}

