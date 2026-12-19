package com.ownProject.rigflow.editor.model;

public final class DrawOrderEntryModel extends EditorModelBase implements EditorNodeItem {
    public SlotModel slotModel;
    public int drawOrderIndex;

    public DrawOrderEntryModel(SlotModel slot) {
        this.slotModel = slot;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.slotModel.skeleton;
    }

    public String toString() {
        return this.slotModel.toString();
    }
}

