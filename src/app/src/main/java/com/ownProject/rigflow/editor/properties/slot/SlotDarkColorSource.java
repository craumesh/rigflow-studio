package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.model.ColorableModel;
import com.ownProject.rigflow.editor.model.SlotModel;

public final class SlotDarkColorSource implements ColorableModel {
    final SlotModel slotModel;

    public SlotDarkColorSource(SlotModel slot) {
        this.slotModel = slot;
    }

    @Override
    public Color getColor() {
        return this.slotModel.getCurrentDarkColor();
    }
}

