package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneScaleTool extends SelectionBox {
    private boolean isXAxisActive;
    private boolean isYAxisActive;
    private FloatArray initialScaleX = new FloatArray();
    private FloatArray initialScaleY = new FloatArray();
    private float axisXRotation;
    private float axisYRotation;

    public BoneScaleTool() {
        super(TransformToolType.SCALE, BoneModel.class);
    }

    @Override
    public void render() {
        BoneModel bone = (BoneModel)this.activeTarget;
        float scaleRatioX = 1.0f;
        if (this.isDragging) {
            scaleRatioX = 1.0f + (Math.abs(bone.getActiveScaleX()) - Math.abs(this.initialScaleX.first())) / this.initialScaleX.first() * Math.signum(this.initialScaleX.first());
        }
        float scaleRatioY = 1.0f;
        if (this.isDragging) {
            scaleRatioY = 1.0f + (Math.abs(bone.getActiveScaleY()) - Math.abs(this.initialScaleY.first())) / this.initialScaleY.first() * Math.signum(this.initialScaleY.first());
        }
        float axisAngleX = EditorGlobals.editor.getAxisAngleX(bone, AxisSpace.local);
        float axisAngleY = EditorGlobals.editor.getAxisAngleY(bone, AxisSpace.local);
        EditorGlobals.viewport.toolHandleRenderer.drawScaleHandles(bone.getWorldX(), bone.getWorldY(), scaleRatioX, scaleRatioY, axisAngleX, axisAngleY, this.isXAxisActive, this.isYAxisActive, null);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        this.initialScaleX.size = 0;
        this.initialScaleY.size = 0;
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            this.initialScaleX.add(bone.getActiveScaleX());
            this.initialScaleY.add(bone.getActiveScaleY());
        }
        BoneModel boneModel = (BoneModel)this.activeTarget;
        this.axisXRotation = -boneModel.getWorldRotationX() + (boneModel.getScaleXSign() < 0.0f ? 180 : 0);
        this.axisYRotation = -boneModel.computeWorldRotationY() + (boneModel.getScaleYSign() < 0.0f ? 180 : 0) + 90.0f;
        return true;
    }

    @Override
    public void onDragEnd() {
        int index = 0;
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            float startScaleX = this.initialScaleX.get(index);
            float startScaleY = this.initialScaleY.get(index++);
            UndoManager.record(bone);
            if (!EditorGlobals.editor.animateMode || bone.setupScaleX != 0.0f) {
                startScaleX = Math.signum(startScaleX);
                if (bone.getActiveScaleX() != 0.0f && Math.abs(bone.getActiveScaleX()) <= 0.01f) {
                    bone.setActiveScaleX(0.01f * (startScaleX == 0.0f ? 1.0f : startScaleX));
                }
            }
            if (EditorGlobals.editor.animateMode && bone.setupScaleY == 0.0f) continue;
            startScaleX = Math.signum(startScaleY);
            if (bone.getActiveScaleY() == 0.0f || !(Math.abs(bone.getActiveScaleY()) <= 0.01f)) continue;
            bone.setActiveScaleY(0.01f * (startScaleX == 0.0f ? 1.0f : startScaleX));
        }
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        Vector2 rotatedCurrent = EditorGlobals.setTempVec2A(worldPos);
        Vector2 rotatedStart = EditorGlobals.setTempVec2B(this.dragStart);
        EditorGlobals.rotateVector(rotatedCurrent, this.axisXRotation);
        EditorGlobals.rotateVector(rotatedStart, this.axisXRotation);
        float rawDeltaX = (rotatedCurrent.x - rotatedStart.x) * 0.01f;
        rotatedCurrent.set(worldPos);
        rotatedStart.set(this.dragStart);
        EditorGlobals.rotateVector(rotatedCurrent, this.axisYRotation);
        EditorGlobals.rotateVector(rotatedStart, this.axisYRotation);
        float rawDeltaY = (rotatedCurrent.y - rotatedStart.y) * 0.01f;
        int index = 0;
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            float startScaleX = this.initialScaleX.get(index);
            float startScaleY = this.initialScaleY.get(index++);
            float deltaScaleX = rawDeltaX;
            float deltaScaleY = rawDeltaY;
            if (bone.parent != null) {
                if (bone.parent.getScaleXSign() < 0.0f) {
                    deltaScaleX = -deltaScaleX;
                }
                if (bone.parent.getScaleYSign() < 0.0f) {
                    deltaScaleY = -deltaScaleY;
                }
            }
            if (startScaleY < 0.0f) {
                deltaScaleY = -deltaScaleY;
            }
            if (startScaleX < 0.0f) {
                deltaScaleX = -deltaScaleX;
            }
            if (this.isYAxisActive) {
                deltaScaleX = 0.0f;
            } else if (this.isXAxisActive) {
                deltaScaleY = 0.0f;
            } else {
                Vector2 deltaVec = EditorGlobals.tempVec2(deltaScaleX, deltaScaleY);
                float uniformDelta = deltaVec.len();
                float angle = deltaVec.angleDeg();
                if (angle > 90.0f && angle <= 180.0f) {
                    uniformDelta += -2.0f * uniformDelta * ((angle - 90.0f) / 90.0f);
                } else if (angle > 180.0f && angle <= 270.0f) {
                    uniformDelta = -uniformDelta;
                } else if (angle > 270.0f && angle <= 360.0f) {
                    uniformDelta += -2.0f * uniformDelta * (1.0f - (angle - 270.0f) / 90.0f);
                }
                deltaScaleX = uniformDelta;
                deltaScaleY = uniformDelta;
            }
            if (bone.isFullyConstrained(true, false, false, false, false)) continue;
            if (EditorGlobals.editor.animateMode) {
                if (bone.setupScaleX == 0.0f) {
                    deltaScaleX = 0.0f;
                }
                if (bone.setupScaleY == 0.0f) {
                    deltaScaleY = 0.0f;
                }
            }
            UndoManager.record(bone);
            float prevScaleX = bone.getActiveScaleX();
            float prevScaleY = bone.getActiveScaleY();
            if (deltaScaleX != 0.0f) {
                bone.setActiveScaleX((deltaScaleX + 1.0f) * startScaleX);
            }
            if (deltaScaleY != 0.0f) {
                bone.setActiveScaleY((deltaScaleY + 1.0f) * startScaleY);
            }
            BoneTransformHelper.compensateScale(bone, prevScaleX, prevScaleY);
            BoneScaleTool.adjustSelectedScaleKeys(bone, bone.getActiveScaleX() - prevScaleX, bone.getActiveScaleY() - prevScaleY);
        }
        SkeletonModel skeletonModel = ((BoneModel)this.activeTarget).skeleton;
        skeletonModel.updateRuntimeSkeleton(false, false);
        EditorGlobals.editor.updateSlotVisibility(skeletonModel, true);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        BoneModel bone = (BoneModel)this.activeTarget;
        float axisAngleX = EditorGlobals.editor.getAxisAngleX(bone, AxisSpace.local);
        float axisAngleY = EditorGlobals.editor.getAxisAngleY(bone, AxisSpace.local);
        float pixelScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(worldPos.x, worldPos.y, bone.getWorldX(), bone.getWorldY(), axisAngleX, axisAngleY, pixelScale);
        this.isXAxisActive = hit == AxisHandleHelper.Axis.X;
        this.isYAxisActive = hit == AxisHandleHelper.Axis.Y;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
        }
        return this.isXAxisActive || this.isYAxisActive;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXAxisActive = y == 0.0f;
        this.isYAxisActive = x == 0.0f;
        Vector2 nudgeOffset = EditorGlobals.tempVec2(-x * 10.0f, -y * 10.0f);
        this.dragStart.set(((BoneModel)this.activeTarget).getWorldX(), ((BoneModel)this.activeTarget).getWorldY());
        this.captureDragItems();
        this.onDragStart();
        this.onDrag(new Vector2().set(this.dragStart).add(nudgeOffset));
        this.onDragEnd();
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        EditorGlobals.ui.updateToolbar();
        return true;
    }

    public static void adjustSelectedScaleKeys(BoneModel bone, float deltaScaleX, float deltaScaleY) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked()) {
            return;
        }
        OrderedSetIterator<AnimationKey> keyIterator = EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys.iterator();
        while (keyIterator.hasNext()) {
            AnimationKey animationKey = keyIterator.next();
            if (animationKey.timeline.timelineGroup.bone != bone || animationKey.timeline.timelineClass != ScaleTimeline.class) continue;
            UndoManager.record(animationKey);
            animationKey.setValueX(animationKey.getValueX() + deltaScaleX);
            animationKey.setValueY(animationKey.getValueY() + deltaScaleY);
            EditorUi.adjustFlashTime = 0.1f;
        }
    }
}

