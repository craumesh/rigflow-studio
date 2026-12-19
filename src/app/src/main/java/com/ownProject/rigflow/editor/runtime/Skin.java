package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap.Keys;
import com.badlogic.gdx.utils.OrderedMap;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintData;

public final class Skin {
    public final String name;
    public final OrderedMap<SkinEntry, Attachment> attachmentMap = new OrderedMap<>();
    public final Array<BoneData> bones = new Array<>();
    public final Array<ConstraintData> constraints = new Array<>();
    private final SkinEntry lookupKey = new SkinEntry();

    public Skin(String skinName) {
        if (skinName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.name = skinName;
        this.attachmentMap.orderedKeys().ordered = false;
    }

    public void setAttachment(int slotIndex, String attachmentName, Attachment attachment) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("slotIndex must be >= 0.");
        }
        if (attachment == null) {
            throw new IllegalArgumentException("attachment cannot be null.");
        }
        this.attachmentMap.put(new SkinEntry(slotIndex, attachmentName, attachment), attachment);
    }

    public Attachment getAttachment(int slotIndex, String attachmentName) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("slotIndex must be >= 0.");
        }
        this.lookupKey.setKey(slotIndex, attachmentName);
        return this.attachmentMap.get(this.lookupKey);
    }

    public void getAttachments(int slotIndex, Array<SkinEntry> attachments) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("slotIndex must be >= 0.");
        }
        if (attachments == null) {
            throw new IllegalArgumentException("attachments cannot be null.");
        }
        Keys<SkinEntry> keys = this.attachmentMap.keys();
        while (keys.hasNext()) {
            SkinEntry entry = keys.next();
            if (entry.slotIndex != slotIndex) continue;
            attachments.add(entry);
        }
    }

    public String toString() {
        return this.name;
    }
}

