package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;

public final class NewAnimationAction extends EditorAction {

    public NewAnimationAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        if (skeletons.size == 1) {
            SkeletonModel skeleton = skeletons.first();
            EditorGlobals.tree.propertyPanels.animationsPanel.skeletonModel = skeleton;
            EditorGlobals.tree.propertyPanels.animationsPanel.animationSelectBox.setSelected(EditorGlobals.localize("Animation"));
        }
        return true;
    }
}

