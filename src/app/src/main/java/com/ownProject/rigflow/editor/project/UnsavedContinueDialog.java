package com.ownProject.rigflow.editor.project;

import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class UnsavedContinueDialog extends EditorDialog {
    final Runnable runnableTask;
    private EditorUi editorUi;

    public UnsavedContinueDialog(EditorUi editorUi, String title, Runnable runnable) {
        super(title);
        this.editorUi = editorUi;
        this.runnableTask = runnable;
    }

    @Override
    public void onResult(Object result) {
        if (result.equals("cancel")) {
            return;
        }
        if (result.equals("save")) {
            this.editorUi.mainMenu.afterSaveTask = new Runnable() {
                @Override
                public void run() {
                    UndoManager.beginGroup();
                    if (UndoManager.isClean()) {
                        runnableTask.run();
                    }
                }
            };
            this.editorUi.mainMenu.saveProjectButton.toggle();
        }
        if (result.equals("continue")) {
            this.runnableTask.run();
        }
    }
}

