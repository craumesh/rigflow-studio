package com.ownProject.rigflow.editor.project;

import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class UnsavedExitDialog extends EditorDialog {
    private EditorUi editorUi;

    public UnsavedExitDialog(EditorUi editorUi, String title) {
        super(title);
        this.editorUi = editorUi;
    }

    @Override
    public void onResult(Object result) {
        this.editorUi.isExitDialogShowing = false;
        if (result.equals("cancel")) {
            return;
        }
        if (result.equals("save")) {
            this.editorUi.mainMenu.afterSaveTask = new Runnable() {
                @Override
                public void run() {
                    UndoManager.beginGroup();
                    if (UndoManager.isClean()) {
                        EditorUi.exit(0);
                    }
                }
            };
            this.editorUi.mainMenu.saveProjectButton.toggle();
        }
        if (result.equals("exit")) {
            EditorUi.exit(0);
        }
    }
}

