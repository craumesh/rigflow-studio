package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.mesh.MeshEditSelectionBox;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.path.PathEditDialog;
import com.ownProject.rigflow.editor.tool.PathVertexEdits;
import com.ownProject.rigflow.editor.tool.SelectionFilter;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathNewSelectionBox extends MeshEditSelectionBox implements SelectionFilter {
    private boolean preservePrevHandle;
    public boolean isDraggingNewHandle;

    public PathNewSelectionBox(PathAttachmentModel path) {
        super(path);
        this.closeVertex = 2;
    }

    public void startNewPath(PathAttachmentModel path) {
        path.closed = false;
        EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.closedCheckBox.setChecked(false);
        super.startHull(path);
    }

    @Override
    public void startDragging(float x, float y) {
        this.isDraggingNewHandle = false;
        if (!this.canAddVertex) {
            super.startDragging(x, y);
            return;
        }
        this.isDraggingNewHandle = true;
        Vector2 dragPoint = EditorGlobals.editor.worldToScreen(this.dragStart.x, this.dragStart.y);
        if (!this.tap(dragPoint.x, dragPoint.y, 1, Input.Buttons.LEFT)) {
            this.isDraggingNewHandle = false;
            super.startDragging(x, y);
            return;
        }
        PathAttachmentModel path = (PathAttachmentModel)this.activeTarget;
        if (path.vertices.size > 6) {
            this.hoveredVertexAttachment = path;
            this.hoveredVertexIndex = path.vertices.size - 2;
            this.hoveredEdgeAttachment = null;
            Vector2 localPoint = Editor.worldToLocal(path.slot.bone, EditorGlobals.editor.screenToWorld(x, y));
            path.moveVertex(this.hoveredVertexIndex, localPoint.x - path.vertices.get(this.hoveredVertexIndex), localPoint.y - path.vertices.get(this.hoveredVertexIndex + 1));
            path.moveVertex(this.hoveredVertexIndex - 4, localPoint.x - path.vertices.get(this.hoveredVertexIndex - 4), localPoint.y - path.vertices.get(this.hoveredVertexIndex - 3));
        }
        super.startDragging(x, y);
        this.preservePrevHandle = ((PathAttachmentModel)this.activeTarget).vertices.size > 6;
    }

    @Override
    public boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        if (this.dragVertices.size == 1 && this.dragVertices.first().vertexIndex > ((PathAttachmentModel)this.activeTarget).vertices.size - 6) {
            this.preservePrevHandle = true;
        }
        return true;
    }

    @Override
    public void onDrag(Vector2 delta) {
        if (((PathAttachmentModel)this.activeTarget).vertices.size <= 6) {
            this.onMouseMoved(delta, false);
            return;
        }
        super.onDrag(delta);
        if (this.isDraggingNewHandle) {
            PathAttachmentModel path = (PathAttachmentModel)this.activeTarget;
            path.updateAttachment();
            FloatArray vertices = path.vertices;
            float centerX = vertices.get(this.hoveredVertexIndex - 2);
            float centerY = vertices.get(this.hoveredVertexIndex - 1);
            float mirroredX = centerX + (centerX - vertices.get(this.hoveredVertexIndex));
            float mirroredY = centerY + (centerY - vertices.get(this.hoveredVertexIndex + 1));
            float deltaX = mirroredX - vertices.get(this.hoveredVertexIndex - 4);
            float deltaY = mirroredY - vertices.get(this.hoveredVertexIndex - 3);
            path.moveVertex(this.hoveredVertexIndex - 4, deltaX, deltaY);
            if (vertices.size == 12) {
                path.weights.translateSetupVertex(0, -deltaX, -deltaY, path.slot.bone);
                path.weights.translateSetupVertex(4, deltaX, deltaY, path.slot.bone);
            }
        }
    }

    @Override
    public void touchUp(int button) {
        super.touchUp(button);
        EditorGlobals.editor.selectionMgr.clear();
    }

    @Override
    protected void addHullVertex(Vector2 position) {
        UndoManager.record(this.activeTarget);
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.activeTarget;
        UndoManager.record(pathAttachmentModel.vertices);
        UndoManager.record(pathAttachmentModel.weights.weights);
        Vector2 localPosition = pathAttachmentModel.toLocal(EditorGlobals.setTempVec2B(position));
        float posX = localPosition.x;
        float posY = localPosition.y;
        FloatArray vertices = pathAttachmentModel.vertices;
        if (pathAttachmentModel.vertices.notEmpty()) {
            UndoManager.record(pathAttachmentModel.edges);
            pathAttachmentModel.edges.add(vertices.size - 4, vertices.size + 2);
        }
        float prevX = 0.0f;
        float prevY = 0.0f;
        float tangentAngle = 0.0f;
        float prevPrevX = 0.0f;
        float prevPrevY = 0.0f;
        int vertexCount = vertices.size;
        Vector2 handleOffset;
        if (vertexCount > 0) {
            prevX = vertices.get(vertices.size - 4);
            prevY = vertices.get(vertices.size - 3);
            tangentAngle = (float)Math.atan2(posY - prevY, posX - prevX) * MathUtils.radiansToDegrees + 90.0f;
            if (vertexCount >= 12) {
                prevPrevX = vertices.get(vertexCount - 10);
                prevPrevY = vertices.get(vertexCount - 9);
                if (PolygonGeometry.isClockwise(prevX, prevY, prevPrevX, prevPrevY, posX, posY)) {
                    tangentAngle += 180.0f;
                }
            }
            float segmentLength = new Vector2(posX, posY).dst(prevX, prevY);
            handleOffset = EditorGlobals.rotateVector(new Vector2(segmentLength * 0.3f, 0.0f), tangentAngle);
        } else {
            handleOffset = new Vector2(0.0f, 0.0f);
        }
        pathAttachmentModel.addVertex(localPosition.x, localPosition.y);
        pathAttachmentModel.hullLength += 6;
        pathAttachmentModel.weights.insertVertex(vertexCount, posX + handleOffset.x, posY + handleOffset.y);
        pathAttachmentModel.weights.insertVertex(vertexCount += 2, localPosition.x, localPosition.y);
        pathAttachmentModel.weights.insertVertex(vertexCount += 2, posX - handleOffset.x, posY - handleOffset.y);
        vertexCount += 2;
        if (!this.preservePrevHandle) {
            if (vertexCount == 12) {
                if (!this.isDraggingNewHandle) {
                    pathAttachmentModel.weights.translateSetupVertex(0, -handleOffset.x, -handleOffset.y, pathAttachmentModel.slot.bone);
                    pathAttachmentModel.weights.translateSetupVertex(4, handleOffset.x, handleOffset.y, pathAttachmentModel.slot.bone);
                }
            } else if (vertexCount > 12) {
                float prevHandleX = vertices.get(vertexCount - 8);
                float prevHandleY = vertices.get(vertexCount - 7);
                float prevHandleLength = new Vector2(prevHandleX - prevX, prevHandleY - prevY).len();
                float handleLength = (prevHandleLength + handleOffset.len()) / 2.0f;
                float smoothAngle = (float)Math.atan2(posY - prevPrevY, posX - prevPrevX) * MathUtils.radiansToDegrees;
                Vector2 smoothOffset = EditorGlobals.rotateVector(new Vector2(handleLength, 0.0f), smoothAngle);
                pathAttachmentModel.weights.translateSetupVertex(vertexCount - 8, prevX + smoothOffset.x - vertices.get(vertexCount - 8), prevY + smoothOffset.y - vertices.get(vertexCount - 7), pathAttachmentModel.slot.bone);
                pathAttachmentModel.weights.translateSetupVertex(vertexCount - 12, prevX - smoothOffset.x - vertices.get(vertexCount - 12), prevY - smoothOffset.y - vertices.get(vertexCount - 11), pathAttachmentModel.slot.bone);
            }
        }
        pathAttachmentModel.updateAttachment();
        this.preservePrevHandle = false;
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        boolean wasClosingHull = this.canCloseHull;
        boolean handled = super.tap(x, y, count, button);
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.activeTarget;
        if (wasClosingHull) {
            pathAttachmentModel.closed = true;
            pathAttachmentModel.addEdge(pathAttachmentModel.vertices.size - 4, 2);
            EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.closedCheckBox.setChecked(true);
        }
        return handled;
    }

    @Override
    public boolean finishHull() {
        if (this.isFinished) {
            return false;
        }
        this.isFinished = true;
        VertexAttachmentModel vertexAttachment = (VertexAttachmentModel)this.activeTarget;
        if (vertexAttachment == null) {
            return false;
        }
        if (vertexAttachment.vertices.size >= 12 && UndoManager.getLatestRecordId() > this.undoMark) {
            UndoManager.combineSince(this.undoMark);
            UndoManager.unrecord(this.finishAction);
        } else {
            UndoManager.rollbackTo(this.undoMark);
        }
        PathEditDialog dialog = PathEditMode.pathEditDialog;
        PathEditMode.pathEditDialog.pathEditMode.savedSelectionBox = null;
        if (dialog.editPathNewButton.isChecked()) {
            if (this.previousSelectionBox == dialog.pathEditMode.deleteSelectionBox) {
                dialog.deleteButton.setChecked(true);
            } else {
                dialog.createButton.setChecked(true);
            }
        }
        return true;
    }

    @Override
    protected boolean isHoveringCloseVertex() {
        return this.isHoveredVertex((VertexAttachmentModel)this.activeTarget, this.closeVertex) && ((PathAttachmentModel)this.activeTarget).vertices.size >= 12;
    }

    @Override
    public void translateVertex(VertexAttachmentModel attachment, int vertexIndex, float x, float y) {
        super.moveVertex(attachment, vertexIndex, x, y);
    }

    @Override
    public void moveVertex(VertexAttachmentModel attachment, int vertexIndex, float x, float y) {
        PathVertexEdits.translatePathVertex(this, attachment, vertexIndex, x, y);
    }

    @Override
    public void deleteVertices(IntArray vertexIndices) {
        PathVertexEdits.deletePathVertices((VertexAttachmentModel)this.activeTarget, vertexIndices);
    }

    @Override
    protected int insertVertexOnEdge(int edgeIndex, float x, float y) {
        return PathVertexEdits.insertPathVertex((VertexAttachmentModel)this.activeTarget, edgeIndex, x, y);
    }
}

