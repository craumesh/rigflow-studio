package com.ownProject.rigflow.editor.model;

import java.util.Comparator;

public final class SlotIndexComparator implements Comparator<SlotModel> {
    final SkeletonModel skeletonModel;

    public SlotIndexComparator(SkeletonModel skeleton) {
        this.skeletonModel = skeleton;
    }

    @Override
    public int compare(SlotModel slotA, SlotModel slotB) {
        return this.skeletonModel.slots.indexOf(slotA, true) - this.skeletonModel.slots.indexOf(slotB, true);
    }
}

