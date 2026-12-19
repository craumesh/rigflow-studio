package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class DopesheetGroupRowButton extends ImageTextButton {
    private float dragHighlightAlpha;
    private DopesheetItemList itemList;

    DopesheetGroupRowButton(DopesheetItemList dopesheetItemList, String text, Skin skin, String styleName) {
        super(text, skin, styleName);
        this.itemList = dopesheetItemList;
    }

    @Override
    public float getPrefHeight() {
        return EditorGlobals.advancedPrefs.dopesheetItemHeight;
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        boolean isDragged = this.isOver();
        DragAndDrop.Source dragSource = EditorGlobals.ui.dragAndDrop.getDragSource();
        if (dragSource != null && dragSource.getActor() == this.itemList) {
            if (EditorGlobals.ui.dragAndDrop.getDragPayload() != null) {
                DragAndDrop.Payload dragPayload = EditorGlobals.ui.dragAndDrop.getDragPayload();
                isDragged = dragPayload.getObject() == this;
            }
        }
        this.dragHighlightAlpha = EditorGlobals.animateTowards(this.dragHighlightAlpha, isDragged ? 1.0f : 0.0f, 2.0f, 4.0f, 0.5f, delta);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        super.draw(batch, parentAlpha);
        if (this.dragHighlightAlpha > 0.0f) {
            batch.setColor(1.0f, 1.0f, 1.0f, this.dragHighlightAlpha);
            batch.draw(EditorGlobals.ui.treeDragRegion, this.getX() + this.getLabel().getRight() + 6.0f, this.getY() + this.getLabel().getY() + 3.0f);
        }
    }
}

