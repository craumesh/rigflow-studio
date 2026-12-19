package org.rigflow.editor.project;

import org.rigflow.editor.ui.dialog.EditorDialog;

public final class UnsavedCancelDialog extends EditorDialog {
    private Runnable runnableTask;

    public UnsavedCancelDialog(String title, Runnable runnable) {
        super(title);
        this.runnableTask = runnable;
    }

    @Override
    public void onResult(Object result) {
        if (result.equals("cancel")) {
            return;
        }
        this.runnableTask.run();
    }
}

