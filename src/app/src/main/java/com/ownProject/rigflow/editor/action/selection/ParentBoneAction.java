package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class ParentBoneAction extends EditorAction {

    @Override
    public boolean execute() {
        BoneModel boneModel = BoneNavigationSupport.resolveSelectedBone();
        if (boneModel != null) {
            if (boneModel.parent == null) {
                return false;
            }
            if (EditorGlobals.tree.selectItem(boneModel.parent, true)) {
                EditorGlobals.tree.refreshTree();
            } else {
                EditorGlobals.editor.selectionMgr.addFirst(boneModel.parent);
                EditorGlobals.tree.selectOnly(null);
            }
            return true;
        }
        ItemTreeNode node = EditorGlobals.tree.uiSelection.first();
        while (node != null) {
            if (node.getValue() instanceof BoneModel) {
                EditorGlobals.tree.selectNode(node, true);
                EditorGlobals.tree.refreshTree();
                return true;
            }
            node = (ItemTreeNode)node.getParent();
        }
        return false;
    }
}

