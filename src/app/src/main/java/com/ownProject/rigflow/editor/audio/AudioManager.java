package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Values;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.OpenAlConfigFailedToastTask;
import com.ownProject.rigflow.editor.app.OpenAlLoadFailedToastTask;
import com.ownProject.rigflow.editor.backend.OpenAL;
import com.ownProject.rigflow.editor.files.ByteBufferInputStream;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.concurrent.ThreadPoolExecutor;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;

public final class AudioManager {
    /** Run on the decoding thread each time an audio file has been decoded or has failed to decode. */
    private final java.util.concurrent.CopyOnWriteArrayList<Runnable> decodeFinishedListeners = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final ThreadPoolExecutor threadPoolExecutor = EditorGlobals.createThreadPool(2, 60, "Audio", true, false);
    private static boolean isNativeLibraryLoaded;
    volatile long openDeadlineMillis;
    public String deviceName;
    public int alcMajorVersion;
    public int alcMinorVersion;
    public volatile boolean isReady;
    public final UnstableOrderedMap<String, PcmAudioBuffer> audioBuffers = new UnstableOrderedMap<>();
    public final UnstableOrderedMap<AnimationKey, AudioSourcePair> audioSources = new UnstableOrderedMap<>();
    public float startTime;
    private float stoppedTime;
    public long startNanos;
    private long lastFrameNanos;
    private long previousFrameNanos;
    public boolean isPlaying;
    int clockSource;
    int clockBuffer;
    public float lastClockOffset;
    public float clockElapsed;
    public float lastTime;
    public float deltaTime;
    private boolean isFirstPlayback = true;
    private float playbackSpeed;
    public float stopDelay;
    private final Array<AnimationKey> activeKeys = new Array<>();
    private final FloatBuffer listenerGain = BufferUtils.newFloatBuffer(1);
    public final ObjectMap<String, Array<AudioDecodeCallback>> pendingCallbacks = new ObjectMap<>();

