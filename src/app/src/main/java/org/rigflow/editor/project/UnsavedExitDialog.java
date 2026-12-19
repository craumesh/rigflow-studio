package org.rigflow.editor.project;

import org.rigflow.editor.ui.EditorUi;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.undo.UndoManager;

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

