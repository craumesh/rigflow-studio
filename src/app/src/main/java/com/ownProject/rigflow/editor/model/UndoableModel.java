package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public interface UndoableModel {
    ItemTreeNode getItemTreeNode(boolean requireInTree);

    void setItemTreeNode(ItemTreeNode itemTreeNode);
}

