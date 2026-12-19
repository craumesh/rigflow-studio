package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import java.util.LinkedList;

public final class ChildBoneAction extends EditorAction {

    @Override
    public boolean execute() {
        BoneModel selected = BoneNavigationSupport.resolveSelectedBone();
        if (selected != null) {
            Array<BoneModel> children = selected.getChildren();
            if (children.isEmpty()) {
                return false;
            }
            TreePanel tree = EditorGlobals.tree;
            if (tree.selectItem(children.first(), true)) {
                EditorGlobals.tree.refreshTree();
            } else {
                EditorGlobals.editor.selectionMgr.addFirst(children.first());
                EditorGlobals.tree.selectOnly(null);
            }
            return true;
        }
        ItemTreeNode selectedNode = EditorGlobals.tree.uiSelection.first();
        if (selectedNode != null) {
            LinkedList<ItemTreeNode> queue = new LinkedList<>();
            queue.add(selectedNode);
            while (!queue.isEmpty()) {
                ItemTreeNode node = queue.remove(0);
                if (node.getValue() instanceof BoneModel) {
                    EditorGlobals.tree.selectNode(node, true);
                    EditorGlobals.tree.refreshTree();
                    return true;
                }
                for (Object child : node.getChildren()) {
                    queue.add((ItemTreeNode)child);
                }
            }
        }
        return false;
    }
}

