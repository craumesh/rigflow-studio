package org.rigflow.editor.action.view;

import org.rigflow.editor.Editor;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorWindow;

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

