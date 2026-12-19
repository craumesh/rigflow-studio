package org.rigflow.editor.project;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.EventModel;
import org.rigflow.editor.model.NamedItem;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.TreeFolderModel;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.ui.dialog.NameInputDialog;
import org.rigflow.editor.undo.UndoManager;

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

