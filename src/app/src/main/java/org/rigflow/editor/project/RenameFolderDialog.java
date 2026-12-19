package org.rigflow.editor.project;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.NamedItem;
import org.rigflow.editor.model.TreeFolderModel;
import org.rigflow.editor.ui.dialog.NameInputDialog;

final class RenameFolderDialog extends NameInputDialog {
    private TreeFolderModel folder;
    private ProjectActions projectActions;

    RenameFolderDialog(ProjectActions actions, String title, String prompt, NamedItem namedItem, TreeFolderModel treeFolderModel) {
        super(title, prompt, namedItem);
        this.projectActions = actions;
        this.folder = treeFolderModel;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (!RenameFolderDialog.validateUniqueName(this, name, this.folder, EditorGlobals.localize("A folder with this name already exists.\nPlease enter a unique folder name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        this.folder.setItemName(name, true);
        this.projectActions.treePanel.rebuildSkeletonTree(this.folder.skeleton);
        EditorGlobals.ui.updateToolbar();
    }
}

