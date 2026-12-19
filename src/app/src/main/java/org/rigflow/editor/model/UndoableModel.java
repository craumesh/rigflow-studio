package org.rigflow.editor.model;

import org.rigflow.editor.tree.ItemTreeNode;

public interface UndoableModel {
    ItemTreeNode getItemTreeNode(boolean requireInTree);

    void setItemTreeNode(ItemTreeNode itemTreeNode);
}

