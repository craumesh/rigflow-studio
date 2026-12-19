package org.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;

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

