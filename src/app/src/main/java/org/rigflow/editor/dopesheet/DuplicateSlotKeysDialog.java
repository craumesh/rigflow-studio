package org.rigflow.editor.dopesheet;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.undo.UndoManager;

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

