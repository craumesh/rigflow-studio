package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.Label;

public class BoldHeaderLabel extends Label {
    public BoldHeaderLabel(CharSequence text) {
        super(text, EditorGlobals.skin);
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        super.draw(gdxBatch, parentAlpha);
        super.draw(gdxBatch, parentAlpha);
        this.setX(this.getX() + 1.0f / EditorGlobals.editor.uiScale);
        super.draw(gdxBatch, parentAlpha * 0.33f);
        this.setX(this.getX() - 1.0f / EditorGlobals.editor.uiScale);
    }
}

