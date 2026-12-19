package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneRotateTool extends SelectionBox {
    private float startRotation;

    public BoneRotateTool() {
        super(TransformToolType.ROTATE, BoneModel.class);
    }

    @Override
    public void render() {
        BoneModel boneModel = (BoneModel)this.activeTarget;
        float rotation = boneModel.getWorldRotationX();
        EditorGlobals.viewport.toolHandleRenderer.drawRotateHandle(boneModel.getWorldX(), boneModel.getWorldY(), rotation, null);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        this.startRotation = ((BoneModel)this.activeTarget).getActiveRotation();
        return true;
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        BoneModel boneModel = (BoneModel)this.activeTarget;
        if (boneModel.isFullyConstrained(false, true, false, false, false)) {
            return;
        }
        Vector2 startPos = EditorGlobals.setTempVec2A(this.dragStart);
        Vector2 currentPos = EditorGlobals.setTempVec2B(worldPos);
        float startAngle = (float)Math.atan2(startPos.y - boneModel.getWorldY(), startPos.x - boneModel.getWorldX()) * MathUtils.radiansToDegrees;
        float currentAngle = (float)Math.atan2(currentPos.y - boneModel.getWorldY(), currentPos.x - boneModel.getWorldX()) * MathUtils.radiansToDegrees;
        if (boneModel.transformMode != TransformMode.noRotationOrReflection && boneModel.parent != null && boneModel.parent.getReflectionSign() < 0.0f) {
            currentAngle = -currentAngle;
            startAngle = -startAngle;
        }
        float rotationDelta = this.startRotation + currentAngle - startAngle - boneModel.getActiveRotation();
        if (EditorGlobals.isShiftDown()) {
            rotationDelta -= (currentAngle - startAngle) % 15.0f;
        }
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            if (bone.isFullyConstrained(false, true, false, false, false)) continue;
            UndoManager.record(bone);
            bone.setActiveRotation(EditorGlobals.normalizeAngle(bone.getActiveRotation() + rotationDelta));
            bone.updateRuntimeBones();
            BoneTransformHelper.compensateRotation(bone, rotationDelta);
            BoneRotateTool.adjustSelectedRotateKeys(bone, rotationDelta);
        }
        boneModel.skeleton.updateRuntimeSkeleton(false, false);
        SkeletonModel skeleton = boneModel.skeleton;
        EditorGlobals.editor.updateSlotVisibility(skeleton, true);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        float angle = x != 0.0f ? -x : y;
        Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
        for (int index = 0; index < EditorGlobals.editor.selectionMgr.selected.size; ++index) {
            BoneModel bone = (BoneModel)selectedItems[index];
            UndoManager.record(bone);
            bone.setActiveRotation(EditorGlobals.normalizeAngle(bone.getActiveRotation() + angle));
            bone.updateRuntimeBones();
            BoneTransformHelper.compensateRotation(bone, angle);
            BoneRotateTool.adjustSelectedRotateKeys(bone, angle);
        }
        AnimationKeyStateManager.scheduleAutoKey(false);
        EditorGlobals.ui.updateToolbar();
        return true;
    }

    public static void adjustSelectedRotateKeys(BoneModel bone, float rotationDelta) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked()) {
            return;
        }
        OrderedSetIterator<AnimationKey> keyIterator = EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys.iterator();
        while (keyIterator.hasNext()) {
            AnimationKey animationKey = keyIterator.next();
            if (animationKey.timeline.timelineGroup.bone != bone || animationKey.timeline.timelineClass != RotateTimeline.class) continue;
            UndoManager.record(animationKey);
            animationKey.setAngle(EditorGlobals.normalizeAngle(bone.setupRotation + animationKey.getAngle() + rotationDelta) - bone.setupRotation);
            EditorUi.adjustFlashTime = 0.1f;
        }
    }
}

