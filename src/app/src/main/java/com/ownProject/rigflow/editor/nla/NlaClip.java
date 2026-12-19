package com.ownProject.rigflow.editor.nla;

import java.util.Objects;

/**
 * Single non-linear animation clip placed on an {@link NlaTrack} with time scaling,
 * looping, crossfade blend-in/out envelopes, and override/additive mixing.
 */
public record NlaClip(
        String id,
        String animationName,
        float startTimeSec,
        float clipDurationSec,
        float timeScale,
        float blendInSec,
        float blendOutSec,
        float weight,
        boolean loop,
        MixMode mixMode) {

    public enum MixMode {
        OVERRIDE,
        ADDITIVE
    }

    public NlaClip {
        Objects.requireNonNull(id, "id must not be null");
        animationName = (animationName == null || animationName.isBlank()) ? "animation" : animationName.trim();
        startTimeSec = Math.max(0.0f, Float.isFinite(startTimeSec) ? startTimeSec : 0.0f);
        clipDurationSec = Math.max(0.01f, Float.isFinite(clipDurationSec) ? clipDurationSec : 1.0f);
        timeScale = Math.max(0.05f, Float.isFinite(timeScale) ? timeScale : 1.0f);
        blendInSec = Math.max(0.0f, Float.isFinite(blendInSec) ? blendInSec : 0.0f);
        blendOutSec = Math.max(0.0f, Float.isFinite(blendOutSec) ? blendOutSec : 0.0f);
        weight = Math.max(0.0f, Math.min(1.0f, Float.isFinite(weight) ? weight : 1.0f));
        mixMode = mixMode == null ? MixMode.OVERRIDE : mixMode;
    }

    public float endTimeSec() {
        return this.startTimeSec + this.clipDurationSec;
    }

    public boolean containsTime(float timeSec) {
        return timeSec >= this.startTimeSec && timeSec <= this.endTimeSec();
    }

    public float sampleLocalTime(float globalTimeSec, float sourceAnimDurationSec) {
        float elapsed = Math.max(0.0f, globalTimeSec - this.startTimeSec) * this.timeScale;
        if (sourceAnimDurationSec <= 1.0E-5f) {
            return 0.0f;
        }
        if (this.loop) {
            return elapsed % sourceAnimDurationSec;
        }
        return Math.min(sourceAnimDurationSec, elapsed);
    }

    public float effectiveWeight(float globalTimeSec) {
        if (!containsTime(globalTimeSec)) {
            return 0.0f;
        }
        float local = globalTimeSec - this.startTimeSec;
        float rem = this.endTimeSec() - globalTimeSec;
        float env = 1.0f;
        if (this.blendInSec > 1.0E-5f && local < this.blendInSec) {
            env = Math.min(env, local / this.blendInSec);
        }
        if (this.blendOutSec > 1.0E-5f && rem < this.blendOutSec) {
            env = Math.min(env, rem / this.blendOutSec);
        }
        env = Math.max(0.0f, Math.min(1.0f, env));
        return env * this.weight;
    }
}