    public AudioManager(String requestedDevice) {
        if (!isNativeLibraryLoaded) {
            isNativeLibraryLoaded = true;
            if (EditorGlobals.editor.headlessFlag) {
                return;
            }
            if (EditorGlobals.commandLine.disableAudio) {
                EditorGlobals.logWarning("Audio is disabled.");
                return;
            }
            try {
                // LWJGL 3 ships OpenAL Soft for every supported platform and loads it from the jar.
                OpenAL.loadLibrary();
            }
            catch (Throwable e) {
                EditorGlobals.logError("Audio disabled, OpenAL could not be loaded:", e);
                EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Audio could not be initialized."));
                return;
            }
        }
        if (EditorGlobals.editor.audioManager != null) {
            synchronized (EditorGlobals.editor.audioManager.audioBuffers) {
                this.audioSources.putAll(EditorGlobals.editor.audioManager.audioSources);
                this.audioBuffers.putAll(EditorGlobals.editor.audioManager.audioBuffers);
            }
            try {
                EditorGlobals.editor.audioManager.closeDevice();
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Previous audio device could not be closed:", e);
            }
        }
        this.openDeadlineMillis = System.currentTimeMillis() + 5000L;
        Thread thread = new Thread("AudioOpen") {
            @Override
            public void run() {
                try {
                    String deviceName = requestedDevice;
                    AudioManager manager = AudioManager.this;
                    EditorGlobals.assertBackgroundThread();
                    try {
                        try {
                            OpenAL.create(deviceName, 44100, 60, false);
                        }
                        catch (Throwable e) {
                            if (deviceName == null) {
                                throw e;
                            }
                            EditorGlobals.logWarning("Unable to open audio device: " + deviceName, e);
                            EditorGlobals.logWarning("Using default audio device.");
                            deviceName = null;
                            OpenAL.create(null, 44100, 60, false);
                        }
                    }
                    catch (Throwable e) {
                        EditorGlobals.logError("Audio disabled, OpenAL could not be loaded:", e);
                        Gdx.app.postRunnable(new OpenAlLoadFailedToastTask());
                        return;
                    }
                    manager.deviceName = deviceName;
                    try {
                        AudioManager.clearAlError();
                        manager.updateListenerGain();
                        AL10.alDistanceModel(AL10.AL_NONE);
                        AudioManager.checkAlError();
                        ByteBuffer silenceBuffer = BufferUtils.newByteBuffer(16000);
                        manager.clockBuffer = AL10.alGenBuffers();
                        AudioManager.checkAlError();
                        AL10.alBufferData(manager.clockBuffer, AL10.AL_FORMAT_MONO8, silenceBuffer, 8000);
                        AudioManager.checkAlError();
                        manager.clockSource = AL10.alGenSources();
                        AudioManager.checkAlError();
                        AL10.alSourcei(manager.clockSource, AL10.AL_BUFFER, manager.clockBuffer);
                        AudioManager.checkAlError();
                        AL10.alSourcei(manager.clockSource, AL10.AL_LOOPING, AL10.AL_TRUE);
                        AudioManager.checkAlError();
                        AL10.alSourcef(manager.clockSource, AL10.AL_GAIN, 0.01f);
                        AudioManager.checkAlError();
                        IntBuffer intBuffer = BufferUtils.newIntBuffer(1);
                        ALC10.alcGetIntegerv(OpenAL.getDevice(), ALC10.ALC_MAJOR_VERSION, intBuffer);
                        manager.alcMajorVersion = intBuffer.get(0);
                        ALC10.alcGetIntegerv(OpenAL.getDevice(), ALC10.ALC_MINOR_VERSION, intBuffer);
                        manager.alcMinorVersion = intBuffer.get(0);
                    }
                    catch (Throwable e) {
                        EditorGlobals.logError("Audio disabled, error configuring OpenAL:", e);
                        Gdx.app.postRunnable(new OpenAlConfigFailedToastTask());
                        return;
                    }
                    synchronized (manager.audioBuffers) {
                        for (AudioSourcePair source : manager.audioSources.values().toArray()) {
                            try {
                                source.createSources();
                                source.isPlaying = false;
                            }
                            catch (Throwable e) {
                                EditorGlobals.logError("Audio source could not be created:", e);
                                manager.audioSources.remove(source.animationKey);
                            }
                        }
                        for (PcmAudioBuffer pcmBuffer : manager.audioBuffers.values().toArray()) {
                            try {
                                pcmBuffer.createBuffers();
                            }
                            catch (Throwable e) {
                                EditorGlobals.logError("Audio could not be configured: " + pcmBuffer.path, e);
                                manager.audioBuffers.remove(pcmBuffer.path);
                            }
                        }
                    }
                    manager.isReady = true;
                    EditorGlobals.logInfo("OpenAL " + manager.alcMajorVersion + "." + manager.alcMinorVersion + ", " + (deviceName == null ? "Default audio device" : deviceName));
                    Gdx.app.postRunnable(() -> {
                        // A manager replaced while it was opening (devices changed quickly) does not fill the list.
                        if (EditorGlobals.editor.audioManager == manager) {
                            EditorGlobals.editor.showAudioDevices();
                        }
                    });
                }
                finally {
                    openDeadlineMillis = 0L;
                }
            }
        };
        thread.setDaemon(true);
        thread.start();
    }

    public void updateListenerGain() {
        if (!this.isReady) {
            return;
        }
        this.listenerGain.put(0, MathUtils.clamp(EditorGlobals.prefs.mute ? 0.0f : EditorGlobals.prefs.volume, 0.0f, 1.0f));
        AL10.alListenerfv(AL10.AL_GAIN, this.listenerGain);
        AudioManager.checkAlError();
    }

    public void removeSource(AnimationKey animationKey) {
        if (!this.isReady) {
            return;
        }
        synchronized (this.audioBuffers) {
            AudioSourcePair removed = this.audioSources.remove(animationKey);
            if (removed == null) {
                return;
            }
            removed.stop();
            removed.deleteSources();
        }
    }

