package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.tree.ItemTreeNodeLabel;

public final class TreeUpAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode node = EditorGlobals.tree.uiSelection.first();
        if (node != null) {
            ItemTreeNode nodeAt = (ItemTreeNode)EditorGlobals.selectionHistory.getNodeAt(((ItemTreeNodeLabel)node.getActor()).getTop() + 5.0f);
            if (nodeAt != null) {
                EditorGlobals.tree.selectNode(nodeAt, true);
            }
            return true;
        }
        return false;
    }
}

