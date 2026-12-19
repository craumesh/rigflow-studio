package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class FullscreenAction extends EditorAction {

    public FullscreenAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.titleBarPanel.windowFullButton.toggle();
        return true;
    }
}

