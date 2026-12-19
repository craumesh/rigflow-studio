package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.BoneData;

/**
 * Runtime configuration data for a Verlet/spring-damper secondary motion constraint chain.
 */
public class SpringPhysicsConstraintData extends ConstraintData {
    public final Array<BoneData> bones = new Array<>();
    public float inertia = 0.5f;
    public float strength = 12.0f;
    public float damping = 0.25f;
    public float mass = 1.0f;
    public float gravityX = 0.0f;
    public float gravityY = -300.0f;
    public float windX = 0.0f;
    public float windY = 0.0f;
    public float windFrequency = 1.5f;
    public float minAngleDeg = -90.0f;
    public float maxAngleDeg = 90.0f;
    public float rotateMix = 1.0f;
    public float translateMix = 0.0f;
    public float scaleMix = 0.0f;
    public float limitTranslation = 25.0f;
    public float stepRate = 60.0f;

    public SpringPhysicsConstraintData(String constraintName) {
        super(constraintName);
    }

    /** Clamps all numeric parameters into numerically safe ranges. */
    public void clamp() {
        this.inertia = clampRange(this.inertia, 0.0f, 1.0f);
        this.strength = clampRange(this.strength, 0.5f, 120.0f);
        this.damping = clampRange(this.damping, 0.0f, 1.0f);
        this.mass = Math.max(0.05f, Float.isFinite(this.mass) ? this.mass : 1.0f);
        this.gravityX = safeFinite(this.gravityX);
        this.gravityY = safeFinite(this.gravityY);
        this.windX = safeFinite(this.windX);
        this.windY = safeFinite(this.windY);
        this.windFrequency = clampRange(this.windFrequency, 0.0f, 20.0f);
        this.minAngleDeg = clampRange(this.minAngleDeg, -180.0f, 180.0f);
        this.maxAngleDeg = clampRange(this.maxAngleDeg, -180.0f, 180.0f);
        if (this.minAngleDeg > this.maxAngleDeg) {
            float mid = 0.5f * (this.minAngleDeg + this.maxAngleDeg);
            this.minAngleDeg = mid;
            this.maxAngleDeg = mid;
        }
        this.rotateMix = clampRange(this.rotateMix, 0.0f, 1.0f);
        this.translateMix = clampRange(this.translateMix, 0.0f, 1.0f);
        this.scaleMix = clampRange(this.scaleMix, 0.0f, 1.0f);
        this.limitTranslation = Math.max(0.0f, safeFinite(this.limitTranslation));
        this.stepRate = clampRange(this.stepRate, 15.0f, 240.0f);
    }

    private static float clampRange(float value, float min, float max) {
        if (!Float.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static float safeFinite(float value) {
        return Float.isFinite(value) ? value : 0.0f;
    }
}
