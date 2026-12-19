package org.rigflow.editor.app;
import org.rigflow.editor.project.RunPendingAction;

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

