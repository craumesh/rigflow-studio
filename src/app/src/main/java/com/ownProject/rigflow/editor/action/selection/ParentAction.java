package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class ParentAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
        if (itemTreeNode != null && itemTreeNode.getParent() != null) {
            EditorGlobals.tree.selectNode((ItemTreeNode)itemTreeNode.getParent(), true);
            return true;
        }
        return false;
    }
}

