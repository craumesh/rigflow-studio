package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class ChildAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode node = EditorGlobals.tree.uiSelection.first();
        if (node != null && node.hasChildren()) {
            ItemTreeNode itemTreeNode = (ItemTreeNode)node.getChildren().first();
            EditorGlobals.tree.selectNode(itemTreeNode, true);
            return true;
        }
        return false;
    }
}

