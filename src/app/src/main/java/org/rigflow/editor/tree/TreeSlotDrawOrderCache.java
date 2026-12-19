package org.rigflow.editor.tree;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.model.SkeletonSlotLookup;

final class TreeSlotDrawOrderCache {
    Array<SkeletonSlotLookup> slotOffsets = new Array<>();
    Array<SlotModel> baselineSlots;
}

