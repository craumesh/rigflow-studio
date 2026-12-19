package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.BooleanArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;

final class AudioEventKeyList extends List {

    AudioEventKeyList(Skin skin) {
        super(skin);
        new BooleanArray();
    }

    @Override
    public String toString(Object item) {
        return ((AnimationKey)item).eventKey.eventModel.name;
    }

    @Override
    public GlyphLayout drawItem(Batch gdxBatch, BitmapFont itemFont, int index, Object item, float x, float y, float width) {
        AnimationKey animationKey = (AnimationKey)item;
        super.drawItem(gdxBatch, itemFont, index, animationKey, x, y, width);
        float swatchY = this.getTop() - this.getItemHeight() * (index + 1) + 4.0f;
        Color color = EditorGlobals.tempColor(gdxBatch.getColor());
        gdxBatch.setColor(AudioPanel.waveformColors[index % AudioPanel.waveformColors.length]);
        gdxBatch.draw(EditorGlobals.whiteRegion, 10.0f, swatchY, 14.0f, 14.0f);
        gdxBatch.setColor(color);
        return null;
    }
}

