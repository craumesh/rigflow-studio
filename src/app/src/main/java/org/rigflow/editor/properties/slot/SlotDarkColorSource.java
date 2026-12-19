package org.rigflow.editor.properties.slot;

import com.badlogic.gdx.graphics.Color;
import org.rigflow.editor.model.ColorableModel;
import org.rigflow.editor.model.SlotModel;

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