    public void play(float time) {
        if (this.isPlaying) {
            this.stop();
        }
        if (!this.isReady && this.openDeadlineMillis != 0L && System.currentTimeMillis() > this.openDeadlineMillis) {
            EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Audio could not be initialized."));
            EditorGlobals.logError("Audio disabled, the audio device is not responding.");
            this.openDeadlineMillis = 0L;
        }
        this.startTime = time;
        this.lastTime = time;
        this.startNanos = System.nanoTime();
        this.lastClockOffset = 0.0f;
        this.clockElapsed = 0.0f;
        boolean hasSources;
        synchronized (this.audioBuffers) {
            hasSources = this.isReady && this.audioSources.notEmpty();
        }
        if (hasSources) {
            AL10.alSourcePlay(this.clockSource);
            if (this.isFirstPlayback) {
                this.isFirstPlayback = false;
                float startOffset = AL10.alGetSourcef(this.clockSource, AL11.AL_SEC_OFFSET);
                boolean playbackStarted = false;
                for (int attempt = 0; attempt < 80; ++attempt) {
                    EditorGlobals.sleep(25);
                    if (AL10.alGetSourcef(this.clockSource, AL11.AL_SEC_OFFSET) - startOffset > 0.0f) {
                        playbackStarted = true;
                        break;
                    }
                }
                if (!playbackStarted) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Audio disabled, unable to initiate OpenAL playback."));
                    EditorGlobals.logError("Audio disabled, unable to initiate OpenAL playback.");
                    this.isReady = false;
                    new Thread("AudioDispose") {
                        @Override
                        public void run() {
                            closeDevice();
                        }
                    }.start();
                }
            }
        }
        this.isPlaying = true;
        this.update(this.playbackSpeed);
    }

    public void stop() {
        if (this.stopDelay > 0.0f) {
            return;
        }
        if (!this.isPlaying) {
            return;
        }
        this.stoppedTime = this.getTime();
        if (this.isReady) {
            synchronized (this.audioBuffers) {
                Values<AudioSourcePair> sourceValues = this.audioSources.values();
                while (sourceValues.hasNext()) {
                    AudioSourcePair source = sourceValues.next();
                    source.stop();
                    source.isPlaying = false;
                }
            }
            AL10.alSourceStop(this.clockSource);
        }
        this.isPlaying = false;
        this.lastFrameNanos = System.nanoTime();
        this.previousFrameNanos = this.lastFrameNanos;
    }

    private float getTime() {
        if (!this.isPlaying) {
            return this.stoppedTime;
        }
        synchronized (this.audioBuffers) {
            if (this.isReady && this.audioSources.notEmpty()) {
                float offset = AL10.alGetSourcef(this.clockSource, AL11.AL_SEC_OFFSET);
                this.clockElapsed += offset < this.lastClockOffset ? 2.0f - this.lastClockOffset + offset : offset - this.lastClockOffset;
                this.lastClockOffset = offset;
                return this.clockElapsed + this.startTime;
            }
            return this.startTime + (float)((System.nanoTime() - this.startNanos) / 1.0E9) * this.playbackSpeed;
        }
    }

    public float updateDeltaTime() {
        if (this.isPlaying) {
            float time = this.getTime();
            float delta = time - this.lastTime;
            this.lastTime = time;
            this.deltaTime = delta;
        } else {
            this.deltaTime = Math.min(0.033333335f, (float)((this.lastFrameNanos - this.previousFrameNanos) / 1.0E9));
        }
        return this.deltaTime;
    }

    public void update(float speed) {
        if (this.stopDelay > 0.0f) {
            this.stopDelay -= Gdx.graphics.getDeltaTime();
            if (this.stopDelay <= 0.0f) {
                this.stop();
            } else {
                Gdx.graphics.requestRendering();
            }
        }
        if (!this.isPlaying) {
            this.previousFrameNanos = this.lastFrameNanos;
            this.lastFrameNanos = System.nanoTime();
            return;
        }
        if (!this.isReady) {
            this.playbackSpeed = speed;
            return;
        }
        boolean isSpeedChanged = this.playbackSpeed != speed;
        if (isSpeedChanged) {
            this.playbackSpeed = speed;
            AL10.alSourcef(this.clockSource, AL10.AL_PITCH, speed);
        }
        float time = this.getTime();
        synchronized (this.audioBuffers) {
            Values<AudioSourcePair> sourceValues = this.audioSources.values();
            while (sourceValues.hasNext()) {
                AudioSourcePair source = sourceValues.next();
                if (source.isPlaying) {
                    if (!isSpeedChanged) continue;
                    AL10.alSourcef(source.leftSource, AL10.AL_PITCH, speed);
                    AL10.alSourcef(source.rightSource, AL10.AL_PITCH, speed);
                    continue;
                }
                PcmAudioBuffer pcmBuffer = this.audioBuffers.get(source.audioPath);
                if (pcmBuffer == null || !(time >= source.startTime) || !(time < source.startTime + pcmBuffer.getDuration())) continue;
                try {
                    AL10.alGetError();
                    AL10.alSourcef(source.leftSource, AL11.AL_SEC_OFFSET, time - source.startTime);
                    AudioManager.checkAlError();
                    AL10.alSourcef(source.rightSource, AL11.AL_SEC_OFFSET, time - source.startTime);
                    AudioManager.checkAlError();
                    AL10.alSourcef(source.leftSource, AL10.AL_PITCH, speed);
                    AudioManager.checkAlError();
                    AL10.alSourcef(source.rightSource, AL10.AL_PITCH, speed);
                    AudioManager.checkAlError();
                    float leftGain = 1.0f;
                    float rightGain = 1.0f;
                    float balance = source.animationKey.eventKey.balance;
                    if (balance < 0.0f) {
                        rightGain += balance;
                    } else if (balance > 0.0f) {
                        leftGain -= balance;
                    }
                    AL10.alSourcef(source.leftSource, AL10.AL_GAIN, source.animationKey.eventKey.volume * leftGain);
                    AudioManager.checkAlError();
                    AL10.alSourcef(source.rightSource, AL10.AL_GAIN, source.animationKey.eventKey.volume * rightGain);
                    AudioManager.checkAlError();
                    source.play(pcmBuffer);
                    source.isPlaying = true;
                }
                catch (Throwable e) {
                    EditorGlobals.logError("Unable to start audio source playback: " + source.audioPath, e);
                    sourceValues.remove();
                    source.stop();
                    source.deleteSources();
                }
            }
        }
    }

    public Array<AnimationKey> getActiveKeys() {
        synchronized (this.audioBuffers) {
            this.activeKeys.clear();
            return this.audioSources.keys().toArray(this.activeKeys);
        }
    }

    public void closeDevice() {
        if (!this.isReady) {
            return;
        }
        try {
            synchronized (this.audioBuffers) {
                for (AnimationKey animationKey : this.audioSources.keys().toArray()) {
                    this.removeSource(animationKey);
                }
                for (PcmAudioBuffer pcmBuffer : this.audioBuffers.values().toArray()) {
                    pcmBuffer.deleteBuffers();
                }
            }
            AL10.alSourceStop(this.clockSource);
            AL10.alDeleteSources(this.clockSource);
            AL10.alDeleteBuffers(this.clockBuffer);
            OpenAL.destroy();
            long startMillis = System.currentTimeMillis();
            while (OpenAL.isCreated() && System.currentTimeMillis() - startMillis < 5000L) {
                try {
                    Thread.sleep(10L);
                }
                catch (InterruptedException ignored) {
                    // keep polling until the device is gone or the timeout passes
                }
            }
        }
        catch (Throwable e) {
            EditorGlobals.logError("Unable to stop audio device.", e);
        }
        finally {
            this.isReady = false;
        }
    }

    public byte[] mixAudio(Array<AnimationModel> animations, float duration) {
        synchronized (this.audioBuffers) {
            ObjectMap<AudioSourceKey, ShortBuffer> resampledCache = new ObjectMap<>();
            Array<AudioMixSegment> segments = new Array<>();
            Values<AudioSourcePair> sourceValues = this.audioSources.values();
            while (sourceValues.hasNext()) {
                AudioSourcePair source = sourceValues.next();
                if (!animations.contains(source.animationKey.timelineGroupModel.animation, true)) continue;
                AudioSourceKey cacheKey = new AudioSourceKey(source);
                ShortBuffer samples = resampledCache.get(cacheKey);
                if (samples == null) {
                    PcmAudioBuffer pcmBuffer = this.audioBuffers.get(source.audioPath);
                    if (pcmBuffer == null) continue;
                    samples = AudioManager.resample(source.audioPath, pcmBuffer, duration, source.animationKey.eventKey.volume, source.animationKey.eventKey.balance);
                    resampledCache.put(cacheKey, samples);
                }
                int startSample = (int)(source.startTime * 44100.0f);
                segments.add(new AudioMixSegment(samples, startSample));
            }
            int sampleCount = (int)(duration * 44100.0f);
            byte[] mixed = new byte[sampleCount << 1 << 1];
            ShortBuffer shortBuffer = ByteBuffer.wrap(mixed).order(ByteOrder.nativeOrder()).asShortBuffer();
            for (AudioMixSegment segment : segments) {
                ShortBuffer samples = segment.samples;
                int sampleIndex = 0;
                for (int j = segment.startSample << 1; sampleIndex < samples.limit() && j < shortBuffer.limit(); ++sampleIndex, ++j) {
                    int mixedSample = shortBuffer.get(j) + samples.get(sampleIndex);
                    if (mixedSample < Short.MIN_VALUE) {
                        mixedSample = Short.MIN_VALUE;
                    }
                    if (mixedSample > Short.MAX_VALUE) {
                        mixedSample = Short.MAX_VALUE;
                    }
                    shortBuffer.put(j, (short)mixedSample);
                }
            }
            return mixed;
        }
    }

    public Array<String> getDeviceNames() {
        // Ordered: OpenAL lists the devices with the default first (a plain ObjectSet shows them in hash order).
        OrderedSet<String> deviceNames = new OrderedSet<>();
        if (this.isReady) {
            Throwable lastError = null;
            for (int j = 0; j < 3; ++j) {
                try {
                    if (!OpenAL.isExtensionPresent("ALC_ENUMERATE_ALL_EXT")) continue;
                    deviceNames.addAll(OpenAL.getString(4115).split("\u0000"));
                    lastError = null;
                    break;
                }
                catch (Throwable e) {
                    lastError = e;
                    EditorGlobals.sleep(150);
                }
            }
            if (lastError != null) {
                EditorGlobals.logError("Unable to list audio devices:", lastError);
            }
            if (deviceNames.isEmpty()) {
                try {
                    deviceNames.add(OpenAL.getString(4100));
                }
                catch (Throwable e) {
                    EditorGlobals.logError("Unable to list current audio device. Audio disabled.", lastError);
                    this.isReady = false;
                    new Thread("AudioDispose") {
                        @Override
                        public void run() {
                            closeDevice();
                        }
                    }.start();
                }
            }
        }
        return new Array<>(deviceNames.orderedItems());
    }

    static void clearAlError() {
        AL10.alGetError();
    }

    static void checkAlError() {
        int errorCode = AL10.alGetError();
        String message;
        switch (errorCode) {
            case 0:
                return;
            case 40961:
                message = "Invalid name";
                break;
            case 40962:
                message = "Invalid enum";
                break;
            case 40963:
                message = "Invalid value";
                break;
            case 40964:
                message = "Invalid operation";
                break;
            case 40965:
                message = "Out of memory";
                break;
            default:
                message = "Unknown";
        }
        throw new RuntimeException("OpenAL error: " + message + " (" + errorCode + ")");
    }

    private static ShortBuffer resample(String path, PcmAudioBuffer pcmBuffer, float maxDuration, float volume, float balance) {
        AudioFormat sourceFormat = new AudioFormat(pcmBuffer.sampleRate, 16, pcmBuffer.isStereo() ? 2 : 1, true, false);
        AudioFormat targetFormat = new AudioFormat(44100.0f, 16, 2, true, false);
        try {
            if (!AudioSystem.isConversionSupported(targetFormat, sourceFormat)) {
                throw new RuntimeException("Unable to resample: " + path + "\nSource: " + sourceFormat + "\nTarget: " + targetFormat);
            }
        }
        catch (NoClassDefFoundError e) {
            AudioUnavailableException err = new AudioUnavailableException(EditorGlobals.localize("Sorry, this action cannot be performed because your Rigflow launcher is out of date.\n\nPlease download and reinstall the latest version of Rigflow."));
            err.fatal = true;
            throw err;
        }
        pcmBuffer.leftData.position(0);
        InputStream inputStream;
        if (pcmBuffer.isStereo()) {
            pcmBuffer.rightData.position(0);
            inputStream = new StereoPcmInputStream(pcmBuffer.leftData, pcmBuffer.rightData);
        } else {
            inputStream = new ByteBufferInputStream(pcmBuffer.leftData);
        }
        AudioInputStream audioInputStream = new AudioInputStream(inputStream, sourceFormat, pcmBuffer.leftData.limit() / 2);
        AudioInputStream resampledStream = AudioSystem.getAudioInputStream(targetFormat, audioInputStream);
        float duration = Math.min(pcmBuffer.getDuration(), maxDuration);
        int frameSize = 4;
        int byteCount = (int)(duration * 44100.0f * frameSize);
        byteCount -= byteCount % frameSize;
        byte[] resampled = new byte[byteCount];
        int bytesRead;
        for (int j = 0; j < byteCount; j += bytesRead) {
            try {
                bytesRead = resampledStream.read(resampled, j, resampled.length - j);
                if (bytesRead == -1) break;
            }
            catch (IOException e) {
                throw new RuntimeException("Error during resampling: " + path, e);
            }
        }
        ShortBuffer samples = ByteBuffer.wrap(resampled).order(ByteOrder.nativeOrder()).asShortBuffer();
        if (volume != 1.0f || balance != 0.0f) {
            float leftGain = 1.0f;
            float rightGain = 1.0f;
            if (balance < 0.0f) {
                rightGain += balance;
            } else if (balance > 0.0f) {
                leftGain -= balance;
            }
            leftGain *= volume;
            rightGain *= volume;
            int sampleCount = samples.limit();
            for (int j = 0; j < sampleCount; j += 2) {
                samples.put(j, (short)(samples.get(j) * leftGain));
                samples.put(j + 1, (short)(samples.get(j + 1) * rightGain));
            }
        }
        return samples;
    }

    static final class AudioSourceKey {
        private String path;
        private float volume;
        private float balance;

        public AudioSourceKey(AudioSourcePair source) {
            this.path = source.audioPath;
            this.volume = source.animationKey.eventKey.volume;
            this.balance = source.animationKey.eventKey.balance;
        }

        public int hashCode() {
            int hash = 1;
            hash = hash * 31 + Float.floatToIntBits(this.balance);
            hash = hash * 31 + (this.path == null ? 0 : this.path.hashCode());
            hash = hash * 31 + Float.floatToIntBits(this.volume);
            return hash;
        }

        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (this.getClass() != obj.getClass()) {
                return false;
            }
            AudioSourceKey audioManagerFloatToIntBitsHelper = (AudioSourceKey)obj;
            if (Float.floatToIntBits(this.balance) != Float.floatToIntBits(audioManagerFloatToIntBitsHelper.balance)) {
                return false;
            }
            if (this.path == null ? audioManagerFloatToIntBitsHelper.path != null : !this.path.equals(audioManagerFloatToIntBitsHelper.path)) {
                return false;
            }
            return Float.floatToIntBits(this.volume) == Float.floatToIntBits(audioManagerFloatToIntBitsHelper.volume);
        }
    }

    public void addDecodeFinishedListener(Runnable listener) {
        this.decodeFinishedListeners.add(listener);
    }

    public void removeDecodeFinishedListener(Runnable listener) {
        this.decodeFinishedListeners.remove(listener);
    }

    /** Called once an audio file's decode callbacks have run, whether the file decoded or not. */
    public void notifyDecodeFinished() {
        for (Runnable listener : this.decodeFinishedListeners) {
            listener.run();
        }
    }
}
