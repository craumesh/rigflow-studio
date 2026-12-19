package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.SlotData;
import java.util.Comparator;

public final class SlotDrawOrderComparator implements Comparator {
    private boolean isAscending;

    public SlotDrawOrderComparator(boolean ascending) {
        this.isAscending = ascending;
    }

    public int compare(Object first, Object second) {
        SlotModel secondSlot = (SlotModel)second;
        SlotModel slotModel = (SlotModel)first;
        MutableSlotData secondData = secondSlot.slotData;
        SlotData firstData = (SlotData)slotModel.slotData;
        return (secondData.index - firstData.index) * (this.isAscending ? 1 : -1);
    }
}
