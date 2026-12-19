package com.ownProject.rigflow.editor.puppet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Smooth crossfading expression stack blending parameter overrides and slot visibility rules.
 */
public final class ExpressionController {
    private final Map<String, ExpressionPreset> presets = new LinkedHashMap<>();
    private final Map<String, Float> weights = new LinkedHashMap<>();
    private final Set<String> activeIds = new LinkedHashSet<>();

    public void register(ExpressionPreset preset) {
        if (preset == null || preset.id().isBlank()) {
            return;
        }
        this.presets.put(preset.id(), preset);
        this.weights.putIfAbsent(preset.id(), 0.0f);
    }

    public List<ExpressionPreset> allPresets() {
        return new ArrayList<>(this.presets.values());
    }

    public void setExpressionActive(String id, boolean active) {
        if (!this.presets.containsKey(id)) {
            return;
        }
        if (active) {
            this.activeIds.add(id);
        } else {
            this.activeIds.remove(id);
        }
    }

    public boolean isActive(String id) {
        return this.activeIds.contains(id);
    }

    public float getWeight(String id) {
        return this.weights.getOrDefault(id, 0.0f);
    }

    public void clear() {
        this.presets.clear();
        this.weights.clear();
        this.activeIds.clear();
    }

    public void step(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0f) {
            return;
        }
        float dt = Math.min(deltaSeconds, 0.5f);
        for (Map.Entry<String, ExpressionPreset> e : this.presets.entrySet()) {
            String id = e.getKey();
            ExpressionPreset p = e.getValue();
            float w = this.weights.getOrDefault(id, 0.0f);
            if (this.activeIds.contains(id)) {
                float rate = p.fadeInSec() > 1.0E-4f ? (dt / p.fadeInSec()) : 1.0f;
                w = Math.min(1.0f, w + rate);
            } else {
                float rate = p.fadeOutSec() > 1.0E-4f ? (dt / p.fadeOutSec()) : 1.0f;
                w = Math.max(0.0f, w - rate);
            }
            this.weights.put(id, w);
        }
    }

    public void applyToParameters(Map<String, Float> targetParams) {
        if (targetParams == null) {
            return;
        }
        for (Map.Entry<String, ExpressionPreset> e : this.presets.entrySet()) {
            float rawW = this.weights.getOrDefault(e.getKey(), 0.0f);
            if (rawW <= 1.0E-5f) {
                continue;
            }
            float w = rawW * rawW * (3.0f - 2.0f * rawW); // smoothstep envelope
            for (Map.Entry<String, Float> ov : e.getValue().paramOverrides().entrySet()) {
                float base = targetParams.getOrDefault(ov.getKey(), 0.0f);
                targetParams.put(ov.getKey(), base + (ov.getValue() - base) * w);
            }
        }
    }

    public Map<String, Boolean> resolveSlotVisibility() {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (Map.Entry<String, ExpressionPreset> e : this.presets.entrySet()) {
            float w = this.weights.getOrDefault(e.getKey(), 0.0f);
            if (w >= 0.5f) {
                out.putAll(e.getValue().slotVisibility());
            }
        }
        return out;
    }
}
