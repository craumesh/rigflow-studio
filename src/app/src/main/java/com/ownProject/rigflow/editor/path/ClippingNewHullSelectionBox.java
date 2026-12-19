package com.ownProject.rigflow.editor.path;

import com.ownProject.rigflow.editor.mesh.PolygonEditToolbar;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;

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

