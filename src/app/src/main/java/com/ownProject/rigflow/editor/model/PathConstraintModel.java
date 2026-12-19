package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;

public class PathConstraintModel extends ConstraintModel implements TooltipProvider {
    @ModelField(id=4101, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=1101, group="identity")
    public SlotModel targetSlot;
    @ModelField(id=2101, group="setup")
    public float setupPosition;
    @ModelField(id=3101, group="animate")
    public float animatePosition;
    @ModelField(id=2102, group="setup")
    public float setupTranslateMix = 1.0f;
    @ModelField(id=3102, group="animate")
    public float animateTranslateMix;
    @ModelField(id=2103, group="setup")
    public float setupRotateMix = 1.0f;
    @ModelField(id=3103, group="animate")
    public float animateRotateMix;
    @ModelField(id=3104, group="setup")
    public float offsetRotation;
    @ModelField(id=1102, group="identity")
    public boolean linkSliders = true;
    @ModelField(id=3105, group="setup")
    public float setupSpacing = 0.0f;
    @ModelField(id=3106, group="animate")
    public float animateSpacing;
    @ModelField(id=2104, group="setup")
    public SpacingMode spacingMode = SpacingMode.length;
    @ModelField(id=2105, group="setup")
    public RotateMode rotateMode = RotateMode.tangent;
    @ModelField(id=2106, group="setup")
    public PositionMode positionMode = PositionMode.percent;
    public final MutablePathConstraintData constraintData = new MutablePathConstraintData();
    public final EditorPathConstraintAdapter runtimeConstraint;
    public final EditorPathConstraintAdapter previewConstraint;

    public PathConstraintModel() {
        this.runtimeConstraint = new EditorPathConstraintAdapter(this, this.constraintData);
        this.previewConstraint = new EditorPathConstraintAdapter(this, this.constraintData);
    }

    public PathConstraintModel(PathConstraintModel pathConstraint, SkeletonModel skeletonModel) {
        super(pathConstraint, skeletonModel);
        this.runtimeConstraint = new EditorPathConstraintAdapter(this, this.constraintData);
        this.previewConstraint = new EditorPathConstraintAdapter(this, this.constraintData);
        this.bones = new Array(pathConstraint.bones.size);
        for (BoneModel bone : pathConstraint.bones) {
            BoneModel copiedBone = skeletonModel.findBone(bone.name);
            if (copiedBone == null) {
                throw new RuntimeException("Path constrained bone not found: " + bone.name);
            }
            this.bones.add(copiedBone);
        }
        this.targetSlot = skeletonModel.findSlot(pathConstraint.targetSlot.name);
        if (this.targetSlot == null) {
            throw new RuntimeException("Path constraint target bone not found: " + pathConstraint.targetSlot.name);
        }
        this.setupPosition = pathConstraint.setupPosition;
        this.animatePosition = pathConstraint.animatePosition;
        this.setupTranslateMix = pathConstraint.setupTranslateMix;
        this.animateTranslateMix = pathConstraint.animateTranslateMix;
        this.setupRotateMix = pathConstraint.setupRotateMix;
        this.animateRotateMix = pathConstraint.animateRotateMix;
        this.offsetRotation = pathConstraint.offsetRotation;
        this.linkSliders = pathConstraint.linkSliders;
        this.setupSpacing = pathConstraint.setupSpacing;
        this.animateSpacing = pathConstraint.animateSpacing;
        this.spacingMode = pathConstraint.spacingMode;
        this.rotateMode = pathConstraint.rotateMode;
        this.positionMode = pathConstraint.positionMode;
    }

    @Override
    public void validateLoaded() {
        for (int j = this.bones.size - 1; j >= 0; --j) {
            BoneModel bone = this.bones.get(j);
            if (this.skeleton.bones.contains(bone, true)) continue;
            ProjectIO.removeWithWarning(bone, "Removed invalid bone from path constraint: " + EditorGlobals.describeConstraint(this) + ", bone: " + EditorGlobals.describeBone(bone));
            this.bones.removeIndex(j);
        }
    }

