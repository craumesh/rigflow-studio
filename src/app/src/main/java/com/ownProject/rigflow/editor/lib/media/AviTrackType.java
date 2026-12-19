package com.ownProject.rigflow.editor.lib.media;

public enum AviTrackType {
    AUDIO("auds"),
    MIDI("mids"),
    TEXT("txts"),
    VIDEO("vids");

    protected final String fourCC;

    public final String toString() {
        return this.fourCC;
    }

    private AviTrackType(String fourCC) {
        this.fourCC = fourCC;
    }

}

