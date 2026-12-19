package com.ownProject.rigflow.editor.project;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class NewAnimationNameDialog extends NameInputDialog {
    private TreeFolderModel parentFolder;
    private SkeletonModel skeleton;
    private ProjectActions projectActions;

    NewAnimationNameDialog(ProjectActions actions, String title, String prompt, NamedItem namedItem, TreeFolderModel treeFolderModel, SkeletonModel skeletonModel) {
        super(title, prompt, namedItem);
        this.projectActions = actions;
        this.parentFolder = treeFolderModel;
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
        if (!NewAnimationNameDialog.validateUniqueNameIn(this, name, null, this.parentFolder.items, EditorGlobals.localize("An animation with this name already exists.\nPlease enter a unique animation name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String inputName) {
        UndoManager.beginAndRecord(this.skeleton.animations);
        AnimationModel animation = new AnimationModel();
        animation.skeleton = this.skeleton;
        animation.name = inputName;
        animation.loopEnabled = EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked();
        this.skeleton.animations.add(animation);
        this.parentFolder.addItem(animation, false);
        EditorGlobals.refreshItemName(animation);
        animation.setSelected(true);
        EditorGlobals.editor.invalidateActiveSkeleton();
        this.projectActions.treePanel.rebuildSkeletonTree(this.skeleton);
        this.projectActions.treePanel.selectItem(animation, true);
        EditorGlobals.ui.updateToolbar();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.editor.updateSkeleton(this.skeleton);
    }
}

