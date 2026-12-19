package com.ownProject.rigflow.editor.audio;

public interface AudioDecodeCallback {
    void onAudioDecoded(String path, PcmAudioBuffer pcmBuffer);
}

