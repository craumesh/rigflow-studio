package org.rigflow.editor.properties.attachment;

import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.ui.widget.LabeledDrawable;

public final class MeshAttachmentIconDrawable extends LabeledDrawable {
    private MeshAttachmentModel mesh;

    public MeshAttachmentIconDrawable(String drawableName, MeshAttachmentModel mesh) {
        super(drawableName);
        this.mesh = mesh;
    }

    @Override
    public String getOverlayIconName() {
        if (this.mesh.imageFileItem == null) {
            return "icon-overlay-missing";
        }
        return this.mesh.imageFileItem.loadFailed ? "icon-overlay-failed" : null;
    }
}

