package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.runtime.constraint.UpdatableConstraint;

public class Bone implements UpdatableConstraint {
    public final BoneData boneData;
    public Skeleton skeleton;
    public Bone parent;
    public final Array<Bone> children = new Array<>();
    public float x;
    public float y;
    public float rotation;
    public float scaleX;
    public float scaleY;
    public float shearX;
    public float shearY;
    public float ax;
    public float ay;
    public float arotation;
    public float ascaleX;
    public float ascaleY;
    public float ashearX;
    public float ashearY;
    public boolean appliedValid;
    public float a;
    public float b;
    public float worldX;
    public float c;
    public float d;
    public float worldY;
    public boolean sorted;
    public boolean active;

    public Bone(BoneData data, Skeleton ownerSkeleton, Bone parentBone) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (ownerSkeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        this.boneData = data;
        this.skeleton = ownerSkeleton;
        this.parent = parentBone;
        this.setToSetupPose();
    }

    @Override
    public final void updateConstraint() {
        this.updateWorldTransform(this.x, this.y, this.rotation, this.scaleX, this.scaleY, this.shearX, this.shearY);
    }

    public final void update() {
        this.updateWorldTransform(this.x, this.y, this.rotation, this.scaleX, this.scaleY, this.shearX, this.shearY);
    }

    public void updateWorldTransform(float localX, float localY, float localRotation, float localScaleX, float localScaleY, float localShearX, float localShearY) {
        this.ax = localX;
        this.ay = localY;
        this.arotation = localRotation;
        this.ascaleX = localScaleX;
        this.ascaleY = localScaleY;
        this.ashearX = localShearX;
        this.ashearY = localShearY;
        this.appliedValid = true;
        Bone parentBone = this.parent;
        if (parentBone == null) {
            Skeleton rootSkeleton = this.skeleton;
            float rotationY = localRotation + 90.0f + localShearY;
            float sx = rootSkeleton.scaleX;
            float sy = rootSkeleton.scaleY;
            this.a = RigMath.cosDeg(localRotation + localShearX) * localScaleX * sx;
            this.b = RigMath.cosDeg(rotationY) * localScaleY * sx;
            this.c = RigMath.sinDeg(localRotation + localShearX) * localScaleX * sy;
            this.d = RigMath.sinDeg(rotationY) * localScaleY * sy;
            this.worldX = localX * sx + rootSkeleton.x;
            this.worldY = localY * sy + rootSkeleton.y;
            return;
        }
        float pa = parentBone.a;
        float pb = parentBone.b;
        float pc = parentBone.c;
        float pd = parentBone.d;
        this.worldX = pa * localX + pb * localY + parentBone.worldX;
        this.worldY = pc * localX + pd * localY + parentBone.worldY;
        switch (this.boneData.transformMode) {
            case normal:
                localX = localRotation + 90.0f + localShearY;
                localY = RigMath.cosDeg(localRotation + localShearX) * localScaleX;
                float lb = RigMath.cosDeg(localX) * localScaleY;
                localRotation = RigMath.sinDeg(localRotation + localShearX) * localScaleX;
                localX = RigMath.sinDeg(localX) * localScaleY;
                this.a = pa * localY + pb * localRotation;
                this.b = pa * lb + pb * localX;
                this.c = pc * localY + pd * localRotation;
                this.d = pc * lb + pd * localX;
                return;
            case onlyTranslation:
                localX = localRotation + 90.0f + localShearY;
                this.a = RigMath.cosDeg(localRotation + localShearX) * localScaleX;
                this.b = RigMath.cosDeg(localX) * localScaleY;
                this.c = RigMath.sinDeg(localRotation + localShearX) * localScaleX;
                this.d = RigMath.sinDeg(localX) * localScaleY;
                break;
            case noRotationOrReflection:
                float paCopy = pa;
                float pcCopy = pc;
                localX = paCopy * paCopy + pcCopy * pcCopy;
                if (localX > 1.0E-4f) {
                    localX = Math.abs(pa * pd - pb * pc) / localX;
                    pb = pc * localX;
                    pd = pa * localX;
                    localY = RigMath.atan2(pc, pa) * MathUtils.radiansToDegrees;
                } else {
                    pa = 0.0f;
                    pc = 0.0f;
                    localY = 90.0f - RigMath.atan2(pd, pb) * MathUtils.radiansToDegrees;
                }
                float rx = localRotation + localShearX - localY;
                localRotation = localRotation + localShearY - localY + 90.0f;
                localX = RigMath.cosDeg(rx) * localScaleX;
                localY = RigMath.cosDeg(localRotation) * localScaleY;
                float lc = RigMath.sinDeg(rx) * localScaleX;
                float ld = RigMath.sinDeg(localRotation) * localScaleY;
                this.a = pa * localX - pb * lc;
                this.b = pa * localY - pb * ld;
                this.c = pc * localX + pd * lc;
                this.d = pc * localY + pd * ld;
                break;
            case noScale: 
            case noScaleOrReflection:
                localX = RigMath.cosDeg(localRotation);
                localY = RigMath.sinDeg(localRotation);
                float za = (pa * localX + pb * localY) / this.skeleton.scaleX;
                localRotation = (pc * localX + pd * localY) / this.skeleton.scaleY;
                float zaCopy = za;
                float zcCopy = localRotation;
                localX = (float)Math.sqrt(zaCopy * zaCopy + zcCopy * zcCopy);
                if (localX > 1.0E-5f) {
                    localX = 1.0f / localX;
                }
                float zaNorm = za *= localX;
                float zcNorm = localRotation *= localX;
                localX = (float)Math.sqrt(zaNorm * zaNorm + zcNorm * zcNorm);
                if (this.boneData.transformMode == TransformMode.noScale && pa * pd - pb * pc < 0.0f != (this.skeleton.scaleX < 0.0f != this.skeleton.scaleY < 0.0f)) {
                    localX = -localX;
                }
                localY = MathUtils.HALF_PI + RigMath.atan2(localRotation, za);
                float zb = (float)Math.cos(localY) * localX;
                pa = localY;
                float zd = (float)Math.sin(pa) * localX;
                localX = RigMath.cosDeg(localShearX) * localScaleX;
                localY = RigMath.cosDeg(localShearY + 90.0f) * localScaleY;
                localScaleX = RigMath.sinDeg(localShearX) * localScaleX;
                localScaleY = RigMath.sinDeg(localShearY + 90.0f) * localScaleY;
                this.a = za * localX + zb * localScaleX;
                this.b = za * localY + zb * localScaleY;
                this.c = localRotation * localX + zd * localScaleX;
                this.d = localRotation * localY + zd * localScaleY;
                break;
        }
        this.a *= this.skeleton.scaleX;
        this.b *= this.skeleton.scaleX;
        this.c *= this.skeleton.scaleY;
        this.d *= this.skeleton.scaleY;
    }

