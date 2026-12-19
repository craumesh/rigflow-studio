package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ShowImagesAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.showRegionsButton.toggle();
        return true;
    }
}

