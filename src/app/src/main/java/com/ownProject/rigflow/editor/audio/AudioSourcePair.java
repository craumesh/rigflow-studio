package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.utils.BufferUtils;
import com.ownProject.rigflow.editor.model.AnimationKey;
import java.nio.IntBuffer;
import org.lwjgl.openal.AL10;

public final class AudioSourcePair {
    public AnimationKey animationKey;
    public String audioPath;
    public float startTime;
    public int leftSource;
    public int rightSource;
    private IntBuffer sources = BufferUtils.newIntBuffer(2);
    public boolean isPlaying;

    public void createSources() {
        AudioManager.clearAlError();
        this.leftSource = AL10.alGenSources();
        AudioManager.checkAlError();
        this.rightSource = AL10.alGenSources();
        AudioManager.checkAlError();
        this.sources.put(0, this.leftSource);
        this.sources.put(1, this.rightSource);
        AL10.alSourcei(this.leftSource, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AudioManager.checkAlError();
        AL10.alSource3f(this.leftSource, AL10.AL_POSITION, -1.0f, 0.0f, 0.0f);
        AudioManager.checkAlError();
        AL10.alSourcei(this.rightSource, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AudioManager.checkAlError();
        AL10.alSource3f(this.rightSource, AL10.AL_POSITION, 1.0f, 0.0f, 0.0f);
        AudioManager.checkAlError();
    }

    void play(PcmAudioBuffer buffer) {
        AL10.alSourcei(this.leftSource, AL10.AL_BUFFER, buffer.leftBufferId);
        AudioManager.checkAlError();
        AL10.alSourcei(this.rightSource, AL10.AL_BUFFER, buffer.isStereo() ? buffer.rightBufferId : buffer.leftBufferId);
        AudioManager.checkAlError();
        AL10.alSourcePlayv(this.sources);
        AudioManager.checkAlError();
    }

    public void stop() {
        AL10.alSourceStopv(this.sources);
        AudioManager.checkAlError();
        AL10.alSourcei(this.leftSource, AL10.AL_BUFFER, AL10.AL_NONE);
        AudioManager.checkAlError();
        AL10.alSourcei(this.rightSource, AL10.AL_BUFFER, AL10.AL_NONE);
        AudioManager.checkAlError();
    }

    public void deleteSources() {
        AL10.alDeleteSources(this.sources);
        AudioManager.checkAlError();
    }
}

