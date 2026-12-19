package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public class EditorModelBase implements UndoableModel {
    public ItemTreeNode itemTreeNode;

    @Override
    public void setItemTreeNode(ItemTreeNode node) {
        this.itemTreeNode = node;
    }

    @Override
    public ItemTreeNode getItemTreeNode(boolean requireInTree) {
        if (requireInTree && (this.itemTreeNode == null || this.itemTreeNode.getTree() == null)) {
            return null;
        }
        return this.itemTreeNode;
    }
}

