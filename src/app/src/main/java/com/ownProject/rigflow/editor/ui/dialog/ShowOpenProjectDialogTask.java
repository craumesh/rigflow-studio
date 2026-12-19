package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.project.OpenProjectDialog;

public final class ShowOpenProjectDialogTask implements Runnable {

    @Override
    public void run() {
        new OpenProjectDialog(true);
    }
}

