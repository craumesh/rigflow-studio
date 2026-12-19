package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneTranslateTool extends SelectionBox {
    private static final Vector2 tempOffset = new Vector2();
    private boolean isAxisXHovered;
    private boolean isAxisYHovered;
    private float startX;
    private float startY;
    private Array<BoneModel> topLevelBones = new Array<>();
    private Matrix3 worldMatrix = new Matrix3();
    private Matrix3 parentWorldMatrix = new Matrix3();

    public BoneTranslateTool() {
        super(TransformToolType.TRANSLATE, BoneModel.class);
    }

    @Override
    public void render() {
        BoneModel bone = (BoneModel)this.activeTarget;
        float angleX = EditorGlobals.editor.getAxisAngleX(bone);
        float angleY = EditorGlobals.editor.getAxisAngleY(bone);
        EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(bone.getWorldX(), bone.getWorldY(), angleX, angleY, this.isAxisXHovered, this.isAxisYHovered);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        BoneModel boneModel = (BoneModel)this.activeTarget;
        this.startX = boneModel.getActiveX();
        this.startY = boneModel.getActiveY();
        this.topLevelBones.clear();
        boneLoop: for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            int topLevelCount = this.topLevelBones.size;
            for (int j = 0; j < topLevelCount; ++j) {
                BoneModel topLevelBone = this.topLevelBones.get(j);
                if (topLevelBone.isAncestorOf(bone)) continue boneLoop;
                if (!bone.isAncestorOf(topLevelBone)) continue;
                this.topLevelBones.set(j, bone);
                continue boneLoop;
            }
            this.topLevelBones.add(bone);
        }
        this.worldMatrix.set(boneModel.getWorldMatrix());
        if (boneModel.parent != null) {
            this.parentWorldMatrix.set(boneModel.parent.getWorldMatrix());
        }
        return true;
    }

    @Override
    public void onDrag(Vector2 cursor) {
        BoneModel boneModel = (BoneModel)this.activeTarget;
        if (boneModel.isFullyConstrained(false, false, true, false, false)) {
            return;
        }
        DrawOrderModel parentBone = boneModel.parent;
        Vector2 offset = null;
        if (EditorGlobals.prefs.axisType == AxisSpace.local) {
            cursor = Editor.inverseTransformPoint(this.worldMatrix, EditorGlobals.setTempVec2A(cursor));
            offset = Editor.inverseTransformPoint(this.worldMatrix, EditorGlobals.setTempVec2B(this.dragStart));
            if (this.isAxisYHovered) {
                cursor.x = 0.0f;
                offset.x = 0.0f;
            }
            if (this.isAxisXHovered) {
                cursor.y = 0.0f;
                offset.y = 0.0f;
            }
            Editor.transformPoint(this.worldMatrix, cursor);
            Editor.transformPoint(this.worldMatrix, offset);
            if (parentBone != null) {
                Editor.inverseTransformPoint(this.parentWorldMatrix, cursor);
                Editor.inverseTransformPoint(this.parentWorldMatrix, offset);
            }
            offset = cursor.sub(offset);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            if (this.isAxisYHovered) {
                cursor.x = 0.0f;
                this.dragStart.x = 0.0f;
            }
            if (this.isAxisXHovered) {
                cursor.y = 0.0f;
                this.dragStart.y = 0.0f;
            }
            cursor = EditorGlobals.setTempVec2A(cursor);
            offset = EditorGlobals.setTempVec2B(this.dragStart);
            if (parentBone != null) {
                Editor.inverseTransformPoint(this.parentWorldMatrix, cursor);
                Editor.inverseTransformPoint(this.parentWorldMatrix, offset);
            }
            offset = cursor.sub(offset);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.parent) {
            cursor = EditorGlobals.setTempVec2A(cursor);
            offset = EditorGlobals.setTempVec2B(this.dragStart);
            if (parentBone != null) {
                Editor.inverseTransformPoint(this.parentWorldMatrix, cursor);
                Editor.inverseTransformPoint(this.parentWorldMatrix, offset);
            }
            offset = cursor.sub(offset);
            if (this.isAxisYHovered) {
                offset.x = 0.0f;
            }
            if (this.isAxisXHovered) {
                offset.y = 0.0f;
            }
        }
        float deltaX = this.startX - boneModel.getActiveX() + offset.x;
        float deltaY = this.startY - boneModel.getActiveY() + offset.y;
        for (BoneModel bone : this.topLevelBones) {
            if (bone.isFullyConstrained(false, false, true, false, false)) continue;
            Vector2 boneOffset = tempOffset.set(deltaX, deltaY);
            if (bone != this.activeTarget) {
                BoneModel boneParent = bone.parent;
                if (EditorGlobals.prefs.axisType == AxisSpace.world && parentBone != null) {
                    boneOffset = Editor.transformPoint(this.parentWorldMatrix, boneOffset).sub(((BoneModel)parentBone).getWorldX(), ((BoneModel)parentBone).getWorldY());
                    if (boneParent != null) {
                        Editor.worldToLocal(boneParent, boneOffset.add(boneParent.getWorldX(), boneParent.getWorldY()));
                    }
                } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                    EditorGlobals.rotateVector(boneOffset, -boneModel.getActiveRotation());
                    boneOffset.scl(1.0f / boneModel.getActiveScaleX(), 1.0f / boneModel.getActiveScaleY());
                    boneOffset.scl(bone.getActiveScaleX(), bone.getActiveScaleY());
                    EditorGlobals.rotateVector(boneOffset, bone.getActiveRotation());
                }
            }
            UndoManager.record(bone);
            bone.setActiveX(bone.getActiveX() + boneOffset.x);
            bone.setActiveY(bone.getActiveY() + boneOffset.y);
            BoneTransformHelper.compensateTranslation(bone, boneOffset);
            BoneTranslateTool.adjustSelectedTranslateKeys(bone, boneOffset);
        }
        boneModel.skeleton.updateRuntimeSkeleton(false, false);
        parentBone = boneModel.skeleton;
        EditorGlobals.editor.updateSlotVisibility((SkeletonModel)parentBone, true);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    @Override
    public void onMouseMoved(Vector2 cursor, boolean isOffscreen) {
        BoneModel bone = (BoneModel)this.activeTarget;
        float angleX = EditorGlobals.editor.getAxisAngleX(bone);
        float angleY = EditorGlobals.editor.getAxisAngleY(bone);
        float zoomScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(cursor.x, cursor.y, bone.getWorldX(), bone.getWorldY(), angleX, angleY, zoomScale);
        this.isAxisXHovered = hit == AxisHandleHelper.Axis.X;
        this.isAxisYHovered = hit == AxisHandleHelper.Axis.Y;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isAxisXHovered = false;
        this.isAxisYHovered = false;
        Vector2 nudgeOffset = EditorGlobals.tempVec2(x, y);
        BoneModel boneModel = (BoneModel)this.activeTarget;
        if (EditorGlobals.prefs.axisType == AxisSpace.local) {
            EditorGlobals.rotateVector(nudgeOffset, boneModel.getWorldRotationX());
        } else if (EditorGlobals.prefs.axisType == AxisSpace.parent && boneModel.parent != null) {
            EditorGlobals.rotateVector(nudgeOffset, boneModel.parent.getWorldRotationX());
        }
        this.dragStart.set(boneModel.getWorldX(), boneModel.getWorldY());
        this.captureDragItems();
        this.onDragStart();
        this.onDrag(new Vector2().set(this.dragStart).add(nudgeOffset));
        AnimationKeyStateManager.scheduleAutoKey(false);
        EditorGlobals.ui.updateToolbar();
        return true;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isAxisXHovered = false;
            this.isAxisYHovered = false;
        }
        return this.isAxisXHovered || this.isAxisYHovered;
    }

    public static void adjustSelectedTranslateKeys(BoneModel bone, Vector2 offset) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked()) {
            return;
        }
        OrderedSetIterator<AnimationKey> orderedSetIterator = EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys.iterator();
        while (orderedSetIterator.hasNext()) {
            AnimationKey animationKey = orderedSetIterator.next();
            if (animationKey.timeline.timelineGroup.bone != bone || animationKey.timeline.timelineClass != TranslateTimeline.class) continue;
            UndoManager.record(animationKey);
            animationKey.setValueX(animationKey.getValueX() + offset.x);
            animationKey.setValueY(animationKey.getValueY() + offset.y);
            EditorUi.adjustFlashTime = 0.1f;
        }
    }
}

