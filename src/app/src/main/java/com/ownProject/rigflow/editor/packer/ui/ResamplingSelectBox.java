package com.ownProject.rigflow.editor.packer.ui;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ResamplingFilter;

final class ResamplingSelectBox extends SelectBox {
    ResamplingSelectBox() {
        super(EditorGlobals.skin);
        this.setItems(new ResamplingFilter[]{ResamplingFilter.nearest, ResamplingFilter.bilinear, ResamplingFilter.bicubic});
        this.setSelected(ResamplingFilter.bicubic);
    }

    @Override
    public String toString(Object item) {
        ResamplingFilter filter = (ResamplingFilter)item;
        return EditorGlobals.capitalize(filter.name());
    }

    @Override
    public GlyphLayout drawItem(Batch gdxBatch, BitmapFont bitmapFont, Object item, float x, float y, float width) {
        ResamplingFilter filter = (ResamplingFilter)item;
        String text = EditorGlobals.capitalize(filter.name());
        return bitmapFont.draw(gdxBatch, text, x, y, 0, text.length(), width, Align.left, false, "");
    }
}

