package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.EdgeHitResult;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.TranslateSelectionBox;
import com.ownProject.rigflow.editor.tool.mode.CancelableMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshEditMode extends SelectionManager implements CancelableMode {
    public static MeshEditDialog meshEditDialog;
    public MeshAttachmentModel meshAttachmentModel;
    private int undoMark;
    public SelectionBox savedSelectionBox;
    public MeshCreateSelectionBox createSelectionBox;
    public MeshDeleteSelectionBox deleteSelectionBox;
    public TranslateSelectionBox translateSelectionBox;
    public MeshNewHullSelectionBox newHullSelectionBox;
    public SelectionBox attachmentSelectionBox;
    private Array<VertexSelection> previousSelection = new Array<>();

    public MeshEditMode(MeshAttachmentModel mesh) {
        this.meshAttachmentModel = mesh;
        this.vertexHitRadius = 16.0f;
        this.edgeHitRadius = (int)15.0f;
        this.poseSelectionBox = new PoseSelectionBox() {
            @Override
            public boolean tap(float x, float y, int clickCount, int button) {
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
        this.createSelectionBox = new MeshCreateSelectionBox(mesh);
        this.deleteSelectionBox = new MeshDeleteSelectionBox(mesh);
        this.translateSelectionBox = new TranslateSelectionBox(mesh);
        this.newHullSelectionBox = new MeshNewHullSelectionBox(mesh);
        this.attachmentSelectionBox = new SelectionBox(TransformToolType.OTHER, MeshAttachmentModel.class);
        EditorGlobals.viewport.meshUvRenderer.vertexAttachmentModel = null;
        EditorGlobals.editor.selectionMgr.copyVertexSelection(this.previousSelection, mesh, false);
        MeshEditMode.meshEditDialog.meshEditMode = this;
        MeshEditMode.meshEditDialog.meshAttachmentModel = mesh;
        meshEditDialog.openDialog();
    }

    @Override
    public void activate() {
        TransformSelectionBox initialBox = MeshEditMode.meshEditDialog.meshEditToolbar.createButton.isChecked() ? this.createSelectionBox : (MeshEditMode.meshEditDialog.meshEditToolbar.deleteButton.isChecked() ? this.deleteSelectionBox : this.translateSelectionBox);
        this.setSelectionBox(initialBox, false, true);
        this.selectOnly(this.meshAttachmentModel);
        UndoManager.beginGroup();
        this.undoMark = UndoManager.getLatestRecordId();
        UndoManager.setUnlimitedHistory(false);
        UndoManager.record(DeferredAction.cancelModeAction);
        EditorGlobals.viewport.meshUvRenderer.setAttachment(null);
        EditorGlobals.viewport.meshUvRenderer.setAttachment(this.meshAttachmentModel);
        this.restoreVertexSelection(this.previousSelection);
        initialBox.onSelectionCleared();
    }

    @Override
    public void cancel() {
        if (this.selectionBox == this.newHullSelectionBox) {
            this.newHullSelectionBox.finishHull();
        }
        if (this.meshAttachmentModel.hullLength >= 6 && UndoManager.getLatestRecordId() > this.undoMark) {
            UndoManager.combineSince(this.undoMark);
            UndoManager.unrecord(DeferredAction.cancelModeAction);
        } else {
            UndoManager.rollbackTo(this.undoMark);
        }
        this.meshAttachmentModel.updateAttachment();
        EditorGlobals.editor.setMode(EditorGlobals.actions);
        OrderedSet<ItemTreeNode> selectedNodes = EditorGlobals.tree.uiSelection.items();
        if (selectedNodes.notEmpty()) {
            ItemTreeNode itemTreeNode = selectedNodes.first();
            if (itemTreeNode.getValue() == this.meshAttachmentModel) {
                EditorGlobals.editor.selectionMgr.selectOnly(this.meshAttachmentModel);
                EditorGlobals.tree.selectOnly(null);
                EditorGlobals.editor.selectionMgr.restoreVertexSelection(this.previousSelection);
                EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
            }
        }
        this.meshAttachmentModel = null;
        meshEditDialog.closeDialog();
        UndoManager.setUnlimitedHistory(true);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (EditorGlobals.isRightButton(button) && !this.selectionBox.isDragging) {
            if (this.selectionBox == this.translateSelectionBox) {
                MeshEditMode.meshEditDialog.meshEditToolbar.createButton.toggle();
            } else if (this.selectionBox == this.createSelectionBox) {
                MeshEditMode.meshEditDialog.meshEditToolbar.deleteButton.toggle();
            } else if (this.selectionBox == this.deleteSelectionBox) {
                MeshEditMode.meshEditDialog.meshEditToolbar.modifyButton.toggle();
            }
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public void touchDown(float x, float y, int pointer, int button) {
        if (this.selectionBox.hoveredVertexAttachment == null && this.selectionBox.hoveredEdgeAttachment == null && !this.selectionBox.isOverHandle()
                && (this.selectionBox == this.translateSelectionBox && !this.selectedVertices.notEmpty() || this.selectionBox == this.deleteSelectionBox)) {
            this.savedSelectionBox = this.selectionBox;
            this.setSelectionBox(this.poseSelectionBox, true, true);
        }
        super.touchDown(x, y, pointer, button);
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (!EditorGlobals.isCtrlDown() && this.savedSelectionBox != null) {
            this.setSelectionBox(this.savedSelectionBox, true, true);
            this.savedSelectionBox = null;
        }
        return super.touchUp(screenX, screenY, pointer, button);
    }

    @Override
    public boolean keyDown(int keycode) {
        if (EditorGlobals.isCtrlKey(keycode) && this.selectionBox != this.poseSelectionBox) {
            this.savedSelectionBox = this.selectionBox;
            if (this.selectionBox == this.translateSelectionBox || this.selectionBox == this.deleteSelectionBox) {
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
            if (this.savedSelectionBox != null) {
                this.setSelectionBox(this.savedSelectionBox, true, true);
                this.savedSelectionBox = null;
            } else {
                this.updateHover();
            }
        }
        return super.keyUp(keycode);
    }

    public SelectionBox takeActiveSelectionBox() {
        SelectionBox activeBox = this.savedSelectionBox != null ? this.savedSelectionBox : this.selectionBox;
        this.savedSelectionBox = null;
        return activeBox;
    }

    public void restoreSelectionBox(SelectionBox box) {
        this.savedSelectionBox = null;
        if (box == this.deleteSelectionBox) {
            MeshEditMode.meshEditDialog.meshEditToolbar.deleteButton.setChecked(true);
        } else if (box == this.createSelectionBox) {
            MeshEditMode.meshEditDialog.meshEditToolbar.createButton.setChecked(true);
        } else {
            box = this.translateSelectionBox;
            MeshEditMode.meshEditDialog.meshEditToolbar.modifyButton.setChecked(true);
        }
        this.setSelectionBox(box, true, true);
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
        if (MeshEditMode.meshEditDialog.currentPanel == MeshEditMode.meshEditDialog.meshTracePanel) {
            return EditorGlobals.localize("Edit Mesh:") + " " + EditorGlobals.localize("Trace");
        }
        if (MeshEditMode.meshEditDialog.meshEditToolbar.createButton.isChecked()) {
            return EditorGlobals.localize("Edit Mesh:") + " " + EditorGlobals.localize("Create");
        }
        if (MeshEditMode.meshEditDialog.meshEditToolbar.deleteButton.isChecked()) {
            return EditorGlobals.localize("Edit Mesh:") + " " + EditorGlobals.localize("Delete");
        }
        if (MeshEditMode.meshEditDialog.meshEditToolbar.modifyButton.isChecked()) {
            return EditorGlobals.localize("Edit Mesh:") + " " + EditorGlobals.localize("Modify");
        }
        if (MeshEditMode.meshEditDialog.meshEditToolbar.editMeshNewButton.isChecked()) {
            return EditorGlobals.localize("Edit Mesh:") + " " + EditorGlobals.localize("New");
        }
        EditorGlobals.logError("Error getting edit mesh text!");
        return EditorGlobals.localize("Edit Mesh");
    }
}

