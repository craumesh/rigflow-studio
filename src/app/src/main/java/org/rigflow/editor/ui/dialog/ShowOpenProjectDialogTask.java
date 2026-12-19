package org.rigflow.editor.ui.dialog;

import org.rigflow.editor.project.OpenProjectDialog;

public final class ShowOpenProjectDialogTask implements Runnable {

    @Override
    public void run() {
        new OpenProjectDialog(true);
    }
}

