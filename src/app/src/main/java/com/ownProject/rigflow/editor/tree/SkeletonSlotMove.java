package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;

final class SkeletonSlotMove {
    final SkeletonModel skeletonModel;
    final Array<SlotModel> slots = new Array<>();
    final IntArray slotIndices = new IntArray();

    public SkeletonSlotMove(SkeletonModel skeleton) {
        this.skeletonModel = skeleton;
    }
}

