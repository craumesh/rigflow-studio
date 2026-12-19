package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.SlotData;

public final class MutableSlotData extends SlotData {
    public MutableSlotData() {
        super(0, "", EditorGlobals.dummyBoneData);
        this.darkColor = new Color(0.0f, 0.0f, 0.0f, 1.0f);
    }

    public void setIndex(int slotIndex) {
        this.index = slotIndex;
    }
}

