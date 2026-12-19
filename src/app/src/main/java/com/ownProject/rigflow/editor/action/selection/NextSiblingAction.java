package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class NextSiblingAction extends EditorAction {

    @Override
    public boolean execute() {
        ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
        if (itemTreeNode != null) {
            if (itemTreeNode.getParent() != null) {
                ItemTreeNode parent = (ItemTreeNode)itemTreeNode.getParent();
                Array<ItemTreeNode> children = parent.getChildren();
                int index = children.indexOf(itemTreeNode, true);
                if (++index >= children.size) {
                    index = 0;
                }
                ItemTreeNode nextNode = children.get(index);
                EditorGlobals.tree.selectNode(nextNode, true);
                return true;
            }
        }
        return false;
    }
}

