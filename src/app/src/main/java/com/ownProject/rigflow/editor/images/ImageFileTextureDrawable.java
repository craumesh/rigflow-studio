package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ImageFileTextureDrawable extends BaseDrawable {
    private final ImageFileItem imageFileItem;
    private final TextureRegion textureRegion = new TextureRegion();

    public ImageFileTextureDrawable(ImageFileItem item) {
        this.imageFileItem = item;
    }

    public boolean updateTexture() {
        String path = this.imageFileItem.loadedPath;
        if (path == null) {
            return false;
        }
        AssetManager assetManager = EditorGlobals.ui.assetManager;
        if (!assetManager.isLoaded(path)) {
            return false;
        }
        this.textureRegion.setRegion(assetManager.get(path, Texture.class));
        TextureRegion widthRegion = this.textureRegion;
        this.setMinWidth(widthRegion.getRegionWidth());
        TextureRegion heightRegion = this.textureRegion;
        this.setMinHeight(heightRegion.getRegionHeight());
        return true;
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        if (this.updateTexture()) {
            batch.draw(this.textureRegion, x, y, width, height);
        }
    }
}

