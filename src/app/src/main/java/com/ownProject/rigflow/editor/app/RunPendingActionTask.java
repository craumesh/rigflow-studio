package com.ownProject.rigflow.editor.app;
import com.ownProject.rigflow.editor.project.RunPendingAction;

public final class RunPendingActionTask implements Runnable {
    private RunPendingAction owner;

    public RunPendingActionTask(RunPendingAction action) {
        this.owner = action;
    }

    @Override
    public void run() {
        this.owner.saveBeforeActionDialog.runnableTask.run();
        this.owner.saveBeforeActionDialog.hide();
    }
}

