package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationKeyStateManager;
import org.rigflow.editor.undo.UndoManager;

public final class KeyDopesheetAction extends EditorAction {

    public KeyDopesheetAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return false;
        }
        UndoManager.beginGroup();
        AnimationKeyStateManager.keyVisibleTimelines();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
        return true;
    }
}

