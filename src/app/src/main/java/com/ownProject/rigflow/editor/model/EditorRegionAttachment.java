package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;

public final class EditorRegionAttachment extends RegionAttachment implements AttachmentModelSource {
    public float modelWidth;
    public float modelHeight;
    private RegionAttachmentModel regionAttachmentModel;

    public EditorRegionAttachment(RegionAttachmentModel model) {
        super("");
        this.regionAttachmentModel = model;
        this.setRegion(new TextureRegion());
    }

    @Override
    public float getWidth() {
        return this.modelWidth;
    }

    @Override
    public float getHeight() {
        return this.modelHeight;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.regionAttachmentModel;
    }
}

