package org.rigflow.editor.path;

import org.rigflow.editor.mesh.PolygonEditToolbar;
import org.rigflow.editor.model.ClippingAttachmentModel;

public final class ClippingNewHullSelectionBox extends PolygonHullSelectionBox {
    public ClippingNewHullSelectionBox(ClippingAttachmentModel clipping) {
        super(clipping);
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

