package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class CollapseAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
        if (itemTreeNode != null) {
            if (itemTreeNode.hasChildren()) {
                itemTreeNode.setExpanded(false);
            } else {
                ItemTreeNode parent = (ItemTreeNode)itemTreeNode.getParent();
                parent.setExpanded(false);
                EditorGlobals.tree.selectNode((ItemTreeNode)itemTreeNode.getParent(), true);
            }
            return true;
        }
        return false;
    }
}

