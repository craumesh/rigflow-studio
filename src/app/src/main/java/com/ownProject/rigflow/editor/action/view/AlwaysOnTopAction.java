package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorWindow;

public final class AlwaysOnTopAction extends EditorAction {

    public AlwaysOnTopAction(boolean isAvailableOnWelcome) {
        super(isAvailableOnWelcome);
    }

    @Override
    public boolean execute() {
        EditorWindow editorWindow = Editor.window;
        editorWindow.setAlwaysOnTop(!editorWindow.isAlwaysOnTop());
        return true;
    }
}

