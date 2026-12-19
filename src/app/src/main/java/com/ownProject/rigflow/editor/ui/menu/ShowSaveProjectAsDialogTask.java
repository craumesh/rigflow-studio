package com.ownProject.rigflow.editor.ui.menu;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;

final class ShowSaveProjectAsDialogTask implements Runnable {
    final SaveProjectAsListener saveAsListener;
    private final Runnable afterSaveTask;

    ShowSaveProjectAsDialogTask(SaveProjectAsListener saveAsListener, Runnable afterSaveTask) {
        this.saveAsListener = saveAsListener;
        this.afterSaveTask = afterSaveTask;
    }

    @Override
    public void run() {
        new SaveProjectAsDialog(this, this.afterSaveTask, EditorGlobals.localize("Save Project"), null, "Rigflow Project", new String[]{"rigflow"}, RecentPathType.projectFile, null, false, false, null, false);
    }
}

