package com.ownProject.rigflow.editor.runtime;

import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public final class SkinEntry {
    public int slotIndex;
    public String name;
    public Attachment attachment;
    private int hash;

    SkinEntry() {
        this.setKey(0, "");
    }

    SkinEntry(int index, String entryName, Attachment entryAttachment) {
        this.setKey(index, entryName);
        this.attachment = entryAttachment;
    }

     void setKey(int index, String entryName) {
        if (entryName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.slotIndex = index;
        this.name = entryName;
        this.hash = entryName.hashCode() + index * 37;
    }

    public int hashCode() {
        return this.hash;
    }

    public boolean equals(Object other) {
        if (other == null) {
            return false;
        }
        SkinEntry skinEntry = (SkinEntry)other;
        if (this.slotIndex != skinEntry.slotIndex) {
            return false;
        }
        return this.name.equals(skinEntry.name);
    }

    public String toString() {
        return this.slotIndex + ":" + this.name;
    }
}

