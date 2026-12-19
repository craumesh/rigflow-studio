package org.rigflow.editor.properties.attachment;

import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.ui.widget.LabeledDrawable;

public final class RegionAttachmentIconDrawable extends LabeledDrawable {
    private RegionAttachmentModel region;

    public RegionAttachmentIconDrawable(String drawableName, RegionAttachmentModel region) {
        super(drawableName);
        this.region = region;
    }

    @Override
    public String getOverlayIconName() {
        if (this.region.imageFileItem == null) {
            return "icon-overlay-missing";
        }
        return this.region.imageFileItem.loadFailed ? "icon-overlay-failed" : null;
    }
}

