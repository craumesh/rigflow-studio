package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ShowAllBonesSlotsAction extends EditorAction {

    @Override
    public boolean execute() {
        UndoManager.beginGroup();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.get(j);
            boolean changed = false;
            int count = skeleton.bones.size;
            int index;
            for (index = 0; index < count; ++index) {
                BoneModel bone = skeleton.bones.get(index);
                if (bone.visible) continue;
                UndoManager.record(bone);
                bone.visible = true;
                changed = true;
            }
            count = skeleton.slots.size;
            for (index = 0; index < count; ++index) {
                SlotModel slot = skeleton.slots.get(index);
                if (slot.visible) continue;
                UndoManager.record(slot);
                slot.visible = true;
                changed = true;
            }
            if (!changed) continue;
            EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        }
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.dopesheet.dopesheet.refresh();
        return true;
    }
}

