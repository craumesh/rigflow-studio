package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;

public final class BoneNavigationSupport {
    private BoneNavigationSupport() {
    }

    public static BoneModel resolveSelectedBone() {
        return resolveSelectedBone(
            EditorGlobals.tree.getFirstSelectedItem(),
            EditorGlobals.editor.selectionMgr.selected.notEmpty()
                ? EditorGlobals.editor.selectionMgr.selected.orderedItems().first()
                : null);
    }

    public static BoneModel resolveSelectedBone(Object treeSelected, Object viewportSelected) {
        if (treeSelected instanceof BoneModel) {
            return (BoneModel)treeSelected;
        }
        if (viewportSelected instanceof BoneModel) {
            return (BoneModel)viewportSelected;
        }
        return null;
    }
}
