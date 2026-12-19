package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ShowDialogAtPositionTask implements Runnable {
    private EditorDialog editorDialog;
    private float dialogX;
    private float dialogY;

    public ShowDialogAtPositionTask(EditorDialog dialog, float x, float y) {
        this.editorDialog = dialog;
        this.dialogX = x;
        this.dialogY = y;
    }

    @Override
    public void run() {
        this.editorDialog.show(EditorGlobals.stage);
        this.editorDialog.setPosition(this.dialogX, this.dialogY);
    }
}

