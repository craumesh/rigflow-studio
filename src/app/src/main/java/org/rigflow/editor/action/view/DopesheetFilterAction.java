package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class DopesheetFilterAction extends EditorAction {

    public DopesheetFilterAction(int value) {
        super(value);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.toggle();
        return true;
    }
}

