package com.ownProject.rigflow.editor.audio;

import java.nio.ShortBuffer;

final class AudioMixSegment {
    ShortBuffer samples;
    int startSample;

    public AudioMixSegment(ShortBuffer shortBuffer, int startOffset) {
        this.samples = shortBuffer;
        this.startSample = startOffset;
    }
}

