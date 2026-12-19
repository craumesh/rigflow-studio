package com.ownProject.rigflow.editor.runtime;
import com.badlogic.gdx.graphics.Color;

public class SlotData {
    public int index;
    public String name;
    public BoneData boneData;
    public final Color color = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public Color darkColor;
    public String attachmentName;
    public BlendMode blendMode;

    public SlotData(int slotIndex, String slotName, BoneData parentBoneData) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("index must be >= 0.");
        }
        if (slotName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        if (parentBoneData == null) {
            throw new IllegalArgumentException("boneData cannot be null.");
        }
        this.index = slotIndex;
        this.name = slotName;
        this.boneData = parentBoneData;
    }

    public String toString() {
        return this.name;
    }
}

