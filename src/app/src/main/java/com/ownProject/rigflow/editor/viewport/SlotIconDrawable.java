package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.slot.SlotIconState;

public final class SlotIconDrawable extends BaseDrawable {
    private static Drawable slotDrawable;
    private static Drawable slotOrderUpDrawable;
    private static Drawable slotOrderDownDrawable;
    private static SpriteDrawable slotColorDrawable;
    public SlotModel slotModel;
    public int iconState = SlotIconState.NORMAL;

    public SlotIconDrawable(SlotModel slot) {
        if (slotDrawable == null) {
            slotDrawable = EditorGlobals.skin.getDrawable("icon-slot");
            slotColorDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("icon-slot-color", Color.WHITE);
            slotOrderUpDrawable = EditorGlobals.skin.getDrawable("icon-slot-orderUp");
            slotOrderDownDrawable = EditorGlobals.skin.getDrawable("icon-slot-orderDown");
        }
        this.slotModel = slot;
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        switch (this.iconState) {
            case SlotIconState.NORMAL:
                Color color = EditorGlobals.adjustLightness(EditorGlobals.tempColor(this.slotModel.getCurrentColor()), 0.1f, 0.25f);
                color.a = color.a * 0.55f + 0.45f;
                slotColorDrawable.getSprite().setColor(color);
                slotColorDrawable.draw(batch, x, y, width, height);
                slotDrawable.draw(batch, x, y, width, height);
                break;
            case SlotIconState.ORDER_UP:
                slotOrderUpDrawable.draw(batch, x, y, width, height);
                break;
            case SlotIconState.ORDER_DOWN:
                slotOrderDownDrawable.draw(batch, x, y, width, height);
        }
    }

    @Override
    public float getMinWidth() {
        return slotDrawable.getMinWidth();
    }

    @Override
    public float getMinHeight() {
        return slotDrawable.getMinHeight();
    }
}

