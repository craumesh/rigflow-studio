package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneModel extends DrawOrderModel implements DeletableModel, DuplicatableModel, ColorableModel, TransformableModel, EditorNodeItem, AnimationKeyedItem, SelectableModel, PostLoadNormalizable, TooltipProvider {
    public static final Color defaultColor = new Color(0x9B9B9BFF);
    @ModelField(id=1101, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1102, group="identity")
    public String name;
    @ModelField(id=1103, group="identity")
    public boolean visible = true;
    @ModelField(id=1104, group="identity")
    public BoneModel parent;
    @ModelField(id=3101, group="animate")
    public float animateX;
    @ModelField(id=3102, group="animate")
    public float animateY;
    @ModelField(id=3103, group="animate")
    public float animateRotation;
    @ModelField(id=3104, group="animate")
    public float animateScaleX = 1.0f;
    @ModelField(id=3105, group="animate")
    public float animateScaleY = 1.0f;
    @ModelField(id=2101, group="setup")
    public float length;
    @ModelField(id=2102, group="setup")
    public float setupX;
    @ModelField(id=2103, group="setup")
    public float setupY;
    @ModelField(id=2104, group="setup")
    public float setupRotation;
    @ModelField(id=2105, group="setup")
    public float setupScaleX = 1.0f;
    @ModelField(id=2106, group="setup")
    public float setupScaleY = 1.0f;
    @Deprecated
    @ModelField(id=9101, group="legacy")
    public boolean selectable = true;
    @Deprecated
    @ModelField(id=9102, group="legacy")
    public boolean expanded = true;
    @ModelField(id=1105, group="identity")
    public Color color = new Color(defaultColor);
    @Deprecated
    @ModelField(id=9103, group="legacy")
    public Array<BoneModel> legacyChildren;
    @Deprecated
    @ModelField(id=9104, group="legacy")
    public boolean inheritRotation;
    @Deprecated
    @ModelField(id=9105, group="legacy")
    public boolean inheritScale;
    @Deprecated
    @ModelField(id=9106, group="legacy")
    public boolean inheritReflection;
    @Deprecated
    @ModelField(id=9107, group="legacy")
    public boolean skinRequired;
    @ModelField(id=2107, group="setup")
    public float setupShearX;
    @ModelField(id=3106, group="animate")
    public float animateShearX;
    @ModelField(id=2108, group="setup")
    public float setupShearY;
    @ModelField(id=3107, group="animate")
    public float animateShearY;
    @ModelField(id=2109, group="setup")
    public TransformMode transformMode;
    @ModelField(id=1106, group="identity")
    public String iconName = "bone";
    @ModelField(id=3108, group="animate")
    public boolean showName;
    @ModelField(id=1107, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=4101, group="collection")
    public Array<SkinModel> skins = new Array<>();
    @ModelField(id=9108, group="legacy")
    @Deprecated
    public int legacyId;
    public final MutableBoneData boneData = new MutableBoneData();
    public final EditorBone runtimeBone = new EditorBone(this.boneData);
    public final EditorBone previewBone = new EditorBone(this.boneData);
    private final Array<BoneModel> childrenScratch = new Array<>();
    public final Array<PathConstraintModel> constrainingPathConstraints = new Array<>();
    public final Array<TransformConstraintModel> targetingTransformConstraints = new Array<>();
    public final Array<TransformConstraintModel> constrainingTransformConstraints = new Array<>();
    public final Array<IkConstraintModel> targetingIkConstraints = new Array<>();
    public final Array<IkConstraintModel> constrainingIkConstraints = new Array<>();
    public float ikTargetMix;
    public final Matrix3 worldTransformScratch = new Matrix3();
    public float inheritedScaleX;
    public float inheritedScaleY;
    public boolean sortVisited;
    public boolean constraintOrderVisited;
    public boolean active = true;
    public boolean visibleInTree = true;
    public boolean skinDependent;
    public boolean leadsToSkinBone;
    public int index = -1;
    public TimelineGroupModel timelineGroup = new BoneTimelineGroupModel(this);

    public BoneModel() {
    }

    public BoneModel(BoneModel source, SkeletonModel skeleton, BoneModel parent) {
        super(source);
        this.skeleton = skeleton;
        this.parent = parent;
        this.name = source.name;
        this.iconName = source.iconName;
        this.visible = source.visible;
        this.animateX = source.animateX;
        this.animateY = source.animateY;
        this.animateRotation = source.animateRotation;
        this.animateScaleX = source.animateScaleX;
        this.animateScaleY = source.animateScaleY;
        this.animateShearX = source.animateShearX;
        this.setupShearX = source.setupShearX;
        this.setupShearY = source.setupShearY;
        this.length = source.length;
        this.setupX = source.setupX;
        this.setupY = source.setupY;
        this.setupRotation = source.setupRotation;
        this.setupScaleX = source.setupScaleX;
        this.setupScaleY = source.setupScaleY;
        this.color.set(source.color);
        this.transformMode = source.transformMode;
        this.index = source.index;
        for (SkinModel skinModel : source.skins) {
            skinModel = (SkinModel)skeleton.skinsRoot.findItemByPath(skinModel.getFullPath());
            if (skinModel == null) continue;
            this.skins.add(skinModel);
        }
        this.runtimeBone.active = source.runtimeBone.isActive();
    }

    @Override
    public void normalizeLoaded() {
        if (this.iconName == null) {
            this.iconName = "bone";
        }
        if (ProjectIO.loadVersion() <= 11) {
            this.exportEnabled = true;
        }
        this.color = new Color(this.color);
        if (this.inheritRotation || this.inheritScale) {
            ProjectIO.addWarning("Flip X/Y is no longer supported: " + EditorGlobals.describeBone(this));
        }
        if (this.transformMode == null) {
            this.transformMode = this.expanded && this.selectable ? TransformMode.normal : (this.selectable ? TransformMode.noRotationOrReflection : (this.expanded ? TransformMode.noScale : TransformMode.onlyTranslation));
        }
        int boneCount = this.skeleton.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            this.skeleton.bones.get(j).index = j;
        }
        if (Float.isNaN(this.setupScaleX)) {
            this.setupScaleX = 0.0f;
        }
        if (Float.isNaN(this.setupScaleY)) {
            this.setupScaleY = 0.0f;
        }
        if (Float.isNaN(this.animateScaleX)) {
            this.animateScaleX = 0.0f;
        }
        if (Float.isNaN(this.animateScaleY)) {
            this.animateScaleY = 0.0f;
        }
    }

    @Override
    public void validateLoaded() {
        this.updateConstraintLists();
        for (int j = this.skins.size - 1; j >= 0; --j) {
            SkinModel skin = this.skins.get(j);
            if (skin.bones.contains(this, true)) continue;
            ProjectIO.addWarning("Bone removed from skin: " + EditorGlobals.describeBone(this) + ", " + EditorGlobals.describeSkin(skin));
            this.skins.removeIndex(j);
        }
        for (IkConstraintModel constraint : this.constrainingIkConstraints) {
            if (constraint.bones.size > 1) {
                this.transformMode = TransformMode.normal;
                break;
            }
        }
        if (this.iconName == null) {
            this.iconName = this.targetingIkConstraints.notEmpty() ? "ik" : "bone";
        }
    }

    public void updateRuntimeBones() {
        this.boneData.index = this.index;
        this.boneData.name = this.name;
        MutableBoneData parentData = this.parent == null ? null : this.parent.boneData;
        this.boneData.parent = parentData;
        this.boneData.length = this.length;
        this.boneData.x = this.setupX;
        this.boneData.y = this.setupY;
        this.boneData.rotation = this.setupRotation;
        this.boneData.scaleX = this.setupScaleX;
        this.boneData.scaleY = this.setupScaleY;
        this.boneData.shearX = this.setupShearX;
        this.boneData.shearY = this.setupShearY;
        if (this.transformMode == null) {
            throw new IllegalArgumentException("transformMode cannot be null.");
        }
        this.boneData.transformMode = this.transformMode;
        // An inactive bone is skin-required at runtime: ConstraintPipeline.compile keeps it inactive unless the active skin contains it or one of its descendant bones.
        this.boneData.skinRequired = !this.active;
        this.runtimeBone.skeletonModel = this.skeleton;
        this.runtimeBone.boneModel = this;
        this.runtimeBone.setSkeleton(this.skeleton.runtimeSkeleton);
        if (this.parent == null) {
            this.runtimeBone.setParent((Bone)null);
            this.inheritedScaleX = this.runtimeBone.scaleX;
            this.inheritedScaleY = this.runtimeBone.scaleY;
        } else {
            if (this.parent == this) {
                throw new RuntimeException("Bone cannot be its own parent: " + EditorGlobals.describeBone(this));
            }
            this.runtimeBone.setParent(this.parent.runtimeBone);
            this.inheritedScaleX = this.parent.runtimeBone.scaleX * this.runtimeBone.scaleX;
            this.inheritedScaleY = this.parent.runtimeBone.scaleY * this.runtimeBone.scaleY;
        }
        this.runtimeBone.x = this.getActiveX();
        this.runtimeBone.y = this.getActiveY();
        this.runtimeBone.rotation = this.getActiveRotation();
        this.runtimeBone.scaleX = this.getActiveScaleX();
        this.runtimeBone.scaleY = this.getActiveScaleY();
        this.runtimeBone.shearX = this.getActiveShearX();
        this.runtimeBone.shearY = this.getActiveShearY();
        this.runtimeBone.children.clear();
        if (this.parent != null) {
            this.parent.runtimeBone.children.add(this.runtimeBone);
        }
        this.runtimeBone.updateConstraint();
        this.previewBone.skeletonModel = this.skeleton;
        this.previewBone.boneModel = this;
        this.previewBone.setSkeleton(this.skeleton.previewSkeleton);
        this.previewBone.setParent(this.parent == null ? null : this.parent.previewBone);
        this.previewBone.x = this.animateX;
        this.previewBone.y = this.animateY;
        this.previewBone.rotation = this.animateRotation;
        this.previewBone.scaleX = this.animateScaleX;
        this.previewBone.scaleY = this.animateScaleY;
        this.previewBone.shearX = this.animateShearX;
        this.previewBone.shearY = this.animateShearY;
        this.previewBone.children.clear();
        if (this.parent != null) {
            this.parent.previewBone.children.add(this.previewBone);
        }
        if (EditorGlobals.editor.animateMode || ModelUiBridge.isPreviewViewShown()) {
            this.previewBone.updateConstraint();
        }
        this.updateConstraintLists();
    }

    private void updateConstraintLists() {
        this.constrainingPathConstraints.clear();
        Object[] constraintItems = this.skeleton.pathConstraints.items;
        int constraintCount = this.skeleton.pathConstraints.size;
        for (int constraintIndex = 0; constraintIndex < constraintCount; ++constraintIndex) {
            PathConstraintModel pathConstraint = (PathConstraintModel)constraintItems[constraintIndex];
            if (!pathConstraint.active) continue;
            Object[] boneItems = pathConstraint.bones.items;
            int boneCount = pathConstraint.bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel bone = (BoneModel)boneItems[boneIndex];
                if (bone == this) {
                    this.constrainingPathConstraints.add(pathConstraint);
                    break;
                }
            }
        }
        this.targetingTransformConstraints.clear();
        this.constrainingTransformConstraints.clear();
        constraintItems = this.skeleton.transformConstraints.items;
        constraintCount = this.skeleton.transformConstraints.size;
        for (int constraintIndex = 0; constraintIndex < constraintCount; ++constraintIndex) {
            TransformConstraintModel transformConstraint = (TransformConstraintModel)constraintItems[constraintIndex];
            if (!transformConstraint.active) continue;
            if (transformConstraint.targetBone == this) {
                this.targetingTransformConstraints.add(transformConstraint);
            }
            Object[] boneItems = transformConstraint.bones.items;
            int boneCount = transformConstraint.bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel bone = (BoneModel)boneItems[boneIndex];
                if (bone == this) {
                    this.constrainingTransformConstraints.add(transformConstraint);
                    break;
                }
            }
        }
        this.targetingIkConstraints.clear();
        this.constrainingIkConstraints.clear();
        this.ikTargetMix = 0.0f;
        constraintItems = this.skeleton.ikConstraints.items;
        constraintCount = this.skeleton.ikConstraints.size;
        for (int constraintIndex = 0; constraintIndex < constraintCount; ++constraintIndex) {
            IkConstraintModel ikConstraint = (IkConstraintModel)constraintItems[constraintIndex];
            if (!ikConstraint.active) continue;
            if (ikConstraint.targetBone == this) {
                this.targetingIkConstraints.add(ikConstraint);
                this.ikTargetMix += ikConstraint.getMix();
            }
            Object[] boneItems = ikConstraint.bones.items;
            int boneCount = ikConstraint.bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel bone = (BoneModel)boneItems[boneIndex];
                if (bone == this) {
                    this.constrainingIkConstraints.add(ikConstraint);
                    break;
                }
            }
        }
        if (this.ikTargetMix > 0.0f) {
            this.ikTargetMix /= (float)this.targetingIkConstraints.size;
        }
    }

    public float getActiveX() {
        return EditorGlobals.editor.animateMode ? this.animateX : this.setupX;
    }

    public float getActiveY() {
        return EditorGlobals.editor.animateMode ? this.animateY : this.setupY;
    }

    public float getActiveRotation() {
        return EditorGlobals.editor.animateMode ? this.animateRotation : this.setupRotation;
    }

    public float getActiveScaleX() {
        return EditorGlobals.editor.animateMode ? this.animateScaleX : this.setupScaleX;
    }

    public float getActiveScaleY() {
        return EditorGlobals.editor.animateMode ? this.animateScaleY : this.setupScaleY;
    }

    public float getActiveShearX() {
        return EditorGlobals.editor.animateMode ? this.animateShearX : this.setupShearX;
    }

    public float getActiveShearY() {
        return EditorGlobals.editor.animateMode ? this.animateShearY : this.setupShearY;
    }

    public void setActiveX(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateX = x;
        } else {
            this.setupX = x;
        }
    }

    public void setActiveY(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateY = x;
        } else {
            this.setupY = x;
        }
    }

    public void setActiveRotation(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateRotation = x;
        } else {
            this.setupRotation = x;
        }
    }

    public void setActiveScaleX(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateScaleX = x;
        } else {
            this.setupScaleX = x;
        }
    }

    public void setActiveScaleY(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateScaleY = x;
        } else {
            this.setupScaleY = x;
        }
    }

    public void setActiveShearX(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateShearX = x;
        } else {
            this.setupShearX = x;
        }
    }

    public void setActiveShearY(float x) {
        if (EditorGlobals.editor.animateMode) {
            this.animateShearY = x;
        } else {
            this.setupShearY = x;
        }
    }

    @Override
    public Vector2 getWorldPosition(Vector2 out) {
        EditorBone editorBone = this.runtimeBone;
        Bone bone = (Bone)this.runtimeBone;
        return out.set(editorBone.worldX, bone.worldY);
    }

    public float getWorldX() {
        return this.runtimeBone.worldX;
    }

    public float getWorldY() {
        return this.runtimeBone.worldY;
    }

    public float getWorldScaleX() {
        return this.runtimeBone.getWorldScaleX() * this.getScaleXSign();
    }

    public float getWorldScaleY() {
        return this.runtimeBone.getWorldScaleY() * this.getScaleYSign();
    }

    public float getScaleXSign() {
        float sign = 1.0f;
        Bone bone = this.runtimeBone;
        while (bone != null) {
            EditorBone editorBone = (EditorBone)bone;
            sign *= Math.signum(editorBone.scaleX);
            editorBone = (EditorBone)bone;
            bone = editorBone.parent;
        }
        return sign;
    }

    public float getScaleYSign() {
        float sign = 1.0f;
        Bone bone = this.runtimeBone;
        while (bone != null) {
            EditorBone editorBone = (EditorBone)bone;
            sign *= Math.signum(editorBone.scaleY);
            bone = editorBone.parent;
        }
        return sign;
    }

    public float getReflectionSign() {
        float sign = 1.0f;
        Bone bone = this.runtimeBone;
        while (bone != null) {
            EditorBone editorBone = (EditorBone)bone;
            sign *= Math.signum(editorBone.scaleX) * Math.signum(editorBone.scaleY);
            bone = editorBone.parent;
        }
        return sign;
    }

    public float getWorldRotationX() {
        return this.runtimeBone.getWorldRotationX();
    }

    public float computeWorldRotationY() {
        EditorBone editorBone = this.runtimeBone;
        return (float)Math.atan2(editorBone.d, editorBone.b) * MathUtils.radiansToDegrees;
    }

    public Matrix3 getWorldMatrix() {
        return this.runtimeBone.getWorldTransform(this.worldTransformScratch);
    }

    public boolean isAncestorOf(BoneModel bone) {
        while (bone != null) {
            if (bone == this) {
                return true;
            }
            bone = bone.parent;
        }
        return false;
    }

    public void changeParent(BoneModel newParent) {
        if (newParent == null) {
            throw new IllegalArgumentException("newParent cannot be null.");
        }
        if (this == newParent) {
            throw new IllegalArgumentException();
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            Vector2 worldPosition = new Vector2(this.getWorldX(), this.getWorldY());
            float rotationDelta = newParent.getWorldRotationX() - this.parent.getWorldRotationX();
            UndoManager.record(this);
            this.parent = newParent;
            for (int index = this.skeleton.ikConstraints.size - 1; index >= 0; --index) {
                IkConstraintModel ikConstraint = this.skeleton.ikConstraints.get(index);
                if (ikConstraint.isValidSetup()) continue;
                this.skeleton.deleteIkConstraint(ikConstraint);
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
            }
            for (int index = this.skeleton.transformConstraints.size - 1; index >= 0; --index) {
                TransformConstraintModel transformConstraint = this.skeleton.transformConstraints.get(index);
                if (transformConstraint.isValid()) continue;
                this.skeleton.deleteTransformConstraint(transformConstraint);
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
            }
            for (int index = this.skeleton.pathConstraints.size - 1; index >= 0; --index) {
                PathConstraintModel pathConstraint = this.skeleton.pathConstraints.get(index);
                if (pathConstraint.hasValidTargets()) continue;
                this.skeleton.deletePathConstraint(pathConstraint);
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
            }
            for (BoneModel bone : this.skeleton.bones) {
                bone.updateRuntimeBones();
            }
            UndoManager.record(this.skeleton.bones);
            ModelComparator.sortBonesParentFirst(this.skeleton.bones);
            int boneCount = this.skeleton.bones.size;
            for (int j = 0; j < boneCount; ++j) {
                this.skeleton.bones.get(j).index = j;
            }
            this.skeleton.updateWorldTransform();
            Editor.worldToLocal(newParent, worldPosition);
            this.setupX = worldPosition.x;
            this.setupY = worldPosition.y;
            this.setupRotation = EditorGlobals.normalizeAngle(this.setupRotation - rotationDelta);
            this.skeleton.updateWorldTransform();
            EditorGlobals.editor.updateSlotVisibility(this.skeleton);
        }
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean resortSkins) {
        this.name = newName;
        if (resortSkins) {
            for (SkinModel skinModel : this.skins) {
                EditorGlobals.recordAndSort(skinModel.bones);
            }
        }
    }

    @Override
    public Array<BoneModel> getNameSiblings() {
        return this.skeleton.bones;
    }

    @Override
    public void delete() {
        this.skeleton.deleteBone(this, 0);
    }

    @Override
    public Object duplicate(boolean copyAnimations) {
        Array<EditorModelBase> attachments = new Array<>();
        ObjectMap<BoneModel, BoneModel> boneMap = new ObjectMap<>();
        BoneModel boneModel = EditorGlobals.projectActions.duplicateBone(this, this.parent, copyAnimations, boneMap, attachments);
        for (EditorModelBase attachment : attachments) {
            if (!(attachment instanceof VertexAttachmentModel)) continue;
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
            int boneCount = vertexAttachmentModel.weights.bones.size;
            for (int index = 0; index < boneCount; ++index) {
                BoneModel mappedBone = boneMap.get(vertexAttachmentModel.weights.bones.get(index));
                if (mappedBone == null) continue;
                vertexAttachmentModel.weights.bones.set(index, mappedBone);
            }
        }
        return boneModel;
    }

    public Array<BoneModel> getChildren() {
        this.childrenScratch.clear();
        int boneCount = this.skeleton.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel bone = this.skeleton.bones.get(j);
            if (bone.parent != this) continue;
            this.childrenScratch.add(bone);
        }
        return this.childrenScratch;
    }

    public Vector2 localToBoneLocal(BoneModel targetBone, Vector2 point) {
        point.mul(this.getWorldMatrix()).sub(this.getWorldX(), this.getWorldY());
        point.add(targetBone.getWorldX(), targetBone.getWorldY());
        Editor.worldToLocal(targetBone, point);
        return point;
    }

    public boolean isFullyConstrained(boolean checkScale, boolean checkRotate, boolean checkTranslate, boolean checkAnyTranslate, boolean checkShear) {
        int transformCount = this.constrainingTransformConstraints.size;
        for (int index = 0; index < transformCount; ++index) {
            TransformConstraintModel transformConstraint = this.constrainingTransformConstraints.get(index);
            float rotateMix = transformConstraint.getRotateMix();
            float translateMix = transformConstraint.getTranslateMix();
            float scaleMix = transformConstraint.getScaleMix();
            float shearMix = transformConstraint.getShearMix();
            if (checkAnyTranslate && translateMix != 0.0f) {
                return true;
            }
            if (transformConstraint.relative) continue;
            if (checkRotate && rotateMix == 1.0f) {
                return true;
            }
            if (checkTranslate && translateMix == 1.0f) {
                return true;
            }
            if (checkScale && scaleMix == 1.0f) {
                return true;
            }
            if (!checkShear || shearMix != 1.0f) continue;
            return true;
        }
        int pathCount = this.constrainingPathConstraints.size;
        for (int index = 0; index < pathCount; ++index) {
            PathConstraintModel pathConstraint = this.constrainingPathConstraints.get(index);
            float rotateMix = pathConstraint.getRotateMix();
            float translateMix = pathConstraint.getTranslateMix();
            if (checkAnyTranslate && translateMix != 0.0f) {
                return true;
            }
            if (checkRotate && rotateMix == 1.0f) {
                return true;
            }
            if (!checkTranslate || translateMix != 1.0f) continue;
            return true;
        }
        int ikCount = this.constrainingIkConstraints.size;
        for (int index = 0; index < ikCount; ++index) {
            IkConstraintModel ikConstraint = this.constrainingIkConstraints.get(index);
            float mix = ikConstraint.getMix();
            if (checkAnyTranslate && mix > 0.0f) {
                return true;
            }
            if (checkRotate && mix == 1.0f) {
                return true;
            }
            if (!checkShear || ikConstraint.bones.size <= 1 || ikConstraint.bones.first() != this) continue;
            return true;
        }
        return false;
    }

    public boolean hasConstraintMix() {
        int transformCount = this.constrainingTransformConstraints.size;
        for (int index = 0; index < transformCount; ++index) {
            TransformConstraintModel transformConstraint = this.constrainingTransformConstraints.get(index);
            if (transformConstraint.getRotateMix() != 0.0f) {
                return true;
            }
            if (transformConstraint.getTranslateMix() != 0.0f) {
                return true;
            }
            if (transformConstraint.getScaleMix() != 0.0f) {
                return true;
            }
            if (transformConstraint.getShearMix() == 0.0f) continue;
            return true;
        }
        int pathCount = this.constrainingPathConstraints.size;
        for (int index = 0; index < pathCount; ++index) {
            PathConstraintModel pathConstraint = this.constrainingPathConstraints.get(index);
            if (pathConstraint.getRotateMix() > 0.0f) {
                return true;
            }
            if (!(pathConstraint.getTranslateMix() > 0.0f)) continue;
            return true;
        }
        int ikCount = this.constrainingIkConstraints.size;
        for (int index = 0; index < ikCount; ++index) {
            if (this.constrainingIkConstraints.get(index).getMix() == 0.0f) continue;
            return true;
        }
        return false;
    }

    public boolean isInMultiBoneIk() {
        int count = this.constrainingIkConstraints.size;
        for (int j = 0; j < count; ++j) {
            if (this.constrainingIkConstraints.get(j).bones.size <= 1) continue;
            return true;
        }
        return false;
    }

    public boolean isFirstIkBone() {
        int count = this.constrainingIkConstraints.size;
        for (int j = 0; j < count; ++j) {
            if (this.constrainingIkConstraints.get(j).bones.first() != this) continue;
            return true;
        }
        return false;
    }

    public boolean isSecondIkBone() {
        int count = this.constrainingIkConstraints.size;
        for (int j = 0; j < count; ++j) {
            Array<BoneModel> ikBones = this.constrainingIkConstraints.get(j).bones;
            if (ikBones.size != 2 || ikBones.get(1) != this) continue;
            return true;
        }
        return false;
    }

    @Override
    public Color getColor() {
        return this.color;
    }

    public String toString() {
        return this.name;
    }

    public boolean inheritsRotation() {
        return this.transformMode != TransformMode.noRotationOrReflection && this.transformMode != TransformMode.onlyTranslation;
    }

    public boolean inheritsScale() {
        return this.transformMode != TransformMode.noScale && this.transformMode != TransformMode.noScaleOrReflection && this.transformMode != TransformMode.onlyTranslation;
    }

    public boolean inheritsReflection() {
        return this.transformMode != TransformMode.noScaleOrReflection && this.transformMode != TransformMode.onlyTranslation;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }

    @Override
    public boolean isAnimated() {
        for (AnimationModel animation : this.skeleton.animations) {
            for (TimelineGroupModel timelineGroup : animation.timelineGroups) {
                if (timelineGroup.bone != this) continue;
                for (TimelineModel timelineModel : timelineGroup.timelines) {
                    if (timelineModel.timelineClass != RotateTimeline.class && timelineModel.timelineClass != TranslateTimeline.class && timelineModel.timelineClass != ScaleTimeline.class && timelineModel.timelineClass != ShearTimeline.class) continue;
                    return true;
                }
            }
        }
        int boneCount = this.skeleton.bones.size;
        for (int index = 0; index < boneCount; ++index) {
            BoneModel child = this.skeleton.bones.get(index);
            if (child.parent != this || !child.isAnimated()) continue;
            return true;
        }
        int slotCount = this.skeleton.slots.size;
        for (int index = 0; index < slotCount; ++index) {
            SlotModel slotModel = this.skeleton.slots.get(index);
            if (slotModel.bone != this || !slotModel.isAnimated()) continue;
            return true;
        }
        return false;
    }
}

