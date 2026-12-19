package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.hotkey.HotkeyTooltip;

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

