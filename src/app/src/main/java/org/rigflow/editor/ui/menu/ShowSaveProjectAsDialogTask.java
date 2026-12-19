package org.rigflow.editor.ui.menu;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;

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

