package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.Comparator;

public final class SkeletonSlotLookup {
    @ModelField(id=1001, group="identity")
    public SlotModel slotModel;
    @ModelField(id=1002, group="identity")
    public int intValue;
    public transient int setupIndex;
    private static final IntArray intItems = new IntArray();
    private static final IntArray tempUnchanged = new IntArray();
    private static final IntArray tempLengths = new IntArray();
    private static final IntArray tempPredecessors = new IntArray();
    private static final Array<SlotModel> tempSubsequence = new Array<>();
    private static final Array<SlotModel> tempDrawOrder = new Array<>();
    private static Comparator<SkeletonSlotLookup> comparator = new Comparator<SkeletonSlotLookup>() {
        @Override
        public int compare(SkeletonSlotLookup lookupA, SkeletonSlotLookup lookupB) {
            return lookupA.setupIndex - lookupB.setupIndex;
        }
    };

    public SkeletonSlotLookup() {
    }

    public SkeletonSlotLookup(SkeletonSlotLookup skeletonSlotLookup, TimelineGroupModel timelineGroupModel) {
        SlotModel slot = timelineGroupModel.animation.skeleton.findSlot(skeletonSlotLookup.slotModel.name);
        if (slot == null) {
            throw new RuntimeException("Slot not found: " + skeletonSlotLookup.slotModel.name);
        }
        this.slotModel = slot;
        this.intValue = skeletonSlotLookup.intValue;
    }

    public int hashCode() {
        int hash = 1;
        hash = hash * 31 + this.intValue;
        hash = hash * 31 + (this.slotModel == null ? 0 : this.slotModel.hashCode());
        return hash;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        SkeletonSlotLookup skeletonSlotLookup = (SkeletonSlotLookup)other;
        if (this.intValue != skeletonSlotLookup.intValue) {
            return false;
        }
        return !(this.slotModel == null ? skeletonSlotLookup.slotModel != null : !this.slotModel.equals(skeletonSlotLookup.slotModel));
    }

    public String toString() {
        return this.slotModel + (this.intValue > 0 ? "+" : "") + this.intValue;
    }

    public static Array<SkeletonSlotLookup> computeOffsets(Array<SlotModel> setupOrder, Array<SlotModel> drawOrder, Array<SkeletonSlotLookup> result) {
        int slotCount = setupOrder.size;
        if (slotCount != drawOrder.size) {
            throw new IllegalArgumentException(slotCount + " != " + drawOrder.size);
        }
        Pool<SkeletonSlotLookup> pool = Pools.get(SkeletonSlotLookup.class, Integer.MAX_VALUE);
        pool.freeAll(result);
        result.clear();
        Object[] setupItems = setupOrder.items;
        Object[] drawOrderItems = drawOrder.items;
        int index;
        for (index = 0; index < slotCount && setupItems[index] == drawOrderItems[index]; ++index) {
        }
        if (index == slotCount) {
            return result;
        }
        int searchStart = index;
        int[] positions = intItems.ensureCapacity(slotCount);
        int fillIndex = 0;
        while (fillIndex < index) {
            int position = fillIndex++;
            positions[position] = position;
        }
        int foundIndex;
        while (index < slotCount) {
            Object slot = drawOrderItems[index];
            foundIndex = -1;
            for (int j = searchStart; j < slotCount; ++j) {
                if (setupItems[j] == slot) {
                    foundIndex = j;
                    break;
                }
            }
            positions[index] = foundIndex;
            ++index;
        }
        Array<SlotModel> stableSlots = SkeletonSlotLookup.longestIncreasingSubsequence(drawOrder, positions);
        for (foundIndex = 0; foundIndex < slotCount; ++foundIndex) {
            SlotModel setupSlot = (SlotModel)setupItems[foundIndex];
            if (stableSlots.contains(setupSlot, true)) continue;
            SkeletonSlotLookup skeletonSlotLookup = pool.obtain();
            skeletonSlotLookup.slotModel = setupSlot;
            skeletonSlotLookup.intValue = drawOrder.indexOf(setupSlot, true) - foundIndex;
            result.add(skeletonSlotLookup);
        }
        return result;
    }

    public static void sortBySetupIndex(Array<SlotModel> slots, Array<SkeletonSlotLookup> lookups) {
        int count = lookups.size;
        for (int j = 0; j < count; ++j) {
            SkeletonSlotLookup lookup = lookups.get(j);
            lookup.setupIndex = slots.indexOf(lookup.slotModel, true);
        }
        EditorGlobals.sort.sort(lookups, comparator);
    }

    public static Array<SlotModel> applyOffsets(Array<SkeletonSlotLookup> lookups, Array<SlotModel> slots) {
        SkeletonSlotLookup.sortBySetupIndex(slots, lookups);
        int slotCount = slots.size;
        tempDrawOrder.clear();
        tempDrawOrder.setSize(slotCount);
        int[] unchanged = tempUnchanged.ensureCapacity(slotCount - lookups.size);
        int originalIndex = 0;
        int unchangedIndex = 0;
        int lookupCount = lookups.size;
        int index;
        for (index = 0; index < lookupCount; ++index) {
            SkeletonSlotLookup lookup = lookups.get(index);
            SlotModel slot = lookup.slotModel;
            while (slots.get(originalIndex) != slot) {
                unchanged[unchangedIndex++] = originalIndex++;
            }
            if (originalIndex + lookup.intValue < 0) {
                lookup.intValue = -originalIndex;
            }
            if (originalIndex + lookup.intValue >= slotCount) {
                lookup.intValue = slotCount - originalIndex - 1;
            }
            while (tempDrawOrder.get(originalIndex + lookup.intValue) != null) {
                ++lookup.intValue;
                if (originalIndex + lookup.intValue < slotCount) continue;
                lookup.intValue = -originalIndex;
            }
            tempDrawOrder.set(originalIndex + lookup.intValue, slots.get(originalIndex));
            ++originalIndex;
        }
        while (originalIndex < slotCount) {
            unchanged[unchangedIndex++] = originalIndex++;
        }
        for (index = slotCount - 1; index >= 0; --index) {
            if (tempDrawOrder.get(index) != null) continue;
            tempDrawOrder.set(index, slots.get(unchanged[--unchangedIndex]));
        }
        return tempDrawOrder;
    }

    private static Array<SlotModel> longestIncreasingSubsequence(Array<SlotModel> items, int[] positions) {
        Array<SlotModel> result = tempSubsequence;
        result.clear();
        if (items.isEmpty()) {
            return result;
        }
        int bestEnd = 0;
        int[] lengths = tempLengths.ensureCapacity(items.size);
        int[] predecessors = tempPredecessors.ensureCapacity(items.size);
        int i;
        for (i = 0; i < items.size; ++i) {
            lengths[i] = 1;
            predecessors[i] = -1;
        }
        int other;
        for (i = 0; i < items.size; ++i) {
            for (other = i + 1; other < items.size; ++other) {
                if (positions[i] > positions[other]) continue;
                if (lengths[i] + 1 > lengths[other]) {
                    lengths[other] = lengths[i] + 1;
                    predecessors[other] = i;
                }
                if (lengths[other] <= lengths[bestEnd]) continue;
                bestEnd = other;
            }
        }
        result.size = 0;
        Object[] resultItems = result.setSize(lengths[bestEnd]);
        other = lengths[bestEnd];
        for (int j = other - 1; j >= 0; --j) {
            resultItems[j] = items.get(bestEnd);
            bestEnd = predecessors[bestEnd];
        }
        return result;
    }
}

