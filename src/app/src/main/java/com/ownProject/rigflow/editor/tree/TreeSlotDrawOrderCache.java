package com.ownProject.rigflow.editor.tree;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;

final class TreeSlotDrawOrderCache {
    Array<SkeletonSlotLookup> slotOffsets = new Array<>();
    Array<SlotModel> baselineSlots;
}

