package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class AudioLoadTask implements Runnable {
    private String path;
    private AudioManager audioManager;

    public AudioLoadTask(AudioManager manager, String audioPath) {
        this.audioManager = manager;
        this.path = audioPath;
    }

    @Override
    public void run() {
        PcmAudioBuffer pcmAudioBuffer = null;
        synchronized (this.audioManager.audioBuffers) {
            pcmAudioBuffer = this.audioManager.audioBuffers.get(this.path);
        }
        FileHandle fileHandle = new FileHandle(this.path);
        if (pcmAudioBuffer == null && this.audioManager.isReady && fileHandle.exists()) {
            try {
                AudioDecoder decoder = new AudioDecoder();
                pcmAudioBuffer = decoder.decode(fileHandle);
            }
            catch (Throwable e) {
                EditorGlobals.logError("Audio file could not be decoded: " + fileHandle.path(), e);
                pcmAudioBuffer = null;
            }
            synchronized (this.audioManager.audioBuffers) {
                PcmAudioBuffer cachedBuffer = this.audioManager.audioBuffers.get(this.path);
                if (cachedBuffer != null) {
                    pcmAudioBuffer = cachedBuffer;
                } else if (pcmAudioBuffer != null) {
                    try {
                        pcmAudioBuffer.createBuffers();
                        pcmAudioBuffer.path = this.path;
                        this.audioManager.audioBuffers.put(this.path, pcmAudioBuffer);
                    }
                    catch (Throwable e) {
                        EditorGlobals.logError("Audio could not be configured: " + fileHandle.path(), e);
                        pcmAudioBuffer = null;
                    }
                } else {
                    Gdx.app.postRunnable(new Runnable() {
                        @Override
                        public void run() {
                            EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Some audio files could not be loaded."));
                        }
                    });
                }
            }
        }
        try {
            synchronized (this.audioManager.audioBuffers) {
                Array<AudioDecodeCallback> callbacks = this.audioManager.pendingCallbacks.get(this.path);
                for (AudioDecodeCallback callback : callbacks) {
                    if (callback == null) continue;
                    callback.onAudioDecoded(this.path, pcmAudioBuffer);
                }
                callbacks.clear();
            }
        } finally {
            this.audioManager.notifyDecodeFinished(); // also when a callback throws, so a waiting export rechecks
        }
    }
}

