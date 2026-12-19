package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.ownProject.rigflow.editor.runtime.Skin;

public final class AtlasAttachmentLoader implements AttachmentLoader {
    private TextureAtlas atlas;

    public AtlasAttachmentLoader(TextureAtlas atlas) {
        if (atlas == null) {
            throw new IllegalArgumentException("atlas cannot be null.");
        }
        this.atlas = atlas;
    }

    @Override
    public RegionAttachment newRegionAttachment(Skin skin, String name, String path) {
        TextureRegion region = (TextureRegion)this.atlas.findRegion(path);
        if (region == null) {
            throw new RuntimeException("Region not found in atlas: " + path + " (region attachment: " + name + ")");
        }
        RegionAttachment regionAttachment = new RegionAttachment(name);
        regionAttachment.setRegion(region);
        return regionAttachment;
    }

    @Override
    public MeshAttachment newMeshAttachment(Skin skin, String name, String path) {
        TextureRegion region = (TextureRegion)this.atlas.findRegion(path);
        if (region == null) {
            throw new RuntimeException("Region not found in atlas: " + path + " (mesh attachment: " + name + ")");
        }
        MeshAttachment meshAttachment = new MeshAttachment(name);
        meshAttachment.setRegion(region);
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

