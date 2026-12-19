package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public class Slot {
    public final SlotData slotData;
    public Bone bone;
    public final Color color = new Color();
    public final Color darkColor;
    public Attachment attachment;
    private float attachmentTime;
    public FloatArray deform = new FloatArray();

    public Slot(SlotData data, Bone parentBone) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (parentBone == null) {
            throw new IllegalArgumentException("bone cannot be null.");
        }
        this.slotData = data;
        this.bone = parentBone;
        this.darkColor = data.darkColor == null ? null : new Color();
        this.setToSetupPose();
    }

    public final void setAttachment(Attachment newAttachment) {
        if (this.attachment == newAttachment) {
            return;
        }
        this.attachment = newAttachment;
        this.attachmentTime = this.bone.skeleton.time;
        this.deform.size = 0;
    }

    public final void setToSetupPose() {
        this.color.set(this.slotData.color);
        if (this.darkColor != null) {
            this.darkColor.set(this.slotData.darkColor);
        }
        if (this.slotData.attachmentName == null) {
            this.setAttachment(null);
        } else {
            this.attachment = null;
            this.setAttachment(this.bone.skeleton.getAttachment(this.slotData.index, this.slotData.attachmentName));
        }
    }

    public String toString() {
        return this.slotData.name;
    }
}

