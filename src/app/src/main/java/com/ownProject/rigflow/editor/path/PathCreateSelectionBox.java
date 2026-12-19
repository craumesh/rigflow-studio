package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.mesh.MeshVertexSelectionBox;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.PathVertexEdits;
import com.ownProject.rigflow.editor.tool.SelectionFilter;

public class PathCreateSelectionBox extends MeshVertexSelectionBox implements SelectionFilter {
    public PathCreateSelectionBox() {
        super(PathAttachmentModel.class);
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        super.onMouseMoved(position, isOffscreen);
        this.cursor = this.hasHoveredVertex() || this.isDragging ? this.cursorTranslateDrawable : (this.hasHoveredEdge() ? this.cursorPlusDrawable : null);
    }

    @Override
    public final void translateVertex(VertexAttachmentModel attachment, int vertexIndex, float x, float y) {
        super.moveVertex(attachment, vertexIndex, x, y);
    }

    @Override
    public final void moveVertex(VertexAttachmentModel attachment, int vertexIndex, float x, float y) {
        PathVertexEdits.translatePathVertex(this, attachment, vertexIndex, x, y);
    }

    @Override
    public final void deleteVertices(IntArray vertexIndices) {
        PathVertexEdits.deletePathVertices((VertexAttachmentModel)this.activeTarget, vertexIndices);
    }

    @Override
    protected final int insertVertexOnEdge(int edgeIndex, float x, float y) {
        return PathVertexEdits.insertPathVertex((VertexAttachmentModel)this.activeTarget, edgeIndex, x, y);
    }
}

