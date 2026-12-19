package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class RefreshDopesheetAction extends EditorAction {

    public RefreshDopesheetAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.refreshButton.toggle();
        return true;
    }
}

