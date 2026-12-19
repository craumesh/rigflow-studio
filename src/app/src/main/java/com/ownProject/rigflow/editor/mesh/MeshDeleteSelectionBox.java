package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.ui.EditorUi;

public final class MeshDeleteSelectionBox extends MeshCreateSelectionBox {
    public int deletableEdge = -1;
    public int deletableVertex = -1;
    private final Drawable cursorMinusDrawable;
    private final Drawable cursorMinusTintedDrawable;

    public MeshDeleteSelectionBox(MeshAttachmentModel mesh) {
        super(mesh);
        this.actionClickCount = 1;
        this.cursorMinusDrawable = EditorGlobals.skin.getDrawable("cursor-minus");
        this.cursorMinusTintedDrawable = EditorGlobals.skin.newDrawable("cursor-minus", EditorUi.cursorTintColor);
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        if (this.isDragging) {
            super.onMouseMoved(position, isOffscreen);
        }
        this.deletableVertex = -1;
        if (this.hasHoveredVertex() && !this.isDragging && !(((MeshAttachmentModel)this.activeTarget).isHullVertex(this.hoveredVertexIndex) && ((MeshAttachmentModel)this.activeTarget).vertices.size <= 6)) {
            this.deletableVertex = this.hoveredVertexIndex;
        }
        this.deletableEdge = -1;
        if (this.hasHoveredEdge() && !this.isDragging) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
            if (mesh.isHullEdge(this.hoveredEdgeIndex)) {
                int[] edgeVertices = mesh.getEdgeVertices(this.hoveredEdgeIndex);
                int triangle = mesh.findTriangleWithEdge(edgeVertices[0], edgeVertices[1]);
                if (mesh.findReplacementHullPath(triangle, edgeVertices[0], edgeVertices[1]) != null) {
                    this.deletableEdge = this.hoveredEdgeIndex;
                }
            } else {
                this.deletableEdge = this.hoveredEdgeIndex;
            }
        }
        this.cursor = this.deletableVertex != -1 || this.deletableEdge != -1 ? this.cursorMinusDrawable : this.cursorMinusTintedDrawable;
    }

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        if (this.isHoveringSelection()) {
            MeshEditMode.meshEditDialog.deleteSelectedVertices();
            return true;
        }
        return super.tap(x, y, clickCount, button);
    }

    @Override
    public boolean selectHoveredVertices(boolean skipIfSelected) {
        return false;
    }

    @Override
    public void touchUp(int button) {
        super.touchUp(button);
        this.deletableVertex = -1;
        this.deletableEdge = -1;
        this.isInsideHull = false;
    }

    public boolean isHoveringSelection() {
        int selectedCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        if (mesh.vertices.size - (selectedCount << 1) < 6) {
            return false;
        }
        if (this.hasHoveredVertex() && EditorGlobals.editor.selectionMgr.isVertexSelected(mesh, this.hoveredVertexIndex, true)) {
            return true;
        }
        if (!this.hasHoveredEdge()) {
            return false;
        }
        int edgeStart = mesh.edges.get(this.hoveredEdgeIndex);
        int edgeEnd = mesh.edges.get(this.hoveredEdgeIndex + 1);
        return EditorGlobals.editor.selectionMgr.isEdgeSelected(mesh, this.hoveredEdgeIndex) || EditorGlobals.editor.selectionMgr.isVertexSelected(mesh, edgeStart, true) && EditorGlobals.editor.selectionMgr.isVertexSelected(mesh, edgeEnd, true);
    }
}

