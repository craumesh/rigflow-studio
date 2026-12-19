package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraint;

public class TransformConstraintModel extends ConstraintModel implements PostLoadNormalizable {
    public static final Color defaultColor = new Color(0xABE323FF);
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public BoneModel legacyBone;
    @ModelField(id=1101, group="identity")
    public BoneModel targetBone;
    @ModelField(id=2101, group="setup")
    public float setupTranslateMix;
    @ModelField(id=3101, group="animate")
    public float animateTranslateMix;
    @ModelField(id=2102, group="setup")
    public float offsetX;
    @ModelField(id=2103, group="setup")
    public float offsetY;
    @ModelField(id=2104, group="setup")
    public float setupRotateMix;
    @ModelField(id=3102, group="animate")
    public float animateRotateMix;
    @ModelField(id=2105, group="setup")
    public float setupScaleMix;
    @ModelField(id=2106, group="animate")
    public float animateScaleMix;
    @ModelField(id=2107, group="setup")
    public float setupShearMix;
    @ModelField(id=3103, group="animate")
    public float animateShearMix;
    @ModelField(id=2108, group="setup")
    public float offsetRotation;
    @ModelField(id=2109, group="setup")
    public boolean linkSliders;
    @ModelField(id=2110, group="setup")
    public float offsetScaleX;
    @ModelField(id=2111, group="setup")
    public float offsetScaleY;
    @ModelField(id=2112, group="setup")
    public float offsetShearY;
    @ModelField(id=4101, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=2113, group="setup")
    public boolean local;
    @ModelField(id=1102, group="identity")
    public boolean relative;
    public final MutableTransformConstraintData constraintData = new MutableTransformConstraintData();
    public final TransformConstraint runtimeConstraint;
    public final TransformConstraint previewConstraint;

    public TransformConstraintModel() {
        this.runtimeConstraint = new EditorTransformConstraintAdapter(this, this.constraintData, new Skeleton(new SkeletonData()));
        this.previewConstraint = new EditorTransformConstraintAdapter(this, this.constraintData, new Skeleton(new SkeletonData()));
    }

    public TransformConstraintModel(TransformConstraintModel transformConstraintModel, SkeletonModel skeletonModel) {
        super(transformConstraintModel, skeletonModel);
        this.runtimeConstraint = new EditorTransformConstraintAdapter(this, this.constraintData, new Skeleton(new SkeletonData()));
        this.previewConstraint = new EditorTransformConstraintAdapter(this, this.constraintData, new Skeleton(new SkeletonData()));
        this.bones = new Array(transformConstraintModel.bones.size);
        for (BoneModel bone : transformConstraintModel.bones) {
            BoneModel copiedBone = skeletonModel.findBone(bone.name);
            if (copiedBone == null) {
                throw new RuntimeException("Transform constrained bone not found: " + bone.name);
            }
            this.bones.add(copiedBone);
        }
        this.targetBone = skeletonModel.findBone(transformConstraintModel.targetBone.name);
        if (this.targetBone == null) {
            throw new RuntimeException("Transform constraint target bone not found: " + transformConstraintModel.targetBone.name);
        }
        this.setupTranslateMix = transformConstraintModel.setupTranslateMix;
        this.animateTranslateMix = transformConstraintModel.animateTranslateMix;
        this.setupRotateMix = transformConstraintModel.setupRotateMix;
        this.animateRotateMix = transformConstraintModel.animateRotateMix;
        this.setupScaleMix = transformConstraintModel.setupScaleMix;
        this.animateScaleMix = transformConstraintModel.animateScaleMix;
        this.setupShearMix = transformConstraintModel.setupShearMix;
        this.animateShearMix = transformConstraintModel.animateShearMix;
        this.offsetX = transformConstraintModel.offsetX;
        this.offsetY = transformConstraintModel.offsetY;
        this.offsetRotation = transformConstraintModel.offsetRotation;
        this.offsetScaleX = transformConstraintModel.offsetScaleX;
        this.offsetScaleY = transformConstraintModel.offsetScaleY;
        this.offsetShearY = transformConstraintModel.offsetShearY;
        this.local = transformConstraintModel.local;
        this.relative = transformConstraintModel.relative;
        this.linkSliders = transformConstraintModel.linkSliders;
    }

