package com.ownProject.rigflow.editor.launcher.internal;

import java.util.Random;

public final class LaunchProgressCurve {
    final float base;
    final float exponent;
    final float decay;
    final float normalization;
    final float riseDuration;
    final float fallDuration;

    public LaunchProgressCurve(float base, float exponent) {
        this.base = base;
        this.exponent = exponent;
        this.decay = (float)Math.pow(base, -exponent);
        this.normalization = 1.0f / (1.0f - this.decay);
        this.riseDuration = 0.7f + new Random().nextFloat() * 0.2f - 0.1f;
        this.fallDuration = 1.0f - this.riseDuration;
    }
}

