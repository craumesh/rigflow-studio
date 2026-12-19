package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;

public final class NewSkinAction extends EditorAction {

    public NewSkinAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        if (skeletons.size == 1) {
            SkeletonModel skeletonModel = skeletons.first();
            EditorGlobals.tree.propertyPanels.skinsPanel.skeletonModel = skeletonModel;
            EditorGlobals.tree.propertyPanels.skinsPanel.skinSelectBox.setSelected(EditorGlobals.localize("Skin"));
        }
        return true;
    }
}

