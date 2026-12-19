package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class NewSkeletonAction extends EditorAction {

    public NewSkeletonAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.newSkeletonButton.toggle();
        return true;
    }
}

