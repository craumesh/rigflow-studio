package org.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;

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

