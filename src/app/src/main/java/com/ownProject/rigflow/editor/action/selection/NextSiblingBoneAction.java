package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;

public final class NextSiblingBoneAction extends EditorAction {

    @Override
    public boolean execute() {
        BoneModel boneModel = BoneNavigationSupport.resolveSelectedBone();
        if (boneModel != null) {
            if (boneModel.parent == null) {
                return false;
            }
            Array<BoneModel> siblings = boneModel.parent.getChildren();
            int index = siblings.indexOf(boneModel, true);
            if (++index >= siblings.size) {
                index = 0;
            }
            if (EditorGlobals.tree.selectItem(siblings.get(index), true)) {
                EditorGlobals.tree.refreshTree();
            } else {
                EditorGlobals.editor.selectionMgr.addFirst(siblings.get(index));
                EditorGlobals.tree.selectOnly(null);
            }
            return true;
        }
        return false;
    }
}

