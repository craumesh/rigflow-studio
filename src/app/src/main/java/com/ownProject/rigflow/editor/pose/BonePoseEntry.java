package com.ownProject.rigflow.editor.pose;

import com.ownProject.rigflow.editor.model.BoneModel;
import java.util.Objects;

/**
 * Immutable local transform snapshot for a single bone, supporting shortest-angle
 * interpolation, relative delta blending, and mirror parity transforms.
 */
public record BonePoseEntry(
        String boneName,
        float x,
        float y,
        float rotation,
        float scaleX,
        float scaleY,
        float shearX,
        float shearY) {

    public BonePoseEntry {
        Objects.requireNonNull(boneName, "boneName must not be null");
    }

    public static BonePoseEntry fromBone(BoneModel bone) {
        Objects.requireNonNull(bone, "bone must not be null");
        return new BonePoseEntry(
                bone.name != null ? bone.name : "",
                bone.getActiveX(),
                bone.getActiveY(),
                bone.getActiveRotation(),
                bone.getActiveScaleX(),
                bone.getActiveScaleY(),
                bone.getActiveShearX(),
                bone.getActiveShearY());
    }

    public void applyToBone(BoneModel bone) {
        if (bone == null) {
            return;
        }
        bone.setActiveX(this.x);
        bone.setActiveY(this.y);
        bone.setActiveRotation(this.rotation);
        bone.setActiveScaleX(this.scaleX);
        bone.setActiveScaleY(this.scaleY);
        bone.setActiveShearX(this.shearX);
        bone.setActiveShearY(this.shearY);
    }

    public BonePoseEntry lerp(BonePoseEntry target, float blend01) {
        float t = Math.max(0.0f, Math.min(1.0f, blend01));
        float rotDelta = shortestAngleDelta(this.rotation, target.rotation);
        return new BonePoseEntry(
                target.boneName,
                this.x + (target.x - this.x) * t,
                this.y + (target.y - this.y) * t,
                this.rotation + rotDelta * t,
                this.scaleX + (target.scaleX - this.scaleX) * t,
                this.scaleY + (target.scaleY - this.scaleY) * t,
                this.shearX + (target.shearX - this.shearX) * t,
                this.shearY + (target.shearY - this.shearY) * t);
    }

    public BonePoseEntry addDelta(BonePoseEntry pose, float blend01) {
        float t = Math.max(0.0f, Math.min(1.0f, blend01));
        return new BonePoseEntry(
                this.boneName,
                this.x + pose.x * t,
                this.y + pose.y * t,
                this.rotation + pose.rotation * t,
                this.scaleX + (pose.scaleX - 1.0f) * t,
                this.scaleY + (pose.scaleY - 1.0f) * t,
                this.shearX + pose.shearX * t,
                this.shearY + pose.shearY * t);
    }

    public BonePoseEntry mirrored(boolean mirrorX, boolean mirrorRotation) {
        return new BonePoseEntry(
                this.boneName,
                mirrorX ? -this.x : this.x,
                this.y,
                mirrorRotation ? -this.rotation : this.rotation,
                this.scaleX,
                this.scaleY,
                mirrorRotation ? -this.shearX : this.shearX,
                this.shearY);
    }

    public static float shortestAngleDelta(float fromDeg, float toDeg) {
        float delta = (toDeg - fromDeg) % 360.0f;
        if (delta > 180.0f) {
            delta -= 360.0f;
        } else if (delta < -180.0f) {
            delta += 360.0f;
        }
        return delta;
    }
}
