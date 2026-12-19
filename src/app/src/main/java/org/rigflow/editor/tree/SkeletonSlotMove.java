package org.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;

final class SkeletonSlotMove {
    final SkeletonModel skeletonModel;
    final Array<SlotModel> slots = new Array<>();
    final IntArray slotIndices = new IntArray();

    public SkeletonSlotMove(SkeletonModel skeleton) {
        this.skeletonModel = skeleton;
    }
}

