package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.scenes.scene2d.Action;
import com.ownProject.rigflow.editor.app.RunPendingActionTask;

public final class RunPendingAction extends Action {
    public final ProgressActionDialog saveBeforeActionDialog;

    RunPendingAction(ProgressActionDialog dialog) {
        this.saveBeforeActionDialog = dialog;
    }

    @Override
    public boolean act(float delta) {
        if (this.saveBeforeActionDialog.editorUi.welcomeScreen.showing) {
            this.saveBeforeActionDialog.editorUi.welcomeScreen.hideWelcome(false, new RunPendingActionTask(this));
        } else {
            this.saveBeforeActionDialog.runnableTask.run();
            this.saveBeforeActionDialog.hide();
        }
        return true;
    }
}

