package com.ownProject.rigflow.editor.runtime.attachment;

import com.ownProject.rigflow.editor.runtime.Skin;

public final class NoAtlasAttachmentLoader implements AttachmentLoader {
    @Override
    public RegionAttachment newRegionAttachment(Skin skin, String name, String path) {
        RegionAttachment regionAttachment = new RegionAttachment(name);
        regionAttachment.path = path;
        return regionAttachment;
    }

    @Override
    public MeshAttachment newMeshAttachment(Skin skin, String name, String path) {
        MeshAttachment meshAttachment = new MeshAttachment(name);
        meshAttachment.path = path;
        return meshAttachment;
    }

    @Override
    public BoundingBoxAttachment newBoundingBoxAttachment(Skin skin, String name) {
        return new BoundingBoxAttachment(name);
    }

    @Override
    public ClippingAttachment newClippingAttachment(Skin skin, String name) {
        return new ClippingAttachment(name);
    }

    @Override
    public PathAttachment newPathAttachment(Skin skin, String name) {
        return new PathAttachment(name);
    }

    @Override
    public PointAttachment newPointAttachment(Skin skin, String name) {
        return new PointAttachment(name);
    }
}

