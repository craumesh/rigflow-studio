package com.ownProject.rigflow.editor.live;

import com.ownProject.rigflow.editor.lipsync.AudioLipSyncAnalyzer;
import com.ownProject.rigflow.editor.lipsync.MouthCue;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Priority-ordered registry for {@link AiInferenceProvider} plugins, seeded with a
 * built-in heuristic audio phoneme provider backed by {@link AudioLipSyncAnalyzer}.
 */
public final class AiInferenceRegistry {
    private static final Map<String, AiInferenceProvider> PROVIDERS = new LinkedHashMap<>();

    static {
        PROVIDERS.put("builtin.heuristic_lipsync", new AiInferenceProvider() {
            @Override public String id() { return "builtin.heuristic_lipsync"; }
            @Override public String displayName() { return "Built-in Audio Energy Lip-Sync"; }
            @Override public int priority() { return 0; }
            @Override public boolean supportsAudioPhonemes() { return true; }
            @Override public List<MouthCue> inferPhonemes(short[] pcm16, int sampleRate) {
                return AudioLipSyncAnalyzer.analyzePcm16(pcm16, sampleRate, 40, 0.03f);
            }
        });
    }

    private AiInferenceRegistry() {
    }

    public static synchronized void register(AiInferenceProvider provider) {
        Objects.requireNonNull(provider, "provider must not be null");
        PROVIDERS.put(provider.id(), provider);
    }

    public static synchronized boolean unregister(String id) {
        if (id == null || "builtin.heuristic_lipsync".equals(id)) {
            return false;
        }
        return PROVIDERS.remove(id) != null;
    }

    public static synchronized List<AiInferenceProvider> providers() {
        List<AiInferenceProvider> list = new ArrayList<>(PROVIDERS.values());
        list.sort(Comparator.comparingInt(AiInferenceProvider::priority).reversed()
                .thenComparing(AiInferenceProvider::id));
        return List.copyOf(list);
    }

    public static synchronized AiInferenceProvider bestFaceProvider() {
        return providers().stream().filter(AiInferenceProvider::supportsFaceTracking).findFirst().orElse(null);
    }

    public static synchronized AiInferenceProvider bestAudioProvider() {
        return providers().stream().filter(AiInferenceProvider::supportsAudioPhonemes).findFirst().orElse(null);
    }

    /** Runs the highest-priority face tracking provider and pushes predicted {@code Param*} values into PuppetRigManager. */
    public static int inferAndApplyFace(byte[] rgb24, int width, int height) {
        AiInferenceProvider p = bestFaceProvider();
        if (p == null) {
            return 0;
        }
        Map<String, Float> predicted = p.inferFaceParameters(rgb24, width, height);
        int applied = 0;
        if (predicted != null) {
            for (Map.Entry<String, Float> e : predicted.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    PuppetRigManager.setParameterValue(e.getKey(), e.getValue());
                    applied++;
                }
            }
        }
        return applied;
    }

    public static List<MouthCue> inferPhonemes(short[] pcm16, int sampleRate) {
        AiInferenceProvider p = bestAudioProvider();
        return p == null ? List.of() : p.inferPhonemes(pcm16, sampleRate);
    }
}
