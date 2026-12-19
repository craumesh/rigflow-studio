package com.ownProject.rigflow.editor.live;

import com.ownProject.rigflow.editor.lipsync.MouthCue;
import java.util.List;
import java.util.Map;

/**
 * Pluggable local AI inference provider SPI for webcam face tracking (e.g. ONNX/MediaPipe)
 * and audio phoneme lip-sync models. Registered via {@link AiInferenceRegistry} or
 * {@code PluginContext.registerAiProvider(...)}.
 */
public interface AiInferenceProvider {
    String id();

    String displayName();

    /** Higher priority providers override lower priority/built-in heuristic providers. */
    default int priority() {
        return 0;
    }

    default boolean supportsFaceTracking() {
        return false;
    }

    default boolean supportsAudioPhonemes() {
        return false;
    }

    default Map<String, Float> inferFaceParameters(byte[] rgb24, int width, int height) {
        return Map.of();
    }

    default List<MouthCue> inferPhonemes(short[] pcm16, int sampleRate) {
        return List.of();
    }
}
