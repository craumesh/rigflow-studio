package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.ItemTreeNodeLabel;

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

