package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;

public final class InstantTooltipsAction extends EditorAction {

    public InstantTooltipsAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        HotkeyTooltip.showInstantly();
        EditorGlobals.ui.imagePreviewTooltip.act(9999.0f);
        return true;
    }
}

