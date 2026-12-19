package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.math.MathUtils;

/**
 * Runtime toggle and sampling configuration for GPU motion trail / arc overlays.
 * Disabled by default so viewport screenshots remain deterministic unless enabled.
 */
public final class MotionTrailSettings {
    private static volatile boolean enabled;
    private static volatile int framesBefore = 15;
    private static volatile int framesAfter = 15;
    private static volatile float sampleStep = 1.0f;
    private static volatile boolean trackTip = true;
    private static volatile boolean showVelocityHeat = true;
    private static volatile boolean showKeyframeDiamonds = true;

    private MotionTrailSettings() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean toggle() {
        enabled = !enabled;
        return enabled;
    }

    public static int getFramesBefore() {
        return framesBefore;
    }

    public static void setFramesBefore(int value) {
        framesBefore = MathUtils.clamp(value, 1, 120);
    }

    public static int getFramesAfter() {
        return framesAfter;
    }

    public static void setFramesAfter(int value) {
        framesAfter = MathUtils.clamp(value, 1, 120);
    }

    public static float getSampleStep() {
        return sampleStep;
    }

    public static void setSampleStep(float value) {
        sampleStep = MathUtils.clamp(value, 0.25f, 4.0f);
    }

    public static boolean isTrackTip() {
        return trackTip;
    }

    public static void setTrackTip(boolean value) {
        trackTip = value;
    }

    public static boolean isShowVelocityHeat() {
        return showVelocityHeat;
    }

    public static void setShowVelocityHeat(boolean value) {
        showVelocityHeat = value;
    }

    public static boolean isShowKeyframeDiamonds() {
        return showKeyframeDiamonds;
    }

    public static void setShowKeyframeDiamonds(boolean value) {
        showKeyframeDiamonds = value;
    }
}
