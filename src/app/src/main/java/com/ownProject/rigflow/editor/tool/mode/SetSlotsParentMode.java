package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class SetSlotsParentMode extends BoneSelectMode {
    private Array<SlotModel> slots;
    private Table toastTable;
    private ImageTextButton actionButton;

    SetSlotsParentMode(Array<SlotModel> slotList, Table table, ImageTextButton setParentButton) {
        this.slots = slotList;
        this.toastTable = table;
        this.actionButton = setParentButton;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (!(target instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)target;
        for (SlotModel slotModel : this.slots) {
            if (slotModel.bone != boneModel) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginGroup();
        this.slots.sort(ModelComparator.slotOrderComparator);
        BoneModel boneModel = (BoneModel)target;
        Array<ItemTreeNode> previousNodes = new Array<>();
        for (SlotModel slot : this.slots) {
            previousNodes.add(EditorGlobals.selectionHistory.findNode(slot));
            EditorGlobals.tree.treeHierarchyHelper.dropItem(null, slot, boneModel, this.slots.size > 1);
        }
        EditorGlobals.tree.treeHierarchyHelper.finishDrop();
        EditorGlobals.ui.updateToolbar();
        int index = 0;
        for (SlotModel item : this.slots) {
            ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(item);
            if (itemTreeNode != null) {
                itemTreeNode.expandTo();
                ItemTreeNode previousNode = previousNodes.get(index);
                if (previousNode != null) {
                    itemTreeNode.setExpanded(previousNode.isExpanded());
                }
            }
            ++index;
        }
        return true;
    }

    @Override
    public void onFinish() {
        if (this.toastTable != null) {
            EditorGlobals.finishActions(this.toastTable);
        }
        this.actionButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Slots") + ": " + EditorGlobals.localize("Set Parent");
    }
}

