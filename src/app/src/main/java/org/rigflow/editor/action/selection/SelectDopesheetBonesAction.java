package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SelectDopesheetBonesAction extends EditorAction {

    public SelectDopesheetBonesAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.selectBonesButton.toggle();
        return true;
    }
}

