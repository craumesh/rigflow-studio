package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ScaleToolAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.scaleButton.setChecked(true);
        return true;
    }
}

