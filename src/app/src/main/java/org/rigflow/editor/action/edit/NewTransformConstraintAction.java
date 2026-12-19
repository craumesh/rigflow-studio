package org.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.TreeFolderNodeModel;

public final class NewTransformConstraintAction extends EditorAction {

    public NewTransformConstraintAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        if (skeletons.size == 1) {
            TreeFolderNodeModel constraintsFolder = skeletons.first().constraintsNode;
            EditorGlobals.tree.selectItem(constraintsFolder, true);
            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.newConstraintSelectBox.setSelected(EditorGlobals.localize("Transform Constraint"));
        }
        return true;
    }
}

