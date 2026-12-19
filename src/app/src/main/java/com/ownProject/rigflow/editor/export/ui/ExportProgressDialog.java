package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportOperation;
import com.ownProject.rigflow.editor.export.ExportProgress;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;

public final class ExportProgressDialog extends EditorDialog {
    private final ExportOperation exportOperation;
    private ExportProgress exportProgress = new ExportProgress();
    private Label messageLabel;
    private Label statusLabel;
    private Label percentLabel;
    private AnimatedProgressBar progressBar;
    ImageTextButton cancelButton;

    public ExportProgressDialog(String title, ExportOperation operation) {
        super(title, false);
        if (operation == null) {
            throw new IllegalArgumentException("plan cannot be null.");
        }
        this.exportOperation = operation;
        this.animateTitle = false;
        this.messageLabel = EditorGlobals.createLabel();
        this.messageLabel.setEllipsis(true);
        this.statusLabel = EditorGlobals.createLabel();
        this.percentLabel = EditorGlobals.createLabel();
        this.progressBar = new AnimatedProgressBar(0.0f, 1.0f, 1.0E-4f, false);
        this.cancelButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel");
        this.cancelButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                boolean disabled = true;
                cancelButton.setDisabled(disabled);
                operation.cancel();
            }
        });
        Table headerRow = EditorGlobals.rowTable(5);
        headerRow.add(this.messageLabel).fill().minWidth(0.0f).expandX();
        headerRow.add(this.percentLabel);
        Table bodyTable = this.getContentTable().pad(3.0f, 4.0f, -2.0f, 4.0f);
        Table body = bodyTable;
        bodyTable.add(headerRow).colspan(2).fill().row();
        body.add(this.progressBar).colspan(2).width(285.0f).row();
        body.add(this.statusLabel).left().padTop(-1.0f);
        body.add(this.cancelButton).right().padTop(2.0f);
        this.addListener(new InputListener() {
            @Override
            public boolean handle(Event event) {
                if (!(event instanceof InputEvent)) {
                    return false;
                }
                event.stop();
                return true;
            }
        });
    }

    @Override
    public Action getShowAction() {
        return null;
    }

    @Override
    public Action getHideAction() {
        return Actions.fadeOut(0.5f, Interpolation.fade);
    }

    @Override
    public void act(float delta) {
        this.exportOperation.fillProgress(this.exportProgress);
        this.messageLabel.setText(this.exportProgress.text);
        if (this.exportProgress.total == 0) {
            this.percentLabel.setText("");
        } else {
            this.percentLabel.setText(this.exportProgress.current + "/" + this.exportProgress.total);
        }
        this.progressBar.targetProgress = Math.max(0.14f, this.exportProgress.progress);
        AnimatedProgressBar bar = this.progressBar;
        this.statusLabel.setText(Math.round(bar.getValue() * 100.0f) + "%");
        Gdx.graphics.requestRendering();
        super.act(delta);
    }
}

