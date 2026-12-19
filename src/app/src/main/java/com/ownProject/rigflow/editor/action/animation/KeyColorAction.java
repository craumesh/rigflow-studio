package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.slot.MultiSlotEditPanel;
import com.ownProject.rigflow.editor.properties.slot.SlotEditPanel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class KeyColorAction extends EditorAction {

    public KeyColorAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
        if (treePropertyContainer instanceof SlotEditPanel) {
            ((SlotEditPanel)treePropertyContainer).keyNoneButton.toggle();
            return true;
        }
        if (treePropertyContainer instanceof MultiSlotEditPanel) {
            ((MultiSlotEditPanel)treePropertyContainer).keyNoneButton.toggle();
            return true;
        }
        boolean keyedAny = false;
        Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
        int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            Object item = selectedItems[j];
            SlotModel targetSlot = SelectionBox.findSlot(item);
            if (targetSlot == null) {
                BoneModel bone = SelectionBox.resolveBone(item);
                if (bone != null) {
                    int slotCount = bone.skeleton.slots.size;
                    for (int k = 0; k < slotCount; ++k) {
                        SlotModel slot = bone.skeleton.slots.get(k);
                        if (slot.bone != bone) continue;
                        if (targetSlot != null) {
                            // the bone has more than one slot: there is no single slot to key
                            targetSlot = null;
                            break;
                        }
                        targetSlot = slot;
                    }
                }
            }
            if (targetSlot == null) continue;
            UndoManager.beginGroup();
            AnimationKeyStateManager.keySlotColor(targetSlot);
            keyedAny = true;
        }
        return keyedAny;
    }
}

