package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.path.PathCreateSelectionBox;
import com.ownProject.rigflow.editor.path.PathEditDialog;
import com.ownProject.rigflow.editor.tool.EdgeHitResult;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.mode.CancelableMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathEditMode extends SelectionManager implements CancelableMode {
    public static PathEditDialog pathEditDialog;
    public PathAttachmentModel pathAttachmentModel;
    public SelectionBox savedSelectionBox;
    public PathCreateSelectionBox createSelectionBox;
    public PathDeleteVertexSelectionBox deleteSelectionBox;
    public PathNewSelectionBox newPathSelectionBox;
    private SelectionBox panSelectionBox;
    private Array<VertexSelection> savedVertexSelection = new Array<>();
    public int undoMark;

    public PathEditMode(PathAttachmentModel path) {
        this.pathAttachmentModel = path;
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
        this.createSelectionBox = new PathCreateSelectionBox();
        this.deleteSelectionBox = new PathDeleteVertexSelectionBox();
        this.newPathSelectionBox = new PathNewSelectionBox(path);
        this.panSelectionBox = new SelectionBox(TransformToolType.OTHER, PathAttachmentModel.class);
        EditorGlobals.viewport.vertexRenderer.vertexAttachmentModel = null;
        EditorGlobals.editor.selectionMgr.copyVertexSelection(this.savedVertexSelection, path, false);
        if (pathEditDialog == null) {
            pathEditDialog = new PathEditDialog(EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.editPathButton);
        }
        PathEditMode.pathEditDialog.pathEditMode = this;
        PathEditMode.pathEditDialog.pathAttachmentModel = path;
        pathEditDialog.openDialog();
    }

    @Override
    public void activate() {
        UndoManager.beginGroup();
        this.undoMark = UndoManager.getLatestRecordId();
        UndoManager.setUnlimitedHistory(false);
        UndoManager.record(DeferredAction.cancelModeAction);
        PathCreateSelectionBox initialTool = PathEditMode.pathEditDialog.deleteButton.isChecked() ? this.deleteSelectionBox : this.createSelectionBox;
        this.setSelectionBox(initialTool, false, true);
        this.selectOnly(this.pathAttachmentModel);
        EditorGlobals.viewport.vertexRenderer.setAttachment(this.pathAttachmentModel);
        this.restoreVertexSelection(this.savedVertexSelection);
        initialTool.onSelectionCleared();
    }

    @Override
    public void cancel() {
        if (this.selectionBox == this.newPathSelectionBox || this.selectionBox == this.panSelectionBox && this.savedSelectionBox == this.newPathSelectionBox) {
            this.newPathSelectionBox.finishHull();
        }
        this.pathAttachmentModel.updateAttachment();
        EditorGlobals.editor.setMode(EditorGlobals.actions);
        if (this.pathAttachmentModel.hullLength >= 12 && UndoManager.getLatestRecordId() > this.undoMark) {
            UndoManager.combineSince(this.undoMark);
            UndoManager.unrecord(DeferredAction.cancelModeAction);
        } else {
            UndoManager.rollbackTo(this.undoMark);
        }
        if (this.pathAttachmentModel.hullLength < 12) {
            boolean isOnlyAttachmentInSlot = true;
            Array<AttachmentModel> attachments = this.pathAttachmentModel.getActiveSkeleton().attachments;
            int attachmentCount = attachments.size;
            int index;
            for (index = 0; index < attachmentCount; ++index) {
                AttachmentModel attachment = attachments.get(index);
                if (attachment.slot == this.pathAttachmentModel.slot && attachment != this.pathAttachmentModel) {
                    isOnlyAttachmentInSlot = false;
                    break;
                }
            }
            if (isOnlyAttachmentInSlot) {
                this.pathAttachmentModel.getActiveSkeleton().deleteSlot(this.pathAttachmentModel.slot, true);
            }
            this.pathAttachmentModel.getActiveSkeleton().deleteAttachment(this.pathAttachmentModel, true, true);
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
                if (itemTreeNode.getValue() == this.pathAttachmentModel) {
                    EditorGlobals.editor.selectionMgr.selectOnly(this.pathAttachmentModel);
                    EditorGlobals.tree.selectOnly();
                    EditorGlobals.editor.selectionMgr.restoreVertexSelection(this.savedVertexSelection);
                    EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
                }
            }
        }
        this.pathAttachmentModel = null;
        pathEditDialog.closeDialog();
        UndoManager.setUnlimitedHistory(true);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (EditorGlobals.isRightButton(button) && !this.selectionBox.isDragging) {
            if (this.selectionBox == this.deleteSelectionBox) {
                PathEditMode.pathEditDialog.createButton.toggle();
            } else {
                PathEditMode.pathEditDialog.deleteButton.toggle();
            }
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public void touchDown(float x, float y, int pointer, int button) {
        if (!(this.selectionBox.hoveredVertexAttachment != null || this.selectionBox.hoveredEdgeAttachment != null || this.selectionBox.isOverHandle() || this.selectionBox != this.createSelectionBox && this.selectionBox != this.deleteSelectionBox)) {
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
            if (this.selectionBox == this.createSelectionBox || this.selectionBox == this.deleteSelectionBox) {
                this.setSelectionBox(this.poseSelectionBox, true, true);
            } else {
                this.setSelectionBox(this.panSelectionBox, true, true);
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

    @Override
    public void updateHoverTarget(Vector2 position, float zoom) {
        this.selectionBox.hoveredVertexAttachment = null;
        this.selectionBox.hoveredEdgeAttachment = null;
        if (this.selectionBox.isOverHandle()) {
            return;
        }
        VertexSelection vertexHit = this.pickVertex(position, zoom);
        if (vertexHit != null) {
            this.selectionBox.hoveredVertexAttachment = vertexHit.vertexAttachmentModel;
            this.selectionBox.hoveredVertexIndex = vertexHit.vertexIndex;
        } else {
            EdgeHitResult edgeHitResult = this.pickEdge(position, zoom);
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
        if (PathEditMode.pathEditDialog.createButton.isChecked()) {
            return EditorGlobals.localize("Edit Path:") + " " + EditorGlobals.localize("Create");
        }
        if (PathEditMode.pathEditDialog.deleteButton.isChecked()) {
            return EditorGlobals.localize("Edit Path:") + " " + EditorGlobals.localize("Delete");
        }
        if (PathEditMode.pathEditDialog.editPathNewButton.isChecked()) {
            return EditorGlobals.localize("Edit Path:") + " " + EditorGlobals.localize("New");
        }
        EditorGlobals.logError("Error getting edit path text!");
        return EditorGlobals.localize("Edit Path");
    }
}

