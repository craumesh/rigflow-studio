package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class TransformConstraint extends ConstraintSolver {
    public final TransformConstraintData data;
    public final Array<Bone> bones;
    Bone target;
    public float rotateMix;
    public float translateMix;
    public float scaleMix;
    public float shearMix;
    public boolean active;
    private Vector2 temp = new Vector2();

    public TransformConstraint(TransformConstraintData data, Skeleton skeleton) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        this.data = data;
        this.resetToSetupPose();
        this.bones = new Array<>(data.bones.size);
        for (BoneData boneData : data.bones) {
            this.bones.add(skeleton.findBone(boneData.name));
        }
        this.target = skeleton.findBone(data.target.name);
    }

    @Override
    public final ConstraintData getData() {
        return this.data;
    }

    @Override
    public final Array<Bone> getConstrainedBones() {
        return this.bones;
    }

    @Override
    public final boolean isActive() {
        return this.active;
    }

    @Override
    public final void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public final boolean isTargetActive() {
        return this.target.active;
    }

    @Override
    public final void resetToSetupPose() {
        this.rotateMix = this.data.rotationMix;
        this.translateMix = this.data.translationMix;
        this.scaleMix = this.data.scaleMix;
        this.shearMix = this.data.shearMix;
    }

    @Override
    public final void registerDependencies(Skeleton skeleton, ConstraintPipeline pipeline) {
        pipeline.sortBone(this.target);
        int count = this.bones.size;
        if (this.data.local) {
            for (int i = 0; i < count; ++i) {
                Bone constrained = this.bones.get(i);
                pipeline.sortBone(constrained.parent);
                pipeline.markResetIfNotCached(constrained);
            }
        } else {
            for (int i = 0; i < count; ++i) {
                pipeline.sortBone(this.bones.get(i));
            }
        }
        pipeline.enqueueSolver(this);
        for (int i = 0; i < count; ++i) {
            pipeline.resetBoneChildren(this.bones.get(i).children);
        }
        for (int i = 0; i < count; ++i) {
            this.bones.get(i).sorted = true;
        }
    }

    @Override
    public final void updateConstraint() {
        if (this.data.local) {
            if (this.data.relative) {
                float relLocalRotateMix = this.rotateMix;
                float relLocalTranslateMix = this.translateMix;
                float relLocalScaleMix = this.scaleMix;
                float relLocalShearMix = this.shearMix;
                Bone relLocalTarget = this.target;
                if (!relLocalTarget.appliedValid) {
                    relLocalTarget.updateAppliedTransform();
                }
                Array<Bone> relLocalBones = this.bones;
                int relLocalCount = relLocalBones.size;
                for (int j = 0; j < relLocalCount; ++j) {
                    Bone relLocalBone = relLocalBones.get(j);
                    if (!relLocalBone.appliedValid) {
                        relLocalBone.updateAppliedTransform();
                    }
                    float relLocalRotation = relLocalBone.arotation;
                    if (relLocalRotateMix != 0.0f) {
                        relLocalRotation += (relLocalTarget.arotation + this.data.rotationOffset) * relLocalRotateMix;
                    }
                    float relLocalX = relLocalBone.ax;
                    float relLocalY = relLocalBone.ay;
                    if (relLocalTranslateMix != 0.0f) {
                        relLocalX += (relLocalTarget.ax + this.data.translationXOffset) * relLocalTranslateMix;
                        relLocalY += (relLocalTarget.ay + this.data.translationYOffset) * relLocalTranslateMix;
                    }
                    float relLocalScaleX = relLocalBone.ascaleX;
                    float relLocalScaleY = relLocalBone.ascaleY;
                    if (relLocalScaleMix != 0.0f) {
                        relLocalScaleX *= (relLocalTarget.ascaleX - 1.0f + this.data.scaleXOffset) * relLocalScaleMix + 1.0f;
                        relLocalScaleY *= (relLocalTarget.ascaleY - 1.0f + this.data.scaleYOffset) * relLocalScaleMix + 1.0f;
                    }
                    float relLocalShearY = relLocalBone.ashearY;
                    if (relLocalShearMix != 0.0f) {
                        relLocalShearY += (relLocalTarget.ashearY + this.data.shearYOffset) * relLocalShearMix;
                    }
                    relLocalBone.updateWorldTransform(relLocalX, relLocalY, relLocalRotation, relLocalScaleX, relLocalScaleY, relLocalBone.ashearX, relLocalShearY);
                }
            } else {
                float absLocalRotateMix = this.rotateMix;
                float absLocalTranslateMix = this.translateMix;
                float absLocalScaleMix = this.scaleMix;
                float absLocalShearMix = this.shearMix;
                Bone absLocalTarget = this.target;
                if (!absLocalTarget.appliedValid) {
                    absLocalTarget.updateAppliedTransform();
                }
                Array<Bone> absLocalBones = this.bones;
                int absLocalCount = absLocalBones.size;
                for (int j = 0; j < absLocalCount; ++j) {
                    Bone absLocalBone = absLocalBones.get(j);
                    if (!absLocalBone.appliedValid) {
                        absLocalBone.updateAppliedTransform();
                    }
                    float absLocalRotation = absLocalBone.arotation;
                    float absLocalDelta;
                    if (absLocalRotateMix != 0.0f) {
                        absLocalDelta = absLocalTarget.arotation - absLocalRotation + this.data.rotationOffset;
                        absLocalDelta -= (float)((16384 - (int)(16384.499999999996 - (absLocalDelta / 360.0f))) * 360);
                        absLocalRotation += absLocalDelta * absLocalRotateMix;
                    }
                    absLocalDelta = absLocalBone.ax;
                    float absLocalY = absLocalBone.ay;
                    if (absLocalTranslateMix != 0.0f) {
                        absLocalDelta += (absLocalTarget.ax - absLocalDelta + this.data.translationXOffset) * absLocalTranslateMix;
                        absLocalY += (absLocalTarget.ay - absLocalY + this.data.translationYOffset) * absLocalTranslateMix;
                    }
                    float absLocalScaleX = absLocalBone.ascaleX;
                    float absLocalScaleY = absLocalBone.ascaleY;
                    if (absLocalScaleMix != 0.0f) {
                        if (absLocalScaleX != 0.0f) {
                            absLocalScaleX = (absLocalScaleX + (absLocalTarget.ascaleX - absLocalScaleX + this.data.scaleXOffset) * absLocalScaleMix) / absLocalScaleX;
                        }
                        if (absLocalScaleY != 0.0f) {
                            absLocalScaleY = (absLocalScaleY + (absLocalTarget.ascaleY - absLocalScaleY + this.data.scaleYOffset) * absLocalScaleMix) / absLocalScaleY;
                        }
                    }
                    float absLocalShearY = absLocalBone.ashearY;
                    if (absLocalShearMix != 0.0f) {
                        float absLocalShearDelta = absLocalTarget.ashearY - absLocalShearY + this.data.shearYOffset;
                        absLocalShearDelta -= (float)((16384 - (int)(16384.499999999996 - (absLocalShearDelta / 360.0f))) * 360);
                        absLocalShearY += absLocalShearDelta * absLocalShearMix;
                    }
                    absLocalBone.updateWorldTransform(absLocalDelta, absLocalY, absLocalRotation, absLocalScaleX, absLocalScaleY, absLocalBone.ashearX, absLocalShearY);
                }
            }
        } else if (this.data.relative) {
            float relWorldRotateMix = this.rotateMix;
            float relWorldTranslateMix = this.translateMix;
            float relWorldScaleMix = this.scaleMix;
            float relWorldShearMix = this.shearMix;
            Bone relWorldTarget = this.target;
            float relTargetA = relWorldTarget.a;
            float relTargetD = relWorldTarget.d;
            float relTargetB = relWorldTarget.b;
            float relTargetC = relWorldTarget.c;
            float relDegRadReflect = relTargetA * relTargetD - relTargetB * relTargetC > 0.0f ? (float)Math.PI / 180 : (float)(-Math.PI) / 180;
            float relOffsetRotationRad = this.data.rotationOffset * relDegRadReflect;
            float relOffsetShearYRad = this.data.shearYOffset * relDegRadReflect;
            Array<Bone> relWorldBones = this.bones;
            int relWorldCount = relWorldBones.size;
            for (int j = 0; j < relWorldCount; ++j) {
                Bone relWorldBone = relWorldBones.get(j);
                boolean relModified = false;
                float relBoneD;
                float relBoneC;
                float relBoneB;
                float relAngle;
                if (relWorldRotateMix != 0.0f) {
                    float relBoneA = relWorldBone.a;
                    relBoneB = relWorldBone.b;
                    relBoneC = relWorldBone.c;
                    relBoneD = relWorldBone.d;
                    float relRotRad = RigMath.atan2(relTargetC, relTargetA) + relOffsetRotationRad;
                    if (relRotRad > (float)Math.PI) {
                        relRotRad -= (float)Math.PI * 2;
                    } else if (relRotRad < (float)(-Math.PI)) {
                        relRotRad += (float)Math.PI * 2;
                    }
                    relAngle = relRotRad *= relWorldRotateMix;
                    float relCos = (float)Math.cos(relRotRad);
                    relAngle = relRotRad;
                    relRotRad = (float)Math.sin(relAngle);
                    relWorldBone.a = relCos * relBoneA - relRotRad * relBoneC;
                    relWorldBone.b = relCos * relBoneB - relRotRad * relBoneD;
                    relWorldBone.c = relRotRad * relBoneA + relCos * relBoneC;
                    relWorldBone.d = relRotRad * relBoneB + relCos * relBoneD;
                    relModified = true;
                }
                if (relWorldTranslateMix != 0.0f) {
                    Vector2 relTempVec = this.temp;
                    relWorldTarget.localToWorld(relTempVec.set(this.data.translationXOffset, this.data.translationYOffset));
                    relWorldBone.worldX += relTempVec.x * relWorldTranslateMix;
                    relWorldBone.worldY += relTempVec.y * relWorldTranslateMix;
                    relModified = true;
                }
                if (relWorldScaleMix > 0.0f) {
                    float relScaleFactor = ((float)Math.sqrt(relTargetA * relTargetA + relTargetC * relTargetC) - 1.0f + this.data.scaleXOffset) * relWorldScaleMix + 1.0f;
                    relWorldBone.a *= relScaleFactor;
                    relWorldBone.c *= relScaleFactor;
                    relScaleFactor = ((float)Math.sqrt(relTargetB * relTargetB + relTargetD * relTargetD) - 1.0f + this.data.scaleYOffset) * relWorldScaleMix + 1.0f;
                    relWorldBone.b *= relScaleFactor;
                    relWorldBone.d *= relScaleFactor;
                    relModified = true;
                }
                if (relWorldShearMix > 0.0f) {
                    float relShearRad = RigMath.atan2(relTargetD, relTargetB) - RigMath.atan2(relTargetC, relTargetA);
                    if (relShearRad > (float)Math.PI) {
                        relShearRad -= (float)Math.PI * 2;
                    } else if (relShearRad < (float)(-Math.PI)) {
                        relShearRad += (float)Math.PI * 2;
                    }
                    relBoneB = relWorldBone.b;
                    relBoneC = relWorldBone.d;
                    relShearRad = RigMath.atan2(relBoneC, relBoneB) + (relShearRad - MathUtils.HALF_PI + relOffsetShearYRad) * relWorldShearMix;
                    float relShearB = relBoneB;
                    float relShearD = relBoneC;
                    relBoneD = (float)Math.sqrt(relShearB * relShearB + relShearD * relShearD);
                    relAngle = relShearRad;
                    relWorldBone.b = (float)Math.cos(relAngle) * relBoneD;
                    relAngle = relShearRad;
                    relWorldBone.d = (float)Math.sin(relAngle) * relBoneD;
                    relModified = true;
                }
                if (!relModified) continue;
                relWorldBone.appliedValid = false;
            }
        } else {
            float absWorldRotateMix = this.rotateMix;
            float absWorldTranslateMix = this.translateMix;
            float absWorldScaleMix = this.scaleMix;
            float absWorldShearMix = this.shearMix;
            Bone absWorldTarget = this.target;
            float absTargetA = absWorldTarget.a;
            float absTargetD = absWorldTarget.d;
            float absTargetB = absWorldTarget.b;
            float absTargetC = absWorldTarget.c;
            float absDegRadReflect = absTargetA * absTargetD - absTargetB * absTargetC > 0.0f ? (float)Math.PI / 180 : (float)(-Math.PI) / 180;
            float absOffsetRotationRad = this.data.rotationOffset * absDegRadReflect;
            float absOffsetShearYRad = this.data.shearYOffset * absDegRadReflect;
            Array<Bone> absWorldBones = this.bones;
            int absWorldCount = absWorldBones.size;
            for (int j = 0; j < absWorldCount; ++j) {
                Bone absWorldBone = absWorldBones.get(j);
                boolean absModified = false;
                float absBoneB;
                float absAngle;
                float absRotRad;
                float absBoneD;
                float absBoneC;
                if (absWorldRotateMix != 0.0f) {
                    float absBoneA = absWorldBone.a;
                    absBoneB = absWorldBone.b;
                    absBoneC = absWorldBone.c;
                    absBoneD = absWorldBone.d;
                    absRotRad = RigMath.atan2(absTargetC, absTargetA) - RigMath.atan2(absBoneC, absBoneA) + absOffsetRotationRad;
                    if (absRotRad > (float)Math.PI) {
                        absRotRad -= (float)Math.PI * 2;
                    } else if (absRotRad < (float)(-Math.PI)) {
                        absRotRad += (float)Math.PI * 2;
                    }
                    absAngle = absRotRad *= absWorldRotateMix;
                    float absCos = (float)Math.cos(absRotRad);
                    absAngle = absRotRad;
                    absRotRad = (float)Math.sin(absAngle);
                    absWorldBone.a = absCos * absBoneA - absRotRad * absBoneC;
                    absWorldBone.b = absCos * absBoneB - absRotRad * absBoneD;
                    absWorldBone.c = absRotRad * absBoneA + absCos * absBoneC;
                    absWorldBone.d = absRotRad * absBoneB + absCos * absBoneD;
                    absModified = true;
                }
                if (absWorldTranslateMix != 0.0f) {
                    Vector2 absTempVec = this.temp;
                    absWorldTarget.localToWorld(absTempVec.set(this.data.translationXOffset, this.data.translationYOffset));
                    absWorldBone.worldX += (absTempVec.x - absWorldBone.worldX) * absWorldTranslateMix;
                    absWorldBone.worldY += (absTempVec.y - absWorldBone.worldY) * absWorldTranslateMix;
                    absModified = true;
                }
                if (absWorldScaleMix > 0.0f) {
                    float absScaleFactor = (float)Math.sqrt(absWorldBone.a * absWorldBone.a + absWorldBone.c * absWorldBone.c);
                    if (absScaleFactor != 0.0f) {
                        absScaleFactor = (absScaleFactor + ((float)Math.sqrt(absTargetA * absTargetA + absTargetC * absTargetC) - absScaleFactor + this.data.scaleXOffset) * absWorldScaleMix) / absScaleFactor;
                    }
                    absWorldBone.a *= absScaleFactor;
                    absWorldBone.c *= absScaleFactor;
                    absScaleFactor = (float)Math.sqrt(absWorldBone.b * absWorldBone.b + absWorldBone.d * absWorldBone.d);
                    if (absScaleFactor != 0.0f) {
                        absScaleFactor = (absScaleFactor + ((float)Math.sqrt(absTargetB * absTargetB + absTargetD * absTargetD) - absScaleFactor + this.data.scaleYOffset) * absWorldScaleMix) / absScaleFactor;
                    }
                    absWorldBone.b *= absScaleFactor;
                    absWorldBone.d *= absScaleFactor;
                    absModified = true;
                }
                if (absWorldShearMix > 0.0f) {
                    float absShearB = absWorldBone.b;
                    absBoneB = absWorldBone.d;
                    absBoneC = RigMath.atan2(absBoneB, absShearB);
                    absBoneD = RigMath.atan2(absTargetD, absTargetB) - RigMath.atan2(absTargetC, absTargetA) - (absBoneC - RigMath.atan2(absWorldBone.c, absWorldBone.a));
                    if (absBoneD > (float)Math.PI) {
                        absBoneD -= (float)Math.PI * 2;
                    } else if (absBoneD < (float)(-Math.PI)) {
                        absBoneD += (float)Math.PI * 2;
                    }
                    absBoneD = absBoneC + (absBoneD + absOffsetShearYRad) * absWorldShearMix;
                    float absShearLenD = absBoneB;
                    absRotRad = (float)Math.sqrt(absShearB * absShearB + absShearLenD * absShearLenD);
                    absAngle = absBoneD;
                    absWorldBone.b = (float)Math.cos(absAngle) * absRotRad;
                    absAngle = absBoneD;
                    absWorldBone.d = (float)Math.sin(absAngle) * absRotRad;
                    absModified = true;
                }
                if (!absModified) continue;
                absWorldBone.appliedValid = false;
            }
        }
    }

    public final void setTarget(Bone target) {
        if (target == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.target = target;
    }

    public String toString() {
        return this.data.name;
    }
}