    public void updateRuntimeConstraints() {
        this.constraintData.name = this.name;
        SlotData slotData = (SlotData)this.targetSlot.slotData;
        if (slotData == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.constraintData.target = slotData;
        if (this.positionMode == null) {
            throw new IllegalArgumentException("positionMode cannot be null.");
        }
        this.constraintData.positionMode = this.positionMode;
        if (this.spacingMode == null) {
            throw new IllegalArgumentException("spacingMode cannot be null.");
        }
        this.constraintData.spacingMode = this.spacingMode;
        if (this.rotateMode == null) {
            throw new IllegalArgumentException("rotateMode cannot be null.");
        }
        this.constraintData.rotateMode = this.rotateMode;
        this.constraintData.offsetRotation = this.offsetRotation;
        this.constraintData.position = this.setupPosition;
        this.constraintData.spacing = this.setupSpacing;
        this.constraintData.rotateMix = this.setupRotateMix;
        this.constraintData.translateMix = this.setupTranslateMix;
        this.constraintData.offsetRotation = this.offsetRotation;
        this.constraintData.order = this.skeleton.getActiveConstraintIndex(this);
        this.runtimeConstraint.setSlot(this.targetSlot.runtimeSlot);
        this.runtimeConstraint.position = this.getPosition();
        this.runtimeConstraint.rotateMix = this.getRotateMix();
        this.runtimeConstraint.translateMix = this.getTranslateMix();
        this.runtimeConstraint.spacing = this.getSpacing();
        this.previewConstraint.setSlot(this.targetSlot.previewSlot);
        this.previewConstraint.position = this.getPosition();
        this.previewConstraint.rotateMix = this.getRotateMix();
        this.previewConstraint.translateMix = this.getTranslateMix();
        this.previewConstraint.spacing = this.getSpacing();
        this.runtimeConstraint.bones.clear();
        this.previewConstraint.bones.clear();
        for (BoneModel bone : this.bones) {
            this.runtimeConstraint.bones.add(bone.runtimeBone);
            this.previewConstraint.bones.add(bone.previewBone);
        }
    }

    public float getPosition() {
        return EditorGlobals.editor.animateMode ? this.animatePosition : this.setupPosition;
    }

    public void setPosition(float position) {
        if (EditorGlobals.editor.animateMode) {
            this.animatePosition = position;
        } else {
            this.setupPosition = position;
        }
    }

    public float getRotateMix() {
        return EditorGlobals.editor.animateMode ? this.animateRotateMix : this.setupRotateMix;
    }

    public void setRotateMix(float value) {
        if (EditorGlobals.editor.animateMode) {
            this.animateRotateMix = value;
        } else {
            this.setupRotateMix = value;
        }
    }

    public float getTranslateMix() {
        return EditorGlobals.editor.animateMode ? this.animateTranslateMix : this.setupTranslateMix;
    }

    public void setTranslateMix(float value) {
        if (EditorGlobals.editor.animateMode) {
            this.animateTranslateMix = value;
        } else {
            this.setupTranslateMix = value;
        }
    }

    public float getSpacing() {
        return EditorGlobals.editor.animateMode ? this.animateSpacing : this.setupSpacing;
    }

    public void setSpacing(float value) {
        if (EditorGlobals.editor.animateMode) {
            this.animateSpacing = value;
        } else {
            this.setupSpacing = value;
        }
    }

    public boolean hasValidTargets() {
        if (this.targetSlot.skeleton != this.skeleton) {
            return false;
        }
        for (BoneModel bone : this.bones) {
            if (bone.skeleton != this.skeleton) {
                return false;
            }
            if (!bone.isAncestorOf(this.targetSlot.bone)) continue;
            return false;
        }
        return true;
    }

    public Color getDisplayColor(AttachmentModel attachment) {
        Color color = PathAttachmentModel.defaultColor;
        if (this.bones.notEmpty()) {
            color = this.bones.first().color;
            if (color.equals(BoneModel.defaultColor)) {
                color = null;
            }
        }
        if (color == null) {
            if (attachment == null) {
                attachment = this.targetSlot.getResolvedAttachment();
            }
            if (attachment instanceof PathAttachmentModel) {
                color = ((PathAttachmentModel)attachment).color;
            }
        }
        return color;
    }

    @Override
    public BoneModel getTargetBone() {
        return this.targetSlot.bone;
    }

    @Override
    public UndoableModel getTarget() {
        return this.targetSlot;
    }

    @Override
    public Array getBones() {
        return this.bones;
    }

    @Override
    public Array getNameSiblings() {
        return this.skeleton.pathConstraints;
    }

    @Override
    protected void recordAndSort() {
        EditorGlobals.recordAndSort(this.skeleton.pathConstraints);
    }

    @Override
    public void delete() {
        this.skeleton.deletePathConstraint(this);
    }

    @Override
    public String toString() {
        return this.name;
    }

    @Override
    public String getTypeName() {
        return "path";
    }
}

