package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class KeySelectedAction extends EditorAction {

    public KeySelectedAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        UndoManager.beginGroup();
        AnimationKeyStateManager.keySelection();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
        return true;
    }
}

