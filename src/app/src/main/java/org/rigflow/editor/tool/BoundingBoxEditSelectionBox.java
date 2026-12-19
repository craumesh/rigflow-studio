package org.rigflow.editor.tool;

import org.rigflow.editor.mesh.PolygonEditToolbar;
import org.rigflow.editor.model.BoundingBoxAttachmentModel;
import org.rigflow.editor.path.PolygonEditMode;
import org.rigflow.editor.path.PolygonHullSelectionBox;

public final class BoundingBoxEditSelectionBox extends PolygonHullSelectionBox {
    public BoundingBoxEditSelectionBox(BoundingBoxAttachmentModel boundingBox) {
        super(boundingBox);
    }

    @Override
    public boolean finishHull() {
        if (!super.finishHull()) {
            return false;
        }
        PolygonEditToolbar toolbar = PolygonEditMode.polygonEditToolbar;
        PolygonEditMode.polygonEditToolbar.polygonEditMode.previousSelectionBox = null;
        if (toolbar.editButton.isChecked()) {
            if (this.previousSelectionBox == toolbar.polygonEditMode.deleteSelectionBox) {
                toolbar.deleteButton.setChecked(true);
            } else {
                toolbar.createButton.setChecked(true);
            }
        }
        return true;
    }
}

