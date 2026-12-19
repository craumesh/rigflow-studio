package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.math.MathUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public final class EditorBone extends Bone {
    public SkeletonModel skeletonModel;
    public BoneModel boneModel;

    public EditorBone(BoneData boneData) {
        super(boneData, EditorGlobals.dummySkeleton, null);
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

