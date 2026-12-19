package com.ownProject.rigflow.editor.puppet;

import java.util.List;
import java.util.Objects;

/**
 * Named scalar control parameter driving 1D/2D/3D VTuber and 2.5D puppet rig keyforms.
 */
public record PuppetParameter(
        String id,
        String displayName,
        String group,
        float min,
        float defaultValue,
        float max,
        boolean repeat) {

    public PuppetParameter {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("parameter id must not be blank");
        }
        id = id.trim();
        displayName = (displayName == null || displayName.isBlank()) ? id : displayName.trim();
        group = (group == null || group.isBlank()) ? "General" : group.trim();
        if (min > max) {
            float tmp = min;
            min = max;
            max = tmp;
        }
        defaultValue = Math.max(min, Math.min(max, defaultValue));
    }

    public float clampOrWrap(float value) {
        if (!Float.isFinite(value)) {
            return this.defaultValue;
        }
        float span = this.max - this.min;
        if (this.repeat && span > 1.0E-5f) {
            float shifted = (value - this.min) % span;
            if (shifted < 0.0f) {
                shifted += span;
            }
            return this.min + shifted;
        }
        return Math.max(this.min, Math.min(this.max, value));
    }

    public float normalized(float value) {
        float span = this.max - this.min;
        if (span <= 1.0E-5f) {
            return 0.0f;
        }
        return (clampOrWrap(value) - this.min) / span;
    }

    public float fromNormalized(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, Float.isFinite(t) ? t : 0.0f));
        return this.min + (this.max - this.min) * clamped;
    }

    /** Returns the 16 standard VTuber/puppet tracking parameters. */
    public static List<PuppetParameter> standardVtuberSet() {
        return List.of(
                new PuppetParameter("ParamAngleX", "Head Angle X", "Head", -30.0f, 0.0f, 30.0f, false),
                new PuppetParameter("ParamAngleY", "Head Angle Y", "Head", -30.0f, 0.0f, 30.0f, false),
                new PuppetParameter("ParamAngleZ", "Head Angle Z", "Head", -30.0f, 0.0f, 30.0f, false),
                new PuppetParameter("ParamEyeLOpen", "Eye L Open", "Eyes", 0.0f, 1.0f, 1.0f, false),
                new PuppetParameter("ParamEyeROpen", "Eye R Open", "Eyes", 0.0f, 1.0f, 1.0f, false),
                new PuppetParameter("ParamEyeBallX", "Eyeball X", "Eyes", -1.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamEyeBallY", "Eyeball Y", "Eyes", -1.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamBrowLY", "Brow L Y", "Brows", -1.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamBrowRY", "Brow R Y", "Brows", -1.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamMouthOpenY", "Mouth Open Y", "Mouth", 0.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamMouthForm", "Mouth Form", "Mouth", -1.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamBodyAngleX", "Body Angle X", "Body", -10.0f, 0.0f, 10.0f, false),
                new PuppetParameter("ParamBodyAngleY", "Body Angle Y", "Body", -10.0f, 0.0f, 10.0f, false),
                new PuppetParameter("ParamBodyAngleZ", "Body Angle Z", "Body", -10.0f, 0.0f, 10.0f, false),
                new PuppetParameter("ParamBreath", "Breath", "Auto", 0.0f, 0.0f, 1.0f, false),
                new PuppetParameter("ParamCheek", "Cheek Blush", "Face", 0.0f, 0.0f, 1.0f, false));
    }
}
