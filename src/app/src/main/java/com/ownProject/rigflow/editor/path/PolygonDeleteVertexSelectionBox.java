package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;

public final class PolygonDeleteVertexSelectionBox extends PolygonCreateSelectionBox {
    public int deleteVertexIndex = -1;
    private Drawable cursorMinusDrawable;

    public PolygonDeleteVertexSelectionBox() {
        this.actionClickCount = 1;
        this.cursorMinusDrawable = EditorGlobals.skin.getDrawable("cursor-minus");
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        this.deleteVertexIndex = -1;
        if (this.hasHoveredVertex() && ((VertexAttachmentModel)this.activeTarget).vertices.size > 6) {
            this.deleteVertexIndex = this.hoveredVertexIndex;
        }
        this.cursor = this.deleteVertexIndex != -1 ? this.cursorMinusDrawable : null;
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (this.canDeleteSelection()) {
            PolygonEditMode.polygonEditToolbar.deleteSelectedVertices();
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public boolean selectHoveredVertices(boolean skipIfSelected) {
        return false;
    }

    @Override
    public void touchUp(int button) {
        super.touchUp(button);
        this.deleteVertexIndex = -1;
    }

    public boolean canDeleteSelection() {
        int selectedCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
        if (((VertexAttachmentModel)this.activeTarget).vertices.size - (selectedCount << 1) < 6) {
            return false;
        }
        return this.hasHoveredVertex() && EditorGlobals.editor.selectionMgr.isVertexSelected((VertexAttachmentModel)this.activeTarget, this.hoveredVertexIndex, true);
    }
}

