package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public class MeshVertexSelectionBox extends TransformSelectionBox {
    public int actionClickCount = 2;
    protected final Drawable cursorPlusDrawable = EditorGlobals.skin.getDrawable("cursor-plus");
    protected final Drawable cursorPlusTintedDrawable = EditorGlobals.skin.newDrawable("cursor-plus", EditorUi.cursorTintColor);
    protected final Drawable cursorTranslateDrawable = EditorGlobals.skin.getDrawable("cursor-translate");

    public MeshVertexSelectionBox(Class ... targetTypes) {
        super(TransformToolType.OTHER, targetTypes);
    }

    @Override
    public boolean onDragStart() {
        if (this.hasHoveredVertex()) {
            VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
            if (!EditorGlobals.editor.selectionMgr.isVertexSelected(attachment, this.hoveredVertexIndex, true)) {
                EditorGlobals.editor.selectionMgr.clear();
                EditorGlobals.editor.selectionMgr.selectVertex(attachment, this.hoveredVertexIndex, 1.0f, true);
            }
        } else if (this.hasHoveredEdge()) {
            VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
            int[] edgeVertices = attachment.getEdgeVertices(this.hoveredEdgeIndex);
            if (!(EditorGlobals.editor.selectionMgr.isVertexSelected(attachment, edgeVertices[0], true) && EditorGlobals.editor.selectionMgr.isVertexSelected(attachment, edgeVertices[1], true))) {
                EditorGlobals.editor.selectionMgr.clear();
                EditorGlobals.editor.selectionMgr.selectVertex(attachment, edgeVertices[0], 1.0f, true);
                EditorGlobals.editor.selectionMgr.selectVertex(attachment, edgeVertices[1], 1.0f, true);
            }
        }
        if (!super.onDragStart()) {
            return false;
        }
        UndoManager.beginGroup();
        UndoManager.record(((VertexAttachmentModel)this.activeTarget).vertices);
        this.cursor = this.cursorTranslateDrawable;
        return true;
    }

    @Override
    public void onDrag(Vector2 position) {
        super.onDrag(position);
        if (this.dragVertices.isEmpty()) {
            return;
        }
        Vector2 delta = EditorGlobals.setTempVec2A(position).sub(this.dragStart);
        this.dragStart.set(position);
        VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
        attachment.toLocal(delta.add(attachment.slot.bone.getWorldX(), attachment.slot.bone.getWorldY()));
        int count = this.dragVertices.size;
        for (int j = 0; j < count; ++j) {
            int vertexIndex = this.dragVertices.get(j).vertexIndex;
            this.moveVertex(attachment, vertexIndex, delta.x, delta.y);
        }
    }

    protected void moveVertex(VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float x, float y) {
        vertexAttachmentModel.moveVertex(vertexIndex, x, y);
    }

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        if (clickCount >= this.actionClickCount) {
            if (this.hasHoveredVertex()) {
                UndoManager.beginGroup();
                this.deleteVertices(IntArray.with(this.hoveredVertexIndex));
                this.updateMesh();
                EditorGlobals.editor.selectionMgr.clear();
                UndoManager.commitGroup();
                return true;
            }
            if (this.hasHoveredEdge()) {
                this.removeEdge(this.hoveredEdgeIndex);
                UndoManager.commitGroup();
                return true;
            }
            if (clickCount > this.actionClickCount) {
                return true;
            }
        }
        if (super.tap(x, y, clickCount, button)) {
            return true;
        }
        if (this.hasHoveredEdge()) {
            if (((VertexAttachmentModel)this.activeTarget).vertices.size >> 1 >= VertexAttachmentModel.maxVertexCount) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
                return false;
            }
            UndoManager.beginGroup();
            UndoManager.setUnlimitedHistory(false);
            int recordId = UndoManager.getLatestRecordId();
            this.insertVertexOnEdge(this.hoveredEdgeIndex, this.hoveredEdgeX, this.hoveredEdgeY);
            if (!this.updateMesh()) {
                UndoManager.rollbackTo(recordId);
            }
            UndoManager.setUnlimitedHistory(true);
            EditorGlobals.editor.selectionMgr.clear();
            UndoManager.commitGroup();
            return true;
        }
        return false;
    }

    protected void removeEdge(int edgeIndex) {
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        if (vertexAttachmentModel.isHullEdge(edgeIndex)) {
            return;
        }
        UndoManager.beginAndRecord(vertexAttachmentModel.edges);
        UndoManager.record(this.activeTarget);
        vertexAttachmentModel.removeEdge(edgeIndex);
        EditorGlobals.editor.selectionMgr.clear();
        this.updateMesh();
    }

    public void deleteVertices(IntArray vertexIndices) {
        UndoManager.record(this.activeTarget);
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.edges);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        int count = vertexIndices.size;
        for (int j = 0; j < count; ++j) {
            int vertexIndex = vertexIndices.get(j);
            if (vertexAttachmentModel.isHullVertex(vertexIndex) && vertexAttachmentModel.hullLength <= 6) {
                return;
            }
            if (vertexAttachmentModel.isHullVertex(vertexIndex)) {
                int[] hullNeighbors = vertexAttachmentModel.getAdjacentHullVertices(vertexIndex);
                vertexAttachmentModel.addEdge(hullNeighbors[0], hullNeighbors[1]);
                vertexAttachmentModel.hullLength -= 2;
            }
            vertexAttachmentModel.removeVertex(vertexIndex);
            for (int k = 0; k < count; ++k) {
                if (vertexIndices.get(k) < vertexIndex) continue;
                vertexIndices.incr(k, -2);
            }
        }
    }

    public boolean updateMesh() {
        ((VertexAttachmentModel)this.activeTarget).updateAttachment();
        EditorGlobals.editor.selectionMgr.updateHover();
        return true;
    }

    protected int insertVertexOnEdge(int edgeIndex, float x, float y) {
        VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
        int[] edgeVertices = attachment.getEdgeVertices(edgeIndex);
        int startVertex = edgeVertices[0];
        int endVertex = edgeVertices[1];
        boolean isHullEdge = attachment.isHullEdge(edgeIndex);
        int insertIndex = isHullEdge ? (startVertex == 0 && endVertex == attachment.hullLength - 2 ? startVertex : endVertex) : attachment.vertices.size;
        ViewportToolRenderer toolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
        toolRenderer.setAttachment(attachment);
        Vector2 startScreen = toolRenderer.getVertexPositionA(startVertex);
        Vector2 endScreen = toolRenderer.getVertexPositionB(endVertex);
        float ratio = startScreen.dst(x, y) / startScreen.dst(endScreen);
        Vector2 startPoint = new Vector2(attachment.vertices.get(startVertex), attachment.vertices.get(startVertex + 1));
        Vector2 endPoint = new Vector2(attachment.vertices.get(endVertex), attachment.vertices.get(endVertex + 1));
        this.insertVertex(this.hoveredEdgeIndex, startVertex, endVertex, isHullEdge, insertIndex, ratio, new Vector2(endPoint).sub(startPoint).scl(ratio).add(startPoint));
        return insertIndex;
    }

    protected WeightedVertexData insertVertex(int edgeIndex, int startVertex, int endVertex, boolean isHullEdge, int insertIndex, float ratio, Vector2 position) {
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.edges);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        if (isHullEdge) {
            UndoManager.record(vertexAttachmentModel);
            vertexAttachmentModel.hullLength += 2;
        }
        int edgeCount = vertexAttachmentModel.edges.size;
        for (int edge = 0; edge < edgeCount; ++edge) {
            if (vertexAttachmentModel.edges.get(edge) < insertIndex) continue;
            vertexAttachmentModel.edges.incr(edge, 2);
        }
        vertexAttachmentModel.insertVertex(insertIndex, position.x, position.y);
        WeightedVertexData newWeights = vertexAttachmentModel.weights.insertVertex(insertIndex, position.x, position.y);
        if (startVertex >= insertIndex) {
            startVertex += 2;
        }
        if (endVertex >= insertIndex) {
            endVertex += 2;
        }
        vertexAttachmentModel.removeEdge(edgeIndex);
        vertexAttachmentModel.addEdge(startVertex, insertIndex);
        vertexAttachmentModel.addEdge(insertIndex, endVertex);
        return newWeights;
    }
}

