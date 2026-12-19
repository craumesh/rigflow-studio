package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

