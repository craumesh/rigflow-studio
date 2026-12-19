package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;

public final class NewPathConstraintAction extends EditorAction {

    public NewPathConstraintAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        if (skeletons.size == 1) {
            TreeFolderNodeModel constraintsFolder = skeletons.first().constraintsNode;
            EditorGlobals.tree.selectItem(constraintsFolder, true);
            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.newConstraintSelectBox.setSelected(EditorGlobals.localize("Path Constraint"));
        }
        return true;
    }
}

