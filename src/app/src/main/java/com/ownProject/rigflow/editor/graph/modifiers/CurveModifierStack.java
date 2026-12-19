package com.ownProject.rigflow.editor.graph.modifiers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Deterministic procedural curve modifier evaluator stacked cleanly over any base keyframe curve.
 */
public final class CurveModifierStack {
    private static final double TWO_PI = Math.PI * 2.0;
    private final List<CurveModifier> modifiers = new ArrayList<>();

    public void add(CurveModifier modifier) {
        if (modifier != null) {
            this.modifiers.removeIf(m -> m.id().equals(modifier.id()));
            this.modifiers.add(modifier);
        }
    }

    public boolean remove(String id) {
        return id != null && this.modifiers.removeIf(m -> m.id().equals(id));
    }

    public List<CurveModifier> all() {
        return new ArrayList<>(this.modifiers);
    }

    public void clear() {
        this.modifiers.clear();
    }

    public float evaluate(float time, DoubleUnaryOperator baseCurve) {
        float effectiveTime = time;
        for (CurveModifier m : this.modifiers) {
            if (m.enabled() && m.type() == CurveModifier.Type.CYCLE) {
                float wrapped = effectiveTime % m.cycleLength();
                if (wrapped < 0.0f) wrapped += m.cycleLength();
                effectiveTime = wrapped;
            }
        }
        float value = baseCurve != null ? (float) baseCurve.applyAsDouble(effectiveTime) : 0.0f;
        for (CurveModifier m : this.modifiers) {
            if (!m.enabled() || m.type() == CurveModifier.Type.CYCLE || m.weight() <= 0.0f) {
                continue;
            }
            float delta = switch (m.type()) {
                case SINE_WAVE -> m.amplitude() * (float) Math.sin(TWO_PI * (m.frequency() * time + m.phase()));
                case SPRING_OVERSHOOT -> {
                    float t = Math.max(0.0f, time - m.phase());
                    yield m.amplitude() * (float) (Math.exp(-m.damping() * t) * Math.sin(TWO_PI * m.frequency() * t));
                }
                case NOISE -> m.amplitude() * smoothValueNoise1D(time * m.frequency() + m.phase(), m.seed());
                case CYCLE -> 0.0f;
            };
            value += delta * m.weight();
        }
        return value;
    }

    public float[] bakeSamples(float startTime, float endTime, float step, DoubleUnaryOperator baseCurve) {
        float dt = Math.max(1.0E-3f, step);
        int count = Math.max(1, (int) Math.floor((Math.max(startTime, endTime) - startTime) / dt) + 1);
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            float t = Math.min(endTime, startTime + i * dt);
            out[i] = evaluate(t, baseCurve);
        }
        return out;
    }

    private static float smoothValueNoise1D(float x, int seed) {
        int i0 = (int) Math.floor(x);
        float f = x - i0;
        float u = f * f * (3.0f - 2.0f * f); // smoothstep
        float v0 = hashUnit(i0, seed);
        float v1 = hashUnit(i0 + 1, seed);
        return v0 + (v1 - v0) * u;
    }

    private static float hashUnit(int x, int seed) {
        int h = x * 374761393 + seed * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return ((h & 0x7FFFFFFF) / (float) 0x3FFFFFFF) - 1.0f; // [-1, 1]
    }
}
