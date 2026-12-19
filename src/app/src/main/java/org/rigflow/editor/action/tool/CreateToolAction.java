package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class CreateToolAction extends EditorAction {

    public CreateToolAction(int index) {
        super(index);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.createButton.setChecked(true);
        return true;
    }
}

