package org.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.ItemTreeNode;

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

