package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditSelectionBox;
import com.ownProject.rigflow.editor.mesh.PolygonEditToolbar;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.BoundingBoxEditSelectionBox;
import com.ownProject.rigflow.editor.tool.EdgeHitResult;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.mode.CancelableMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PolygonEditMode extends SelectionManager implements CancelableMode {
    public static PolygonEditToolbar polygonEditToolbar;
    public VertexAttachmentModel editedAttachment;
    public SelectionBox previousSelectionBox;
    public PolygonCreateSelectionBox createSelectionBox;
    public PolygonDeleteVertexSelectionBox deleteSelectionBox;
    public MeshEditSelectionBox newSelectionBox;
    private SelectionBox attachmentSelectionBox;
    private Array<VertexSelection> savedSelection = new Array<>();
    public int startRecordId;

    public PolygonEditMode(PolygonEditToolbar toolbar, VertexAttachmentModel attachment) {
        this.editedAttachment = attachment;
        this.vertexHitRadius = 16.0f;
        this.edgeHitRadius = 15.0f;
        this.poseSelectionBox = new PoseSelectionBox() {
            @Override
            public boolean tap(float x, float y, int count, int button) {
                if (this.selectHoveredVertices(false)) {
                    return true;
                }
                if (!EditorGlobals.isCtrlDown()) {
                    clear();
                }
                return false;
            }
        };
        this.poseSelectionBox.isVerticesOnly = true;
        this.createSelectionBox = new PolygonCreateSelectionBox();
        this.deleteSelectionBox = new PolygonDeleteVertexSelectionBox();
        if (attachment instanceof BoundingBoxAttachmentModel) {
            this.newSelectionBox = new BoundingBoxEditSelectionBox((BoundingBoxAttachmentModel)attachment);
            this.attachmentSelectionBox = new SelectionBox(TransformToolType.OTHER, BoundingBoxAttachmentModel.class);
        } else {
            this.newSelectionBox = new ClippingNewHullSelectionBox((ClippingAttachmentModel)attachment);
            this.attachmentSelectionBox = new SelectionBox(TransformToolType.OTHER, ClippingAttachmentModel.class);
        }
        EditorGlobals.viewport.vertexRenderer.vertexAttachmentModel = null;
        EditorGlobals.editor.selectionMgr.copyVertexSelection(this.savedSelection, attachment, false);
        polygonEditToolbar = toolbar;
        toolbar.polygonEditMode = this;
        toolbar.openDialog();
    }

    @Override
    public void activate() {
        UndoManager.beginGroup();
        this.startRecordId = UndoManager.getLatestRecordId();
        UndoManager.setUnlimitedHistory(false);
        UndoManager.record(DeferredAction.cancelModeAction);
        PolygonCreateSelectionBox initialSelectionBox = PolygonEditMode.polygonEditToolbar.deleteButton.isChecked() ? this.deleteSelectionBox : this.createSelectionBox;
        this.setSelectionBox(initialSelectionBox, false, true);
        this.selectOnly(this.editedAttachment);
        EditorGlobals.viewport.vertexRenderer.setAttachment(this.editedAttachment);
        this.restoreVertexSelection(this.savedSelection);
        initialSelectionBox.onSelectionCleared();
    }

    @Override
    public void cancel() {
        if (this.selectionBox == this.newSelectionBox || this.selectionBox == this.attachmentSelectionBox && this.previousSelectionBox == this.newSelectionBox) {
            this.newSelectionBox.finishHull();
        }
        this.editedAttachment.updateAttachment();
        EditorGlobals.editor.setMode(EditorGlobals.actions);
        if (this.editedAttachment.hullLength >= 6 && UndoManager.getLatestRecordId() > this.startRecordId) {
            UndoManager.combineSince(this.startRecordId);
            UndoManager.unrecord(DeferredAction.cancelModeAction);
        } else {
            UndoManager.rollbackTo(this.startRecordId);
        }
        if (this.editedAttachment.hullLength < 6) {
            boolean isOnlyAttachment = true;
            Array<AttachmentModel> attachments = this.editedAttachment.getActiveSkeleton().attachments;
            int attachmentCount = attachments.size;
            int index;
            for (index = 0; index < attachmentCount; ++index) {
                AttachmentModel attachment = attachments.get(index);
                if (attachment.slot == this.editedAttachment.slot && attachment != this.editedAttachment) {
                    isOnlyAttachment = false;
                    break;
                }
            }
            if (isOnlyAttachment) {
                this.editedAttachment.getActiveSkeleton().deleteSlot(this.editedAttachment.slot, true);
            }
            this.editedAttachment.getActiveSkeleton().deleteAttachment(this.editedAttachment, true, true);
            this.selected.clear(64);
            EditorGlobals.tree.rebuildAllTrees(true);
            EditorGlobals.actions.clearSelection();
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.dopesheet.dopesheet.refresh();
            EditorGlobals.editor.updateAllSkeletons();
        } else {
            OrderedSet<ItemTreeNode> selectedNodes = EditorGlobals.tree.uiSelection.items();
            if (selectedNodes.notEmpty()) {
                ItemTreeNode itemTreeNode = selectedNodes.first();
                if (itemTreeNode.getValue() == this.editedAttachment) {
                    EditorGlobals.editor.selectionMgr.selectOnly(this.editedAttachment);
                    EditorGlobals.tree.selectOnly();
                    EditorGlobals.editor.selectionMgr.restoreVertexSelection(this.savedSelection);
                    EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
                }
            }
        }
        this.editedAttachment = null;
        polygonEditToolbar.closeDialog();
        UndoManager.setUnlimitedHistory(true);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (EditorGlobals.isRightButton(button) && !this.selectionBox.isDragging) {
            if (this.selectionBox == this.deleteSelectionBox) {
                PolygonEditMode.polygonEditToolbar.createButton.toggle();
            } else {
                PolygonEditMode.polygonEditToolbar.deleteButton.toggle();
            }
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public void touchDown(float x, float y, int pointer, int button) {
        if (!(this.selectionBox.hoveredVertexAttachment != null || this.selectionBox.hoveredEdgeAttachment != null || this.selectionBox.isOverHandle() || this.selectionBox != this.createSelectionBox && this.selectionBox != this.deleteSelectionBox)) {
            this.previousSelectionBox = this.selectionBox;
            this.setSelectionBox(this.poseSelectionBox, true, true);
        }
        super.touchDown(x, y, pointer, button);
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (!EditorGlobals.isCtrlDown() && this.previousSelectionBox != null) {
            this.setSelectionBox(this.previousSelectionBox, true, true);
            this.previousSelectionBox = null;
        }
        return super.touchUp(screenX, screenY, pointer, button);
    }

    @Override
    public boolean keyDown(int keycode) {
        if (EditorGlobals.isCtrlKey(keycode) && this.selectionBox != this.poseSelectionBox) {
            this.previousSelectionBox = this.selectionBox;
            if (this.selectionBox == this.createSelectionBox || this.selectionBox == this.deleteSelectionBox) {
                this.setSelectionBox(this.poseSelectionBox, true, true);
            } else {
                this.setSelectionBox(this.attachmentSelectionBox, true, true);
            }
        }
        return super.keyDown(keycode);
    }

    @Override
    public boolean keyUp(int keycode) {
        if (EditorGlobals.isCtrlKey(keycode)) {
            if (this.previousSelectionBox != null) {
                this.setSelectionBox(this.previousSelectionBox, true, true);
                this.previousSelectionBox = null;
            } else {
                this.updateHover();
            }
        }
        return super.keyUp(keycode);
    }

    @Override
    public void updateHoverTarget(Vector2 position, float tolerance) {
        this.selectionBox.hoveredVertexAttachment = null;
        this.selectionBox.hoveredEdgeAttachment = null;
        if (this.selectionBox.isOverHandle()) {
            return;
        }
        VertexSelection transformState = this.pickVertex(position, tolerance);
        if (transformState != null) {
            this.selectionBox.hoveredVertexAttachment = transformState.vertexAttachmentModel;
            this.selectionBox.hoveredVertexIndex = transformState.vertexIndex;
        } else {
            EdgeHitResult edgeHitResult = this.pickEdge(position, tolerance);
            if (edgeHitResult != null) {
                this.selectionBox.hoveredEdgeAttachment = edgeHitResult.vertexAttachmentModel;
                this.selectionBox.hoveredEdgeIndex = edgeHitResult.edgeIndex;
                this.selectionBox.hoveredEdgeX = edgeHitResult.hitX;
                this.selectionBox.hoveredEdgeY = edgeHitResult.hitY;
            }
        }
    }

    @Override
    public String getTitle() {
        if (this.editedAttachment instanceof BoundingBoxAttachmentModel) {
            if (PolygonEditMode.polygonEditToolbar.createButton.isChecked()) {
                return EditorGlobals.localize("Edit Bounding Box:") + " " + EditorGlobals.localize("Create");
            }
            if (PolygonEditMode.polygonEditToolbar.deleteButton.isChecked()) {
                return EditorGlobals.localize("Edit Bounding Box:") + " " + EditorGlobals.localize("Delete");
            }
            if (PolygonEditMode.polygonEditToolbar.editButton.isChecked()) {
                return EditorGlobals.localize("Edit Bounding Box:") + " " + EditorGlobals.localize("New");
            }
            EditorGlobals.logError("Error getting edit bounding box text!");
            return EditorGlobals.localize("Edit Bounding Box:");
        }
        if (this.editedAttachment instanceof ClippingAttachmentModel) {
            if (PolygonEditMode.polygonEditToolbar.createButton.isChecked()) {
                return EditorGlobals.localize("Edit Clipping:") + " " + EditorGlobals.localize("Create");
            }
            if (PolygonEditMode.polygonEditToolbar.deleteButton.isChecked()) {
                return EditorGlobals.localize("Edit Clipping:") + " " + EditorGlobals.localize("Delete");
            }
            if (PolygonEditMode.polygonEditToolbar.editButton.isChecked()) {
                return EditorGlobals.localize("Edit Clipping:") + " " + EditorGlobals.localize("New");
            }
            EditorGlobals.logError("Error getting edit clipping text!");
            return EditorGlobals.localize("Edit Clipping");
        }
        EditorGlobals.logError("Error getting hull edit text!");
        return "Error";
    }
}

