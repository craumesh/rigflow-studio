package org.rigflow.editor.audio;

public interface AudioDecodeCallback {
    void onAudioDecoded(String path, PcmAudioBuffer pcmBuffer);
}

