package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneCreateTool extends SelectionBox {
    private BoneModel parentBone;
    public BoneModel createdBone;
    public final Array<AttachmentModel> pendingAttachments = new Array<>();
    private final Drawable drawCursor;

    public BoneCreateTool() {
        super(TransformToolType.OTHER, BoneModel.class);
        this.resetDragStartOnDrag = false;
        this.drawCursor = EditorGlobals.skin.getDrawable("cursor-createTool-draw");
    }

    @Override
    public void setActiveTarget(Object target) {
        BoneModel bone = (BoneModel)target;
        if (bone == null && this.parentBone == null) {
            this.pendingAttachments.clear();
        }
        super.setActiveTarget(bone);
    }

    @Override
    public void touchDown(float x, float y, int button) {
        if (EditorGlobals.editor.selectionMgr.selected.notEmpty()) {
            this.parentBone = (BoneModel)EditorGlobals.editor.selectionMgr.selected.orderedItems().peek();
        } else {
            this.parentBone = this.hoveredTarget == null && EditorGlobals.editor.project.skeletons.size == 1 ? EditorGlobals.editor.project.skeletons.first().bones.first() : null;
        }
        if (this.parentBone != null && !this.parentBone.skeleton.bones.contains(this.parentBone, true)) {
            this.parentBone = null;
        }
        this.createdBone = null;
        this.activeTarget = null;
        super.touchDown(x, y, button);
        this.activeTarget = this.parentBone;
        if (this.hoveredVertexAttachment != null) {
            float vertexX = this.hoveredVertexAttachment.worldVertices.get(this.hoveredVertexIndex);
            float vertexY = this.hoveredVertexAttachment.worldVertices.get(this.hoveredVertexIndex + 1);
            this.dragStart.set(vertexX, vertexY);
        }
    }

    @Override
    public void touchUp(int button) {
        if (this.createdBone != null) {
            this.reparentAttachments(this.createdBone);
        }
        this.createdBone = null;
        this.pendingAttachments.clear();
        super.touchUp(button);
        if (EditorGlobals.isShiftDown() && this.parentBone != null) {
            EditorGlobals.actions.selectOnly(this.parentBone);
            EditorGlobals.tree.selectOnly(null);
        }
        this.parentBone = null;
        this.createdBone = null;
    }

    private void reparentAttachments(BoneModel bone) {
        if (this.pendingAttachments.isEmpty()) {
            return;
        }
        bone.name = EditorGlobals.uniqueName(this.pendingAttachments.first().slot.name, bone.skeleton.bones, null);
        for (AttachmentModel attachment : this.pendingAttachments) {
            EditorGlobals.tree.treeHierarchyHelper.dropItem(null, attachment.slot, bone, false);
            EditorGlobals.tree.treeHierarchyHelper.finishDrop();
            SkeletonModel skeletonModel = bone.skeleton;
            EditorGlobals.tree.rebuildSkeletonTree(skeletonModel, true, true);
        }
        this.pendingAttachments.clear();
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (this.parentBone != null && this.hoveredTarget instanceof AttachmentModel) {
            if (!this.pendingAttachments.removeValue((AttachmentModel)this.hoveredTarget, true)) {
                this.pendingAttachments.add((AttachmentModel)this.hoveredTarget);
            }
            return false;
        }
        boolean isActivePass = EditorGlobals.isAltDown();
        if (isActivePass || this.hoveredTarget instanceof AttachmentModel) {
            this.hoveredTarget = null;
        }
        if (super.tap(x, y, count, button)) {
            return true;
        }
        if (this.parentBone == null) {
            return false;
        }
        if (isActivePass) {
            this.moveParentBone().length = 0.0f;
        } else {
            String iconName = this.parentBone.iconName;
            BoneModel bone = BoneCreateTool.createBone(this.parentBone, this.dragStart, true);
            bone.iconName = iconName;
            EditorGlobals.actions.selectOnly(bone);
            if (EditorGlobals.editor.hasSelection()) {
                EditorGlobals.tree.selectOnly(null);
            } else {
                EditorGlobals.tree.selectItem(bone, true);
            }
            this.reparentAttachments(bone);
        }
        return true;
    }

    private BoneModel moveParentBone() {
        SkeletonModel skeleton = this.parentBone.skeleton;
        UndoManager.beginAndRecord(this.parentBone);
        Vector2 delta = Editor.worldToLocal(this.parentBone.parent, EditorGlobals.setTempVec2A(this.dragStart));
        delta.sub(this.parentBone.setupX, this.parentBone.setupY);
        this.parentBone.setupX += delta.x;
        this.parentBone.setupY += delta.y;
        boolean savedCompensateAttachments = EditorGlobals.editor.compensateAttachments;
        EditorGlobals.editor.compensateAttachments = true;
        boolean wasBonesChecked = EditorGlobals.ui.mainToolbar.bonesButton.isChecked();
        boolean wasBonesDisabled = EditorGlobals.ui.mainToolbar.bonesButton.isDisabled();
        EditorGlobals.ui.mainToolbar.bonesButton.setChecked(true);
        EditorGlobals.ui.mainToolbar.bonesButton.setDisabled(false);
        BoneTransformHelper.compensateTranslation(this.parentBone, delta);
        EditorGlobals.editor.compensateAttachments = savedCompensateAttachments;
        EditorGlobals.ui.mainToolbar.bonesButton.setChecked(wasBonesChecked);
        EditorGlobals.ui.mainToolbar.bonesButton.setDisabled(wasBonesDisabled);
        skeleton.updateWorldTransform();
        EditorGlobals.editor.updateSlotVisibility(skeleton, true);
        EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        EditorGlobals.actions.selectOnly(this.parentBone);
        EditorGlobals.tree.selectOnly(null);
        return this.parentBone;
    }

    @Override
    public boolean selectHoveredAndDrag(int screenX, int screenY) {
        return false;
    }

    @Override
    public boolean onDragStart() {
        if (this.parentBone == null) {
            return false;
        }
        if (this.createdBone == null) {
            if (EditorGlobals.isAltDown()) {
                this.createdBone = this.moveParentBone();
            } else {
                this.createdBone = BoneCreateTool.createBone(this.parentBone, this.dragStart, true);
                EditorGlobals.actions.selectOnly(this.createdBone);
                EditorGlobals.tree.selectOnly(null);
            }
        }
        return true;
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        if (this.createdBone == null) {
            return;
        }
        Vector2 localPos = Editor.worldToLocal(this.createdBone.parent, EditorGlobals.setTempVec2B(worldPos)).sub(this.createdBone.setupX, this.createdBone.setupY);
        float angle = (float)Math.atan2(localPos.y, localPos.x) * MathUtils.radiansToDegrees;
        float angleDelta = angle - this.createdBone.setupRotation;
        this.createdBone.setupRotation = angle;
        this.createdBone.length = localPos.len();
        this.createdBone.updateRuntimeBones();
        boolean savedCompensateAttachments = EditorGlobals.editor.compensateAttachments;
        EditorGlobals.editor.compensateAttachments = true;
        boolean wasBonesChecked = EditorGlobals.ui.mainToolbar.bonesButton.isChecked();
        boolean wasBonesDisabled = EditorGlobals.ui.mainToolbar.bonesButton.isDisabled();
        EditorGlobals.ui.mainToolbar.bonesButton.setChecked(true);
        EditorGlobals.ui.mainToolbar.bonesButton.setDisabled(false);
        BoneTransformHelper.compensateRotation(this.createdBone, angleDelta);
        EditorGlobals.editor.compensateAttachments = savedCompensateAttachments;
        EditorGlobals.ui.mainToolbar.bonesButton.setChecked(wasBonesChecked);
        EditorGlobals.ui.mainToolbar.bonesButton.setDisabled(wasBonesDisabled);
        EditorGlobals.tree.syncSelectionState();
    }

    @Override
    public void onDragEnd() {
        this.createdBone = null;
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        VertexSelection transformState = EditorGlobals.editor.selectionMgr.pickVertexIn(worldPos, EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale, this.pendingAttachments);
        if (transformState != null) {
            this.hoveredVertexIndex = transformState.vertexIndex;
            this.hoveredVertexAttachment = transformState.vertexAttachmentModel;
        } else {
            this.hoveredVertexAttachment = null;
        }
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.cursor = this.drawCursor;
    }

    public static BoneModel createBone(BoneModel parentModel, Vector2 worldPos, boolean rebuildTree) {
        String baseName = parentModel.name.equals("root") ? "bone" : parentModel.name;
        UndoManager.beginGroup();
        BoneModel bone = new BoneModel();
        bone.skeleton = parentModel.skeleton;
        bone.name = EditorGlobals.uniqueName(baseName, parentModel.skeleton.bones, null);
        bone.parent = parentModel;
        bone.color.set(parentModel.color);
        bone.transformMode = TransformMode.normal;
        for (SkinModel skin : parentModel.skins) {
            skin.addBone(bone);
        }
        Vector2 localPos = Editor.worldToLocal(bone.parent, EditorGlobals.setTempVec2A(worldPos));
        bone.setupX = localPos.x;
        bone.setupY = localPos.y;
        UndoManager.record(bone.skeleton.bones);
        bone.skeleton.addBone(bone);
        bone.skeleton.updateWorldTransform();
        SkeletonModel skeleton = bone.skeleton;
        EditorGlobals.editor.updateSlotVisibility(skeleton, true);
        if (rebuildTree) {
            skeleton = bone.skeleton;
            EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        }
        return bone;
    }
}

