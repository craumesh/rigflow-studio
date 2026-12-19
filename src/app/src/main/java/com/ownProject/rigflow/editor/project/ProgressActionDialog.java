package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;

public final class ProgressActionDialog extends EditorDialog {
    public final Runnable runnableTask;
    private boolean isInstant;
    final EditorUi editorUi;

    public ProgressActionDialog(EditorUi ui, String title, boolean hasButtons, Runnable task, boolean instant) {
        super(title, hasButtons);
        this.editorUi = ui;
        this.runnableTask = task;
        this.isInstant = instant;
    }

    @Override
    public Action getShowAction() {
        RunPendingAction runAction = new RunPendingAction(this);
        return this.isInstant ? Actions.sequence(Actions.delay(0.0f), runAction) : Actions.sequence(super.getShowAction(), runAction);
    }

    @Override
    public Action getHideAction() {
        return this.isInstant ? Actions.fadeOut(0.075f, Interpolation.fade) : super.getHideAction();
    }
}

