package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.runtime.SlotData;

public class ClippingAttachment extends VertexAttachment {
    public SlotData endSlot;
    public final Color color = new Color(0xCE3A3AFF);

    public ClippingAttachment(String name) {
        super(name);
    }

    @Override
    public Attachment copy() {
        ClippingAttachment copy = new ClippingAttachment(this.name);
        this.copyTo(copy);
        copy.endSlot = this.endSlot;
        copy.color.set(this.color);
        return copy;
    }
}