    @Override
    public void normalizeLoaded() {
        if (this.legacyBone != null) {
            this.bones.add(this.legacyBone);
            this.legacyBone = null;
        }
    }

    public void updateRuntimeConstraint() {
        this.constraintData.name = this.name;
        BoneData boneData = (BoneData)this.targetBone.boneData;
        if (boneData == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.constraintData.target = boneData;
        this.constraintData.rotationMix = this.setupRotateMix;
        this.constraintData.translationMix = this.setupTranslateMix;
        this.constraintData.scaleMix = this.setupScaleMix;
        this.constraintData.shearMix = this.setupShearMix;
        this.constraintData.rotationOffset = this.offsetRotation;
        this.constraintData.translationXOffset = this.offsetX;
        this.constraintData.translationYOffset = this.offsetY;
        this.constraintData.scaleXOffset = this.offsetScaleX;
        this.constraintData.scaleYOffset = this.offsetScaleY;
        this.constraintData.shearYOffset = this.offsetShearY;
        this.constraintData.local = this.local;
        this.constraintData.relative = this.relative;
        this.constraintData.order = this.skeleton.getActiveConstraintIndex(this);
        this.runtimeConstraint.setTarget(this.targetBone.runtimeBone);
        this.runtimeConstraint.rotateMix = this.getRotateMix();
        this.runtimeConstraint.translateMix = this.getTranslateMix();
        this.runtimeConstraint.scaleMix = this.getScaleMix();
        this.runtimeConstraint.shearMix = this.getShearMix();
        this.previewConstraint.setTarget(this.targetBone.previewBone);
        this.previewConstraint.rotateMix = this.getRotateMix();
        this.previewConstraint.translateMix = this.getTranslateMix();
        this.previewConstraint.scaleMix = this.getScaleMix();
        this.previewConstraint.shearMix = this.getShearMix();
        this.runtimeConstraint.bones.clear();
        this.previewConstraint.bones.clear();
        for (BoneModel bone : this.bones) {
            this.runtimeConstraint.bones.add(bone.runtimeBone);
            this.previewConstraint.bones.add(bone.previewBone);
        }
    }

    public float getRotateMix() {
        return EditorGlobals.editor.animateMode ? this.animateRotateMix : this.setupRotateMix;
    }

    public void setRotateMix(float mix) {
        if (EditorGlobals.editor.animateMode) {
            this.animateRotateMix = mix;
        } else {
            this.setupRotateMix = mix;
        }
    }

    public float getTranslateMix() {
        return EditorGlobals.editor.animateMode ? this.animateTranslateMix : this.setupTranslateMix;
    }

    public void setTranslateMix(float mix) {
        if (EditorGlobals.editor.animateMode) {
            this.animateTranslateMix = mix;
        } else {
            this.setupTranslateMix = mix;
        }
    }

    public float getScaleMix() {
        return EditorGlobals.editor.animateMode ? this.animateScaleMix : this.setupScaleMix;
    }

    public void setScaleMix(float mix) {
        if (EditorGlobals.editor.animateMode) {
            this.animateScaleMix = mix;
        } else {
            this.setupScaleMix = mix;
        }
    }

    public float getShearMix() {
        return EditorGlobals.editor.animateMode ? this.animateShearMix : this.setupShearMix;
    }

    public void setShearMix(float mix) {
        if (EditorGlobals.editor.animateMode) {
            this.animateShearMix = mix;
        } else {
            this.setupShearMix = mix;
        }
    }

    public boolean isValid() {
        if (this.targetBone.skeleton != this.skeleton) {
            return false;
        }
        for (BoneModel bone : this.bones) {
            if (bone.skeleton != this.skeleton) {
                return false;
            }
            if (!bone.isAncestorOf(this.targetBone)) continue;
            return false;
        }
        return true;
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
        return this.skeleton.transformConstraints;
    }

    @Override
    protected void recordAndSort() {
        EditorGlobals.recordAndSort(this.skeleton.transformConstraints);
    }

    @Override
    public void delete() {
        this.skeleton.deleteTransformConstraint(this);
    }

    @Override
    public String getTypeName() {
        return "transform";
    }
}

