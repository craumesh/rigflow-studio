package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioDecodeCallback;
import com.ownProject.rigflow.editor.audio.AudioLoadTask;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.audio.AudioSourcePair;
import com.ownProject.rigflow.editor.audio.PcmAudioBuffer;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.tree.SkeletonAudioTreeNode;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;

public class AudioFileItem extends FileBrowserItem {
    public PcmAudioBuffer pcmBuffer;
    private SkeletonAudioTreeNode audioNode;

    public AudioFileItem(SkeletonAudioTreeNode node) {
        super(node);
        this.audioNode = node;
    }

    @Override
    protected final void loadAsset() {
        DecodeCallback callback = new DecodeCallback(this);
        String path = this.loadedPath;
        AudioManager manager = EditorGlobals.editor.audioManager;
        boolean alreadyLoading;
        synchronized (manager.audioBuffers) {
            Array<AudioDecodeCallback> callbacks = manager.pendingCallbacks.get(path);
            if (callbacks == null) {
                callbacks = new Array<>();
                manager.pendingCallbacks.put(path, callbacks);
            }
            callbacks.add(callback);
            alreadyLoading = callbacks.size > 1;
        }
        if (!alreadyLoading) {
            AudioManager.threadPoolExecutor.execute(new AudioLoadTask(manager, path));
        }
        synchronized (this.audioNode.skeletonModel.loadedAudio) {
            if (!this.audioNode.skeletonModel.loadedAudio.contains(this, true)) {
                this.audioNode.skeletonModel.loadedAudio.add(this);
            }
        }
    }

    @Override
    protected final void unloadAsset() {
        this.pcmBuffer = null;
        String path = this.loadedPath;
        AudioManager audioManager = EditorGlobals.editor.audioManager;
        if (audioManager.isReady) {
            synchronized (audioManager.audioBuffers) {
                for (AnimationKey animationKey : audioManager.audioSources.keys().toArray()) {
                    AudioSourcePair source = audioManager.audioSources.get(animationKey);
                    if (!source.audioPath.equals(path)) continue;
                    audioManager.removeSource(animationKey);
                }
                PcmAudioBuffer removedBuffer = audioManager.audioBuffers.remove(path);
                if (removedBuffer != null) {
                    removedBuffer.deleteBuffers();
                }
            }
        }
        synchronized (this.audioNode.skeletonModel.loadedAudio) {
            this.audioNode.skeletonModel.loadedAudio.removeValue(this, true);
        }
    }

    public final float getDuration() {
        if (this.pcmBuffer == null) {
            return 0.0f;
        }
        return this.pcmBuffer.getDuration();
    }

    static final class DecodeCallback implements AudioDecodeCallback {
        private AudioFileItem audioFileItem;

        DecodeCallback(AudioFileItem item) {
            this.audioFileItem = item;
        }

        @Override
        public void onAudioDecoded(String path, PcmAudioBuffer pcmBuffer) {
            if (pcmBuffer == null) {
                this.audioFileItem.pcmBuffer = null;
                this.audioFileItem.loadFailed = true;
                this.audioFileItem.unload();
            } else {
                this.audioFileItem.pcmBuffer = pcmBuffer;
                EditorGlobals.postCountdownTask(2);
            }
        }
    }
}
