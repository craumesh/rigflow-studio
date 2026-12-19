package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.Bone;
import org.rigflow.editor.runtime.BoneData;
import org.rigflow.editor.runtime.Slot;

public final class EditorSlot extends Slot {
    private static final BoneData FALLBACK_BONE_DATA = new BoneData(0, "dummy", null);
    public SlotModel slotModel;

    public EditorSlot(MutableSlotData mutableSlotData) {
        super(mutableSlotData, new EditorBone(defaultBoneData()));
        this.color.set(1.0f, 1.0f, 1.0f, 1.0f);
        this.darkColor.set(0.0f, 0.0f, 0.0f, 1.0f);
    }

    private static BoneData defaultBoneData() {
        try {
            return EditorGlobals.dummyBoneData != null ? EditorGlobals.dummyBoneData : FALLBACK_BONE_DATA;
        } catch (NoClassDefFoundError ignored) {
            return FALLBACK_BONE_DATA;
        }
    }

    public void setBone(Bone bone) {
        this.bone = bone;
    }
}

