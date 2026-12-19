package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.ItemTreeNode;

public final class ExpandAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
        if (itemTreeNode != null && itemTreeNode.hasChildren()) {
            itemTreeNode.setExpanded(true);
            return true;
        }
        return false;
    }
}

