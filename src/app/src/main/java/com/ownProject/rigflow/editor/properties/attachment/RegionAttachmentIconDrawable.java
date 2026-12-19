package com.ownProject.rigflow.editor.properties.attachment;

import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.ui.widget.LabeledDrawable;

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

