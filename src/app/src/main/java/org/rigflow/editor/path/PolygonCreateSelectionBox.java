package org.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import org.rigflow.editor.mesh.MeshVertexSelectionBox;
import org.rigflow.editor.model.BoundingBoxAttachmentModel;
import org.rigflow.editor.model.ClippingAttachmentModel;

public class PolygonCreateSelectionBox extends MeshVertexSelectionBox {
    public PolygonCreateSelectionBox() {
        super(BoundingBoxAttachmentModel.class, ClippingAttachmentModel.class);
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        super.onMouseMoved(position, isOffscreen);
        this.cursor = this.hasHoveredVertex() || this.isDragging ? this.cursorTranslateDrawable : (this.hasHoveredEdge() ? this.cursorPlusDrawable : null);
    }
}

