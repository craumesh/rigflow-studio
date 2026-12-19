package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.ItemTreeNode;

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