    public final void setToSetupPose() {
        BoneData data = this.boneData;
        this.x = data.x;
        this.y = data.y;
        this.rotation = data.rotation;
        this.scaleX = data.scaleX;
        this.scaleY = data.scaleY;
        this.shearX = data.shearX;
        this.shearY = data.shearY;
    }

    public void updateAppliedTransform() {
        this.appliedValid = true;
        Bone parentBone = this.parent;
        if (parentBone == null) {
            this.ax = this.worldX;
            this.ay = this.worldY;
            this.arotation = RigMath.atan2(this.c, this.a) * MathUtils.radiansToDegrees;
            this.ascaleX = (float)Math.sqrt(this.a * this.a + this.c * this.c);
            this.ascaleY = (float)Math.sqrt(this.b * this.b + this.d * this.d);
            this.ashearX = 0.0f;
            this.ashearY = RigMath.atan2(this.a * this.b + this.c * this.d, this.a * this.d - this.b * this.c) * MathUtils.radiansToDegrees;
            return;
        }
        float pa = parentBone.a;
        float pb = parentBone.b;
        float pc = parentBone.c;
        float pd = parentBone.d;
        float pid = 1.0f / (pa * pd - pb * pc);
        float dx = this.worldX - parentBone.worldX;
        float dy = this.worldY - parentBone.worldY;
        this.ax = dx * pd * pid - dy * pb * pid;
        this.ay = dy * pa * pid - dx * pc * pid;
        dy = pid * pd;
        pa = pid * pa;
        pb = pid * pb;
        pc = pid * pc;
        pd = dy * this.a - pb * this.c;
        dy = dy * this.b - pb * this.d;
        pb = pa * this.c - pc * this.a;
        pa = pa * this.d - pc * this.b;
        this.ashearX = 0.0f;
        float raCopy = pd;
        float rcCopy = pb;
        this.ascaleX = (float)Math.sqrt(raCopy * raCopy + rcCopy * rcCopy);
        if (this.ascaleX > 1.0E-4f) {
            pc = pd * pa - dy * pb;
            this.ascaleY = pc / this.ascaleX;
            this.ashearY = RigMath.atan2(pd * dy + pb * pa, pc) * MathUtils.radiansToDegrees;
            this.arotation = RigMath.atan2(pb, pd) * MathUtils.radiansToDegrees;
        } else {
            this.ascaleX = 0.0f;
            float rbCopy = dy;
            float rdCopy = pa;
            this.ascaleY = (float)Math.sqrt(rbCopy * rbCopy + rdCopy * rdCopy);
            this.ashearY = 0.0f;
            this.arotation = 90.0f - RigMath.atan2(pa, dy) * MathUtils.radiansToDegrees;
        }
    }

    public float getWorldRotationX() {
        return RigMath.atan2(this.c, this.a) * MathUtils.radiansToDegrees;
    }

    public final float getWorldScaleX() {
        return (float)Math.sqrt(this.a * this.a + this.c * this.c);
    }

    public final float getWorldScaleY() {
        return (float)Math.sqrt(this.b * this.b + this.d * this.d);
    }

    public final Matrix3 getWorldTransform(Matrix3 worldTransform) {
        if (worldTransform == null) {
            throw new IllegalArgumentException("worldTransform cannot be null.");
        }
        float[] values = worldTransform.val;
        worldTransform.val[0] = this.a;
        values[3] = this.b;
        values[1] = this.c;
        values[4] = this.d;
        values[6] = this.worldX;
        values[7] = this.worldY;
        values[2] = 0.0f;
        values[5] = 0.0f;
        values[8] = 1.0f;
        return worldTransform;
    }

    public final Vector2 localToWorld(Vector2 local) {
        if (local == null) {
            throw new IllegalArgumentException("local cannot be null.");
        }
        float localX = local.x;
        float localY = local.y;
        local.x = localX * this.a + localY * this.b + this.worldX;
        local.y = localX * this.c + localY * this.d + this.worldY;
        return local;
    }

    public final float worldToLocalRotation(float worldRotation) {
        float sin = RigMath.sinDeg(worldRotation);
        worldRotation = RigMath.cosDeg(worldRotation);
        return RigMath.atan2(this.a * sin - this.c * worldRotation, this.d * worldRotation - this.b * sin) * MathUtils.radiansToDegrees + this.rotation - this.shearX;
    }

    public String toString() {
        return this.boneData.name;
    }
}

