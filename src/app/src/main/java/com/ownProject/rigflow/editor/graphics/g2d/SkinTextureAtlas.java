package com.ownProject.rigflow.editor.graphics.g2d;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;

public final class SkinTextureAtlas extends TextureAtlas {

    public SkinTextureAtlas(FileHandle fileHandle) {
        super(fileHandle);
    }

    @Override
    public AtlasRegion findRegion(String name) {
        AtlasRegion region = super.findRegion(name);
        return region;
    }
}

