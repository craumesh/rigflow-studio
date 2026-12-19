package org.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.tree.TreePanel;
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

