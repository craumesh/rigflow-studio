package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class CurrentAction extends EditorAction {

    public CurrentAction(int value) {
        super(value);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.autoScrollButton.toggle();
        return true;
    }
}

