package com.ownProject.rigflow.editor.properties.bone;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class DuplicateBoneDialog extends EditorDialog {
    private BoneEditPanel boneEditPanel;

    DuplicateBoneDialog(BoneEditPanel panel, String title) {
        super(title);
        this.boneEditPanel = panel;
    }

    @Override
    public void onResult(Object result) {
        UndoManager.beginGroup();
        BoneModel boneModel = (BoneModel)this.boneEditPanel.boneModel.duplicate((Boolean)result);
        EditorGlobals.tree.rebuildSkeletonTree(this.boneEditPanel.boneModel.skeleton);
        EditorGlobals.tree.selectItem(boneModel, true);
        EditorGlobals.tree.refreshTree();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }
}

