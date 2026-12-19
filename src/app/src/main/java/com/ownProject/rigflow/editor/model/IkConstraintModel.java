package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;

public class IkConstraintModel extends ConstraintModel {
    public static final Color defaultColor = new Color(1.0f, 0.25f, 0.0f, 1.0f);
    @ModelField(id=4101, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=1101, group="identity")
    public BoneModel targetBone;
    @ModelField(id=2101, group="setup")
    public int setupBendDirection = 1;
    @ModelField(id=2102, group="setup")
    public float setupMix = 1.0f;
    @ModelField(id=3101, group="animate")
    public float animateMix;
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public boolean legacyBendPositive;
    @ModelField(id=3102, group="animate")
    public int animateBendDirection;
    @ModelField(id=2103, group="setup")
    public boolean setupStretch;
    @ModelField(id=2104, group="animate")
    public boolean animateStretch;
    @ModelField(id=2105, group="setup")
    public boolean setupCompress;
    @ModelField(id=3103, group="animate")
    public boolean animateCompress;
    @ModelField(id=3104, group="setup")
    public boolean uniform;
    @ModelField(id=2106, group="setup")
    public float setupSoftness;
    @ModelField(id=3105, group="animate")
    public float animateSoftness;
    public final MutableIkConstraintData constraintData = new MutableIkConstraintData();
    public final EditorIkConstraintAdapter runtimeConstraint;
    public final EditorIkConstraintAdapter previewConstraint;

    public IkConstraintModel() {
        this.runtimeConstraint = new EditorIkConstraintAdapter(this, this.constraintData);
        this.previewConstraint = new EditorIkConstraintAdapter(this, this.constraintData);
    }

    public IkConstraintModel(IkConstraintModel source, SkeletonModel skeletonModel) {
        super(source, skeletonModel);
        this.runtimeConstraint = new EditorIkConstraintAdapter(this, this.constraintData);
        this.previewConstraint = new EditorIkConstraintAdapter(this, this.constraintData);
        this.bones = new Array(source.bones.size);
        for (BoneModel bone : source.bones) {
            BoneModel mappedBone = skeletonModel.findBone(bone.name);
            if (mappedBone == null) {
                throw new RuntimeException("IK constrained bone not found: " + bone.name);
            }
            this.bones.add(mappedBone);
        }
        this.targetBone = skeletonModel.findBone(source.targetBone.name);
        if (this.targetBone == null) {
            throw new RuntimeException("IK constraint target bone not found: " + source.targetBone.name);
        }
        this.setupBendDirection = source.setupBendDirection;
        this.setupMix = source.setupMix;
        this.animateMix = source.animateMix;
        this.setupSoftness = source.setupSoftness;
        this.animateSoftness = source.animateSoftness;
        this.animateBendDirection = source.animateBendDirection;
        this.setupStretch = source.setupStretch;
        this.animateStretch = source.animateStretch;
        this.setupCompress = source.setupCompress;
        this.animateCompress = source.animateCompress;
        this.uniform = source.uniform;
    }

    public void updateRuntime() {
        this.constraintData.name = this.name;
        BoneData boneData = (BoneData)this.targetBone.boneData;
        if (boneData == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.constraintData.target = boneData;
        this.constraintData.bendDirection = this.setupBendDirection;
        this.constraintData.shouldStretch = this.setupStretch;
        this.constraintData.shouldCompress = this.setupCompress;
        this.constraintData.isUniform = this.uniform;
        this.constraintData.mix = this.setupMix;
        this.constraintData.softness = this.setupSoftness;
        this.constraintData.order = this.skeleton.getActiveConstraintIndex(this);
        this.runtimeConstraint.setTarget(this.targetBone.runtimeBone);
        this.runtimeConstraint.mix = this.getMix();
        this.runtimeConstraint.softness = this.getSoftness();
        this.runtimeConstraint.bendDirection = this.getBendDirection();
        this.runtimeConstraint.stretch = this.isStretch();
        this.runtimeConstraint.compress = this.isCompress();
        this.previewConstraint.setTarget(this.targetBone.previewBone);
        this.previewConstraint.mix = this.getMix();
        this.previewConstraint.softness = this.getSoftness();
        this.previewConstraint.bendDirection = this.getBendDirection();
        this.previewConstraint.stretch = this.isStretch();
        this.previewConstraint.compress = this.isCompress();
        this.runtimeConstraint.bones.clear();
        this.previewConstraint.bones.clear();
        for (BoneModel bone : this.bones) {
            this.runtimeConstraint.bones.add(bone.runtimeBone);
            this.previewConstraint.bones.add(bone.previewBone);
        }
    }

    public float getMix() {
        return EditorGlobals.editor.animateMode ? this.animateMix : this.setupMix;
    }

    public void setMix(float mix) {
        if (EditorGlobals.editor.animateMode) {
            this.animateMix = mix;
        } else {
            this.setupMix = mix;
        }
    }

    public float getSoftness() {
        return EditorGlobals.editor.animateMode ? this.animateSoftness : this.setupSoftness;
    }

    public void setSoftness(float softness) {
        if (EditorGlobals.editor.animateMode) {
            this.animateSoftness = softness;
        } else {
            this.setupSoftness = softness;
        }
    }

    public int getBendDirection() {
        return EditorGlobals.editor.animateMode ? this.animateBendDirection : this.setupBendDirection;
    }

    public void setBendDirection(int bendDirection) {
        if (EditorGlobals.editor.animateMode) {
            this.animateBendDirection = bendDirection;
        } else {
            this.setupBendDirection = bendDirection;
        }
    }

    public boolean isStretch() {
        return EditorGlobals.editor.animateMode ? this.animateStretch : this.setupStretch;
    }

    public void setStretch(boolean stretch) {
        if (EditorGlobals.editor.animateMode) {
            this.animateStretch = stretch;
        } else {
            this.setupStretch = stretch;
        }
    }

    public boolean isCompress() {
        return EditorGlobals.editor.animateMode ? this.animateCompress : this.setupCompress;
    }

    public void setCompress(boolean compress) {
        if (EditorGlobals.editor.animateMode) {
            this.animateCompress = compress;
        } else {
            this.setupCompress = compress;
        }
    }

    public boolean isValidSetup() {
        BoneModel bone = this.bones.first();
        if (bone.skeleton != this.skeleton) {
            return false;
        }
        if (this.bones.size > 1) {
            if (bone.transformMode != TransformMode.normal) {
                return false;
            }
            BoneModel childBone = this.bones.get(1);
            if (childBone.skeleton != this.skeleton) {
                return false;
            }
            if (childBone.parent != bone) {
                return false;
            }
            if (childBone.transformMode != TransformMode.normal) {
                return false;
            }
        }
        if (this.targetBone.skeleton != this.skeleton) {
            return false;
        }
        return !bone.isAncestorOf(this.targetBone);
    }

    @Override
    public BoneModel getTargetBone() {
        return this.targetBone;
    }

    @Override
    public UndoableModel getTarget() {
        return this.targetBone;
    }

    @Override
    public Array getBones() {
        return this.bones;
    }

    @Override
    public Array getNameSiblings() {
        return this.skeleton.ikConstraints;
    }

    @Override
    protected void recordAndSort() {
        EditorGlobals.recordAndSort(this.skeleton.ikConstraints);
    }

    @Override
    public void delete() {
        this.skeleton.deleteIkConstraint(this);
    }

    @Override
    public String getTypeName() {
        return "ik";
    }
}

