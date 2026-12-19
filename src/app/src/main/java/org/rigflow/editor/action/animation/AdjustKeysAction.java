package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class AdjustKeysAction extends EditorAction {

    public AdjustKeysAction(int actionContext) {
        super(actionContext);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.adjustButton.toggle();
        return true;
    }
}

