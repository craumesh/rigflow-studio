package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.ItemTreeNode;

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

