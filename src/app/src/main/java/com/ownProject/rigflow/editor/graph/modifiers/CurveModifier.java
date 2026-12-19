package com.ownProject.rigflow.editor.graph.modifiers;

import java.util.Objects;

/**
 * Procedural animation curve modifier (Noise, Sine Wave, Spring Overshoot, or Cycle).
 */
public record CurveModifier(
        String id,
        Type type,
        boolean enabled,
        float amplitude,
        float frequency,
        float phase,
        float damping,
        float cycleLength,
        int seed,
        float weight) {

    public enum Type {
        NOISE,
        SINE_WAVE,
        SPRING_OVERSHOOT,
        CYCLE
    }

    public CurveModifier {
        Objects.requireNonNull(id, "id must not be null");
        type = type == null ? Type.SINE_WAVE : type;
        amplitude = Float.isFinite(amplitude) ? amplitude : 0.0f;
        frequency = Math.max(0.0f, Float.isFinite(frequency) ? frequency : 1.0f);
        phase = Float.isFinite(phase) ? phase : 0.0f;
        damping = Math.max(0.0f, Float.isFinite(damping) ? damping : 2.0f);
        cycleLength = Math.max(1.0E-3f, Float.isFinite(cycleLength) ? cycleLength : 1.0f);
        weight = Math.max(0.0f, Math.min(1.0f, Float.isFinite(weight) ? weight : 1.0f));
    }
}
