package com.ownProject.rigflow.editor.dopesheet;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.slot.SlotEditPanel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class DuplicateSlotKeysDialog extends EditorDialog {
    private SlotEditPanel slotEditPanel;

    public DuplicateSlotKeysDialog(SlotEditPanel panel, String title) {
        super(title);
        this.slotEditPanel = panel;
    }

    @Override
    public void onResult(Object result) {
        UndoManager.beginGroup();
        SlotModel slotModel = (SlotModel)this.slotEditPanel.slotModel.duplicate((Boolean)result);
        EditorGlobals.tree.rebuildSkeletonTree(slotModel.skeleton);
        EditorGlobals.tree.selectItem(slotModel, true);
        EditorGlobals.tree.refreshTree();
        EditorGlobals.ui.updateToolbar();
    }
}

