package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ImageCompensationAction extends EditorAction {

    public ImageCompensationAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.imagesButton.toggle();
        return true;
    }
}

