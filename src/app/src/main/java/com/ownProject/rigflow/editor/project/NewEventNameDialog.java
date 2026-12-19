package com.ownProject.rigflow.editor.project;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class NewEventNameDialog extends NameInputDialog {
    private TreeFolderModel parentFolder;
    private SkeletonModel skeleton;
    private ProjectActions projectActions;

    NewEventNameDialog(ProjectActions actions, String title, String prompt, NamedItem namedItem, TreeFolderModel treeFolderModel, SkeletonModel skeletonModel) {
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
        if (!NewEventNameDialog.validateUniqueNameIn(this, name, null, this.parentFolder.items, EditorGlobals.localize("An event with this name already exists.\nPlease enter a unique event name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        UndoManager.beginAndRecord(this.skeleton.events);
        EventModel event = new EventModel();
        event.skeleton = this.skeleton;
        event.name = name;
        this.skeleton.events.add(event);
        this.parentFolder.addItem(event, false);
        EditorGlobals.refreshItemName(event);
        this.projectActions.treePanel.rebuildSkeletonTree(this.skeleton);
        ItemTreeNode itemTreeNode = this.projectActions.selectionHistory.findNode(event);
        if (itemTreeNode != null) {
            itemTreeNode.expandTo();
        }
        EditorGlobals.ui.updateToolbar();
    }
}

