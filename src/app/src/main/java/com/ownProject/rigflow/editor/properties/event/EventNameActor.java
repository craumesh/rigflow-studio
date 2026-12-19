package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class EventNameActor extends Actor {
    private final String eventName;
    public final float textWidth;

    public EventNameActor(String nameText) {
        this.eventName = nameText;
        float startY = 0.0f;
        float startX = 0.0f;
        BitmapFontCache fontCache = EditorGlobals.viewport.fontCache;
        fontCache.clear();
        this.textWidth = fontCache.addText(nameText, startX, startY, 0, nameText.length(), 0.0f, Align.left, false).width;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        Color color = EditorGlobals.tempColor(this.getColor());
        color.a *= parentAlpha;
        EditorGlobals.viewport.drawOutlinedText(batch, this.eventName, this.getX(), this.getY(), 0.0f, color);
    }
}

