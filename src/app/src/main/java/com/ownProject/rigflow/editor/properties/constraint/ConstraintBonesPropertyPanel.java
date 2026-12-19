package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;

public final class ConstraintBonesPropertyPanel extends PropertyPanelBase {
    private Array<TreeFolderModel> folders = new Array<>();

    public ConstraintBonesPropertyPanel() {
        this.duplicateButton.setDisabled(true);
        this.padBottom(0.0f);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteFolders();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.folders).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.label.setText(nodes.size + " " + EditorGlobals.localize("Folders"));
        this.folders.clear();
        TreeFolderModel folder = null;
        for (ItemTreeNode itemTreeNode : nodes) {
            folder = (TreeFolderModel)itemTreeNode.getValue();
            this.folders.add(folder);
        }
    }
}

