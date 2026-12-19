package org.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.BoneData;
import org.rigflow.editor.runtime.SlotData;

public final class MutableSlotData extends SlotData {
    private static final BoneData FALLBACK_BONE_DATA = new BoneData(0, "dummy", null);

    public MutableSlotData() {
        super(0, "", defaultBoneData());
        this.darkColor = new Color(0.0f, 0.0f, 0.0f, 1.0f);
    }

    private static BoneData defaultBoneData() {
        try {
            return EditorGlobals.dummyBoneData != null ? EditorGlobals.dummyBoneData : FALLBACK_BONE_DATA;
        } catch (NoClassDefFoundError ignored) {
            return FALLBACK_BONE_DATA;
        }
    }

    public void setIndex(int slotIndex) {
        this.index = slotIndex;
    }
}

