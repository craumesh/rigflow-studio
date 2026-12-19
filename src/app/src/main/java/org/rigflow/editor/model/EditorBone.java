package org.rigflow.editor.model;

import com.badlogic.gdx.math.MathUtils;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.Bone;
import org.rigflow.editor.runtime.BoneData;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.SkeletonData;

public final class EditorBone extends Bone {
    private static final Skeleton FALLBACK_SKELETON = new Skeleton(new SkeletonData());
    public SkeletonModel skeletonModel;
    public BoneModel boneModel;

    public EditorBone(BoneData boneData) {
        super(boneData, defaultSkeleton(), null);
    }

    private static Skeleton defaultSkeleton() {
        try {
            return EditorGlobals.dummySkeleton != null ? EditorGlobals.dummySkeleton : FALLBACK_SKELETON;
        } catch (NoClassDefFoundError ignored) {
            return FALLBACK_SKELETON;
        }
    }

    public void setSkeleton(Skeleton skeleton) {
        this.skeleton = skeleton;
    }

    public void setParent(Bone bone) {
        this.parent = bone;
    }

    public boolean isActive() {
        return this.active;
    }

    @Override
    public float getWorldRotationX() {
        return (float)Math.atan2(this.c, this.a) * MathUtils.radiansToDegrees;
    }

    @Override
    public void updateWorldTransform(float localX, float localY, float localRotation, float localScaleX, float localScaleY, float localShearX, float localShearY) {
        if (!this.active) {
            this.ax = 0.0f;
            this.ay = 0.0f;
            this.arotation = 0.0f;
            this.ascaleX = 1.0f;
            this.ascaleY = 1.0f;
            this.ashearX = 0.0f;
            this.ashearY = 0.0f;
            this.appliedValid = true;
            this.a = 0.0f;
            this.b = 0.0f;
            this.c = 0.0f;
            this.d = 0.0f;
            this.worldX = 0.0f;
            this.worldY = 0.0f;
        } else {
            super.updateWorldTransform(localX, localY, localRotation, localScaleX, localScaleY, localShearX, localShearY);
            if (this.skeletonModel.updatingWorldTransform) {
                ++this.skeletonModel.boneUpdateCount;
            }
        }
    }

    @Override
    public void updateAppliedTransform() {
        if (!this.active) {
            this.ax = 0.0f;
            this.ay = 0.0f;
            this.arotation = 0.0f;
            this.ascaleX = 1.0f;
            this.ascaleY = 1.0f;
            this.ashearX = 0.0f;
            this.ashearY = 0.0f;
            this.appliedValid = true;
        } else {
            super.updateAppliedTransform();
            if (this.skeletonModel.updatingWorldTransform) {
                ++this.skeletonModel.boneUpdateCount;
            }
        }
    }
}

