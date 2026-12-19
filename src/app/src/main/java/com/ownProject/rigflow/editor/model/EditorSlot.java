package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Slot;

public final class EditorSlot extends Slot {
    public SlotModel slotModel;

    public EditorSlot(MutableSlotData mutableSlotData) {
        super(mutableSlotData, new EditorBone(EditorGlobals.dummyBoneData));
        this.color.set(1.0f, 1.0f, 1.0f, 1.0f);
        this.darkColor.set(0.0f, 0.0f, 0.0f, 1.0f);
    }

    public void setBone(Bone bone) {
        this.bone = bone;
    }
}

