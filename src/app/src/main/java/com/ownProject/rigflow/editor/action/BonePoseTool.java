package com.ownProject.rigflow.editor.action;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Array.ArrayIterator;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tool.BoneRotateTool;
import com.ownProject.rigflow.editor.tool.BoneTransformHelper;
import com.ownProject.rigflow.editor.tool.BoneTranslateTool;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BonePoseTool extends SelectionBox {
    private Vector2 targetPos = new Vector2();
    private Array<BoneModel> ikChain = new Array<>();
    private Array<BoneModel> savedSelection = new Array<>();
    private BoneModel hoveredSelectedBone;
    private BoneModel hoveredUnselectedBone;
    public BoneModel originHoveredBone;
    public boolean selectionCleared;
    private boolean shouldRestoreSelection;

    public BonePoseTool() {
        super(TransformToolType.OTHER, BoneModel.class);
    }

    @Override
    public void render() {
        if (this.originHoveredBone != null) {
            Vector2 origin = Editor.localToWorld(this.originHoveredBone, EditorGlobals.tempVec2(0.0f, 0.0f));
            float axisAngleX = EditorGlobals.editor.getAxisAngleX(this.originHoveredBone);
            float axisAngleY = EditorGlobals.editor.getAxisAngleY(this.originHoveredBone);
            EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(origin.x, origin.y, axisAngleX, axisAngleY, false, false);
        } else if (this.isDragging && this.activeTarget != null) {
            BoneModel bone = this.findChainEnd((BoneModel)this.activeTarget);
            EditorGlobals.viewport.toolHandleRenderer.drawPoseHandle(this.targetPos.x, this.targetPos.y, this.isDragging, bone.getWorldRotationX());
        } else if (this.hoveredSelectedBone != null) {
            BoneModel bone = this.findChainEnd(this.hoveredSelectedBone);
            Editor.localToWorld(bone, this.targetPos.set(bone.length, 0.0f));
            EditorGlobals.viewport.toolHandleRenderer.drawPoseHandle(this.targetPos.x, this.targetPos.y, this.isDragging, bone.getWorldRotationX());
        } else if (this.hoveredUnselectedBone != null) {
            Vector2 tip = Editor.localToWorld(this.hoveredUnselectedBone, EditorGlobals.tempVec2(this.hoveredUnselectedBone.length, 0.0f));
            EditorGlobals.viewport.toolHandleRenderer.drawPoseHandle(tip.x, tip.y, false, this.hoveredUnselectedBone.getWorldRotationX());
        } else if (this.hoveredTarget instanceof BoneModel) {
            BoneModel bone = (BoneModel)this.hoveredTarget;
            Vector2 tip = EditorGlobals.tempVec2A;
            BoneModel chainEnd = EditorGlobals.actions.selected.contains(bone) ? this.findChainEnd(bone) : bone;
            Editor.localToWorld(chainEnd, tip.set(bone.length, 0.0f));
            EditorGlobals.viewport.toolHandleRenderer.drawPoseHandle(tip.x, tip.y, false, chainEnd.getWorldRotationX());
        }
    }

    @Override
    public void touchDown(float x, float y, int button) {
        this.selectionCleared = false;
        if (this.hoveredSelectedBone == null && this.hoveredTarget == null) {
            if (!EditorGlobals.isCtrlDown() && EditorGlobals.editor.hasSelection()) {
                EditorGlobals.actions.clearSelection();
                this.selectionCleared = true;
            }
            EditorActionManager editorActionManager = EditorGlobals.actions;
            editorActionManager.setSelectionBox(editorActionManager.poseSelectionBox, true, true);
            EditorGlobals.actions.poseSelectionBox.touchDown(x, y, button);
            EditorGlobals.actions.poseSelectionBox.hoveredTarget = null;
            EditorGlobals.actions.poseSelectionBox.filterType = BoneModel.class;
            return;
        }
        this.dragImmediately = this.hoveredSelectedBone != null;
        super.touchDown(x, y, button);
    }

    @Override
    public void touchUp(int button) {
        super.touchUp(button);
        EditorGlobals.editor.selectionMgr.updateHover();
        this.selectionCleared = false;
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (this.hoveredSelectedBone != null) {
            return false;
        }
        if (count == 2) {
            EditorGlobals.editor.selectionMgr.clearSelection();
            return true;
        }
        if (this.hoveredTarget != null && EditorGlobals.editor.isSelected(this.hoveredTarget)) {
            if (EditorGlobals.isCtrlDown()) {
                EditorGlobals.editor.selectionMgr.toggleSelected(this.hoveredTarget);
            } else {
                EditorGlobals.editor.selectionMgr.selectOnly(this.hoveredTarget);
            }
            EditorGlobals.editor.selectionMgr.updateHover();
            EditorGlobals.tree.selectOnly(null);
            this.stopDragging();
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public boolean selectHoveredAndDrag(int screenX, int screenY) {
        if (this.hoveredTarget instanceof BoneModel && EditorGlobals.editor.isSelected(this.hoveredTarget) && !this.isOverHandle()) {
            this.activeTarget = (BoneModel)this.hoveredTarget;
            return false;
        }
        this.savedSelection.clear();
        for (Object item : EditorGlobals.actions.selected.orderedItems()) {
            this.savedSelection.add((BoneModel)item);
        }
        BoneModel savedOriginBone = this.originHoveredBone;
        this.originHoveredBone = null;
        boolean result = super.selectHoveredAndDrag(screenX, screenY);
        this.originHoveredBone = savedOriginBone;
        if (result) {
            this.shouldRestoreSelection = true;
        }
        return result;
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        BoneModel target = this.hoveredSelectedBone != null ? this.hoveredSelectedBone : (this.hoveredUnselectedBone != null ? this.hoveredUnselectedBone : (this.originHoveredBone != null ? this.originHoveredBone : (this.hoveredTarget instanceof BoneModel ? (BoneModel)this.hoveredTarget : this.findChainEnd())));
        this.activeTarget = target;
        Editor.localToWorld(target, this.targetPos.set(target.length, 0.0f));
        return true;
    }

    @Override
    public void onDragEnd() {
        BoneModel chainEnd = this.findChainEnd();
        Editor.localToWorld(chainEnd, this.targetPos.set(chainEnd.length, 0.0f));
        if (this.shouldRestoreSelection) {
            this.shouldRestoreSelection = false;
            EditorGlobals.actions.clearSelection();
            for (BoneModel selectedBone : this.savedSelection) {
                EditorGlobals.actions.selected.add(selectedBone);
            }
            EditorGlobals.actions.onSelectionChanged();
        }
        this.savedSelection.clear();
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        if (this.originHoveredBone != null) {
            BoneModel bone = this.originHoveredBone;
            Vector2 delta = EditorGlobals.setTempVec2A(worldPos).sub(this.dragStart);
            if (bone.parent != null) {
                Editor.worldToLocal(bone.parent, delta.add(bone.parent.getWorldX(), bone.parent.getWorldY()));
            }
            UndoManager.record(bone);
            bone.setActiveX(bone.getActiveX() + delta.x);
            bone.setActiveY(bone.getActiveY() + delta.y);
            BoneTransformHelper.compensateTranslation(bone, delta);
            BoneTranslateTool.adjustSelectedTranslateKeys(bone, delta);
        } else {
            this.targetPos.x += worldPos.x - this.dragStart.x;
            this.targetPos.y += worldPos.y - this.dragStart.y;
        }
        this.dragStart.set(worldPos);
    }

    @Override
    public void act(float delta) {
        if (this.activeTarget == null) {
            return;
        }
        super.act(delta);
        if (this.originHoveredBone != null) {
            return;
        }
        if (!this.isDragging) {
            return;
        }
        Gdx.graphics.requestRendering();
        BoneModel target = (BoneModel)this.activeTarget;
        BoneModel bone = this.findChainEnd(target);
        Array<BoneModel> chain = this.ikChain;
        chain.clear();
        while (bone != null) {
            if (bone.isFullyConstrained(false, true, false, false, false)) {
                if (chain.notEmpty()) break;
                bone = bone.parent;
                continue;
            }
            if (EditorGlobals.editor.isSelected(bone)) {
                chain.insert(0, bone);
            }
            bone = bone.parent;
        }
        if (chain.isEmpty()) {
            return;
        }
        for (int j = 0; j < 20; ++j) {
            float targetX = this.targetPos.x;
            float targetY = this.targetPos.y;
            Array<BoneModel> ikChain = this.ikChain;
            BoneModel tipBone = ikChain.peek();
            Vector2 tipWorld = Editor.localToWorld(tipBone, EditorGlobals.tempVec2(Math.max(tipBone.length, 0.01f), 0.0f));
            float tipX = tipWorld.x;
            float tipY = tipWorld.y;
            FloatArray angles = new FloatArray();
            float maxAngle = 0.0f;
            for (int k = ikChain.size - 1; k >= 0; --k) {
                BoneModel chainBone = ikChain.get(k);
                float tipDx = tipX - chainBone.getWorldX();
                float tipDy = tipY - chainBone.getWorldY();
                float tipDist = (float)Math.sqrt(tipDx * tipDx + tipDy * tipDy);
                float targetDx = targetX - chainBone.getWorldX();
                float targetDy = targetY - chainBone.getWorldY();
                float targetDist = (float)Math.sqrt(targetDx * targetDx + targetDy * targetDy);
                float cos = 1.0f;
                float sin = 0.0f;
                float distProduct = tipDist * targetDist;
                if (distProduct > 1.0E-4f) {
                    cos = (tipDx * targetDx + tipDy * targetDy) / distProduct;
                    cos = MathUtils.clamp(cos, -1.0f, 1.0f);
                    sin = (tipDx * targetDy - tipDy * targetDx) / distProduct;
                }
                tipX = chainBone.getWorldX() + cos * tipDx - sin * tipDy;
                tipY = chainBone.getWorldY() + sin * tipDx + cos * tipDy;
                float angle = (float)Math.acos(cos);
                if (sin < 0.0f) {
                    angle = -angle;
                }
                if (Math.abs(angle) > maxAngle) {
                    maxAngle = Math.abs(angle);
                }
                angles.add(angle);
            }
            if (maxAngle < 0.005f) break;
            float scaledAmount = EditorGlobals.isShiftDown() ? delta / 30.0f : (ikChain.size > 1 ? delta / 5.0f : delta / 2.0f);
            float angleScale = Math.min(scaledAmount / maxAngle, 1.0f) * MathUtils.radiansToDegrees;
            int lastIndex = ikChain.size - 1;
            for (int k = lastIndex; k >= 0; --k) {
                BoneModel rotateBone = ikChain.get(k);
                float rotation = angles.get(lastIndex - k) * angleScale;
                if (rotateBone.parent != null && Math.signum(rotateBone.getActiveScaleX() * rotateBone.getScaleXSign()) != Math.signum(rotateBone.getActiveScaleY() * rotateBone.getScaleYSign())) {
                    rotation = -rotation;
                }
                UndoManager.record(rotateBone);
                rotateBone.setActiveRotation(EditorGlobals.normalizeAngle(rotateBone.getActiveRotation() + rotation));
                BoneRotateTool.adjustSelectedRotateKeys(rotateBone, rotation);
            }
            this.updateBoneRecursive(chain.first());
        }
        SkeletonModel skeleton = target.skeleton;
        skeleton.updateRuntimeSkeleton(false, false);
        EditorGlobals.editor.updateSlotVisibility(skeleton, true);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    private void updateBoneRecursive(BoneModel bone) {
        bone.updateRuntimeBones();
        Array<BoneModel> bones = bone.skeleton.bones;
        int boneCount = bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel child = bones.get(j);
            if (child.parent != bone) continue;
            this.updateBoneRecursive(child);
        }
    }

    private BoneModel findChainEnd(BoneModel bone) {
        Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
        int selectedCount = EditorGlobals.actions.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            BoneModel selectedBone = (BoneModel)selectedItems[j];
            BoneModel parent = selectedBone.parent;
            while (parent != null) {
                if (bone == parent) {
                    bone = selectedBone;
                    j = 0;
                    break;
                }
                parent = parent.parent;
            }
        }
        return bone;
    }

    private BoneModel findChainEnd() {
        BoneModel bone = (BoneModel)this.activeTarget;
        ArrayIterator iterator = this.dragItems.iterator();
        while (iterator.hasNext()) {
            BoneModel selectedBone = (BoneModel)iterator.next();
            BoneModel parent = selectedBone.parent;
            while (parent != null) {
                if (bone == parent) {
                    bone = selectedBone;
                    iterator.reset();
                    break;
                }
                parent = parent.parent;
            }
        }
        return bone;
    }

    @Override
    public void mouseMoved(float x, float y) {
        Vector2 worldPos = EditorGlobals.editor.screenToWorld(x, y);
        this.onMouseMoved(worldPos, x == Integer.MAX_VALUE);
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        this.hoveredSelectedBone = null;
        this.hoveredUnselectedBone = null;
        this.originHoveredBone = null;
        BoneModel bone = EditorGlobals.editor.selectionMgr.pickBone(worldPos, EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale, SelectionHitPriority.boneOnlyNoSelection);
        if (bone != null) {
            if (EditorGlobals.actions.selected.contains(bone)) {
                this.hoveredSelectedBone = this.findChainEnd(bone);
            } else {
                this.hoveredUnselectedBone = bone;
            }
        }
        float hitRadius = 16.0f * EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom;
        if (this.activeTarget != null) {
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int i = 0; i < selectedCount; ++i) {
                BoneModel candidate = (BoneModel)selectedItems[i];
                Vector2 boneOrigin = Editor.localToWorld(candidate, EditorGlobals.tempVec2(0.0f, 0.0f));
                if (!(boneOrigin.dst(worldPos) < hitRadius)) continue;
                this.originHoveredBone = candidate;
                this.hoveredUnselectedBone = null;
                this.hoveredSelectedBone = null;
                return;
            }
        }
        if (this.hoveredSelectedBone != null) {
            return;
        }
        if (this.originHoveredBone == null) {
            float bestDist = Integer.MAX_VALUE;
            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int i = 0; i < skeletonCount; ++i) {
                SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.get(i);
                if (!skeleton.visible) continue;
                for (BoneModel boneItem : skeleton.bones) {
                    if (!boneItem.active || !boneItem.visible) continue;
                    Vector2 origin = Editor.localToWorld(boneItem, EditorGlobals.tempVec2(0.0f, 0.0f));
                    float dist = origin.dst(worldPos);
                    if (!(dist < hitRadius) || !(dist < bestDist)) continue;
                    bestDist = dist;
                    this.originHoveredBone = boneItem;
                    this.hoveredUnselectedBone = null;
                }
            }
        }
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.hoveredSelectedBone = null;
            this.originHoveredBone = null;
        }
        return this.hoveredSelectedBone != null || this.originHoveredBone != null;
    }
}

