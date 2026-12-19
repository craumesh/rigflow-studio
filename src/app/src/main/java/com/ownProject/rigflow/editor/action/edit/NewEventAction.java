package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;

public final class NewEventAction extends EditorAction {

    public NewEventAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        if (skeletons.size == 1) {
            SkeletonModel skeletonModel = skeletons.first();
            EditorGlobals.tree.propertyPanels.eventsPanel.skeleton = skeletonModel;
            EditorGlobals.tree.propertyPanels.eventsPanel.eventSelectBox.setSelected(EditorGlobals.localize("Event"));
        }
        return true;
    }
}

