package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditSelectionBox;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class PolygonHullSelectionBox extends MeshEditSelectionBox {
    public PolygonHullSelectionBox(VertexAttachmentModel attachment) {
        super(attachment);
    }

    @Override
    public final boolean onDragStart() {
        if (!this.hasHoveredVertex() && !this.hasHoveredEdge()) {
            this.dragVertices.clear();
            return false;
        }
        return super.onDragStart();
    }

    @Override
    public final void touchUp(int button) {
        super.touchUp(button);
        EditorGlobals.editor.selectionMgr.clear();
    }

    @Override
    protected final void addHullVertex(Vector2 position) {
        super.addHullVertex(((VertexAttachmentModel)this.activeTarget).toLocal(EditorGlobals.setTempVec2A(position)));
    }

    @Override
    public final boolean tap(float x, float y, int count, int button) {
        if (this.canCloseHull) {
            this.finishHull();
            return true;
        }
        if (count >= this.actionClickCount) {
            if (this.hasHoveredVertex()) {
                UndoManager.beginGroup();
                VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
                UndoManager.record(attachment.edges);
                attachment.edges.add(0, attachment.vertices.size - 2);
                this.deleteVertices(new IntArray(new int[]{this.hoveredVertexIndex}));
                attachment.removeEdgeBetween(0, attachment.edges.size - 2);
                UndoManager.commitGroup();
                return true;
            }
            if (count > 2) {
                return true;
            }
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public boolean finishHull() {
        if (this.isFinished) {
            return false;
        }
        this.isFinished = true;
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        if (vertexAttachmentModel == null) {
            return false;
        }
        UndoManager.record(vertexAttachmentModel.edges);
        if (vertexAttachmentModel.edges.size != 0 && !vertexAttachmentModel.hasEdge(0, vertexAttachmentModel.vertices.size - 2)) {
            vertexAttachmentModel.edges.add(0, vertexAttachmentModel.vertices.size - 2);
        }
        if (vertexAttachmentModel.vertices.size >= 6 && UndoManager.getLatestRecordId() > this.undoMark) {
            UndoManager.combineSince(this.undoMark);
            UndoManager.unrecord(this.finishAction);
        } else {
            UndoManager.rollbackTo(this.undoMark);
        }
        return true;
    }
}

