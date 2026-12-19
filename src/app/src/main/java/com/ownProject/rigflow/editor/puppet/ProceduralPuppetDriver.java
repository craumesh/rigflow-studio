package com.ownProject.rigflow.editor.puppet;

import java.util.Map;

/**
 * Deterministic procedural Auto-Breath and Auto-Blink driver for VTuber/puppet parameters.
 * Disabled by default so rigs remain strictly stationary unless enabled.
 */
public final class ProceduralPuppetDriver {
    public boolean enabled = false;
    public boolean autoBreath = true;
    public boolean autoBlink = true;
    public float breathPeriodSec = 3.2f;
    public float blinkIntervalSec = 3.0f;
    public float blinkDurationSec = 0.24f;

    private float breathClock;
    private float blinkClock;

    public void reset() {
        this.breathClock = 0.0f;
        this.blinkClock = 0.0f;
    }

    public void step(float deltaSeconds, Map<String, Float> paramValues) {
        if (!this.enabled || paramValues == null || !Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0f) {
            return;
        }
        float dt = Math.min(deltaSeconds, 0.25f);
        if (this.autoBreath) {
            float period = Math.max(0.5f, this.breathPeriodSec);
            this.breathClock = (this.breathClock + dt) % period;
            float breath = 0.5f + 0.5f * (float) Math.sin((2.0 * Math.PI * this.breathClock) / period);
            paramValues.put("ParamBreath", breath);
        }
        if (this.autoBlink) {
            float interval = Math.max(0.6f, this.blinkIntervalSec);
            float dur = Math.max(0.08f, Math.min(interval * 0.5f, this.blinkDurationSec));
            this.blinkClock = (this.blinkClock + dt) % interval;
            float open = 1.0f;
            float windowStart = interval - dur;
            if (this.blinkClock >= windowStart) {
                float u = (this.blinkClock - windowStart) / dur; // 0..1 across blink
                if (u < 0.35f) {
                    open = 1.0f - (u / 0.35f);
                } else if (u < 0.5f) {
                    open = 0.0f;
                } else {
                    open = (u - 0.5f) / 0.5f;
                }
                open = Math.max(0.0f, Math.min(1.0f, open));
            }
            paramValues.put("ParamEyeLOpen", open);
            paramValues.put("ParamEyeROpen", open);
        }
    }
}
