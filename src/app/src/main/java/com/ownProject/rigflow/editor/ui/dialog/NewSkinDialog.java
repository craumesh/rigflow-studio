package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewSkinDialog extends NameInputDialog {
    private TreeFolderModel folder;
    private SkeletonModel skeleton;
    private ProjectActions projectActions;

    public NewSkinDialog(ProjectActions actions, String title, String message, NamedItem namedItem, TreeFolderModel treeFolderModel, SkeletonModel skeletonModel) {
        super(title, message, namedItem);
        this.projectActions = actions;
        this.folder = treeFolderModel;
        this.skeleton = skeletonModel;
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
        if (this.containsSlash(this, name)) {
            return;
        }
        if (name.equalsIgnoreCase("default")) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), EditorGlobals.localize("The skin name \"default\" is reserved.\nPlease enter a different name."), this);
            return;
        }
        if (!NewSkinDialog.validateUniqueNameIn(this, name, null, this.folder.items, EditorGlobals.localize("A skin with this name already exists.\nPlease enter a unique skin name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        UndoManager.beginAndRecord(this.skeleton.skins);
        SkinModel skinModel = new SkinModel();
        skinModel.skeleton = this.skeleton;
        skinModel.name = name;
        UndoManager.record(this.skeleton.skins);
        this.skeleton.skins.add(skinModel);
        this.folder.addItem(skinModel, false);
        EditorGlobals.refreshItemName(skinModel);
        skinModel.skeleton.setSkinActive(skinModel, true, true);
        EditorGlobals.editor.invalidateActiveSkinSkeleton();
        this.projectActions.treePanel.rebuildSkeletonTree(this.skeleton);
        this.projectActions.treePanel.selectItem(skinModel, true);
        EditorGlobals.ui.updateToolbar();
    }
}

