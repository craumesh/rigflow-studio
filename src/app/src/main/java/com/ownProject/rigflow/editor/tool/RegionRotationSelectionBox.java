package com.ownProject.rigflow.editor.tool;

import com.ownProject.rigflow.editor.model.RegionAttachmentModel;

public abstract class RegionRotationSelectionBox extends SelectionBox {
    public RegionRotationSelectionBox(int index) {
        super(index, RegionAttachmentModel.class);
    }

    @Override
    public final void update() {
        super.update();
        if (this.activeTarget != null) {
            ((RegionAttachmentModel)this.activeTarget).updateAttachment();
        }
    }

    @Override
    public final void setActiveTarget(Object target) {
        RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)target;
        super.setActiveTarget(regionAttachmentModel);
        if (regionAttachmentModel != null) {
            regionAttachmentModel.updateAttachment();
        }
    }
}

