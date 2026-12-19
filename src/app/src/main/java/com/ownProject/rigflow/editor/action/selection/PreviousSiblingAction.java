package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class PreviousSiblingAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
        if (itemTreeNode != null) {
            if (itemTreeNode.getParent() != null) {
                ItemTreeNode parent = (ItemTreeNode)itemTreeNode.getParent();
                Array<ItemTreeNode> children = parent.getChildren();
                int siblingIndex = children.indexOf(itemTreeNode, true);
                if (--siblingIndex < 0) {
                    siblingIndex = children.size - 1;
                }
                ItemTreeNode previousSibling = children.get(siblingIndex);
                EditorGlobals.tree.selectNode(previousSibling, true);
                return true;
            }
        }
        return false;
    }
}

