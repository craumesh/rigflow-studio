package com.ownProject.rigflow.editor.project;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class NewFolderNameDialog extends NameInputDialog {
    private SkeletonModel skeleton;
    private TreeFolderModel parentFolder;
    private HierarchyModel[] targetChildren;
    private ProjectActions projectActions;

    NewFolderNameDialog(ProjectActions actions, String title, String prompt, NamedItem namedItem, SkeletonModel skeletonModel, TreeFolderModel parent, HierarchyModel[] childItems) {
        super(title, prompt, namedItem);
        this.projectActions = actions;
        this.skeleton = skeletonModel;
        this.parentFolder = parent;
        this.targetChildren = childItems;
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
        super.onResult(result);
    }

    @Override
    public void applyName(String inputName) {
        UndoManager.beginGroup();
        TreeFolderModel treeFolderModel = new TreeFolderModel(inputName, this.skeleton, this.parentFolder);
        this.parentFolder.addFolder(treeFolderModel);
        for (HierarchyModel child : this.targetChildren) {
            treeFolderModel.addItem(child, true);
        }
        this.projectActions.treePanel.rebuildSkeletonTree(this.skeleton);
        if (this.targetChildren.length == 0) {
            this.projectActions.treePanel.selectItem(treeFolderModel, true);
        } else {
            this.projectActions.treePanel.saveAndSyncSelection();
            ItemTreeNode itemTreeNode = this.projectActions.selectionHistory.findNode(treeFolderModel);
            for (HierarchyModel child : this.targetChildren) {
                treeFolderModel.addItem(child, true);
                if (itemTreeNode == null) continue;
                ItemTreeNode childNode = itemTreeNode.findNode((UndoableModel)child);
                if (childNode == null) continue;
                this.projectActions.treePanel.addSelectedNode(childNode);
            }
            this.projectActions.treePanel.syncSelectionState();
        }
        this.projectActions.treePanel.expandToSelection();
        EditorGlobals.ui.updateToolbar();
        EditorGlobals.editor.updateSkeleton(this.skeleton);
    }
}

