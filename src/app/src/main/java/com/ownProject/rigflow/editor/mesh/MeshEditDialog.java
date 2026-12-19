package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Interpolation.PowOut;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.MoveToAction;
import com.badlogic.gdx.scenes.scene2d.actions.SizeToAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.trace.MeshTracePanel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.FloatingDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshEditDialog extends FloatingDialog {
    public MeshAttachmentModel meshAttachmentModel;
    public MeshEditMode meshEditMode;
    public final MeshEditToolbar meshEditToolbar = new MeshEditToolbar(this);
    public final MeshTracePanel meshTracePanel = new MeshTracePanel(this);
    private Cell contentCell;
    public MeshEditSubPanel currentPanel;
    MeshEditSubPanel previousPanel;

    public MeshEditDialog(ImageTextButton toggleButton) {
        super(EditorGlobals.localize("Edit Mesh"), toggleButton);
        this.titleCell.getTable().padLeft(4.0f);
        this.padLeft(11.0f).padBottom(14.0f).padRight(8.0f);
        this.contentCell = this.add().top().grow().pad(2.0f, 3.0f, 0.0f, 3.0f);
    }

    private void showPanel(MeshEditSubPanel panel) {
        if (panel == this.currentPanel) {
            return;
        }
        this.hidePanel(this.previousPanel);
        this.hidePanel(this.currentPanel);
        this.contentCell.setActor(panel);
        this.currentPanel = panel;
        this.setLayoutEnabled(true);
        if (this.currentPanel != null) {
            this.currentPanel.setTouchable(Touchable.childrenOnly);
            this.currentPanel.onShow();
        }
        this.pack();
    }

    private void hidePanel(MeshEditSubPanel panel) {
        if (panel == null) {
            return;
        }
        panel.clearActions();
        panel.remove();
        if (panel == this.currentPanel) {
            panel.onHide();
        }
        panel.onCancel();
    }

    public void slideToPanel(MeshEditSubPanel panel, boolean slideBack) {
        if (panel == this.currentPanel) {
            return;
        }
        this.clearActions();
        this.hidePanel(this.previousPanel);
        if (this.currentPanel != null) {
            this.currentPanel.clearActions();
        }
        this.previousPanel = this.currentPanel;
        this.currentPanel = panel;
        this.contentCell.setActor(this.currentPanel);
        this.setLayoutEnabled(true);
        float newWidth = this.getPrefWidth();
        float newHeight = this.getPrefHeight();
        float oldWidth = this.getWidth();
        float oldHeight = this.getHeight();
        float duration = EditorGlobals.advancedPrefs.animations ? 0.6f : 0.0f;
        if (this.previousPanel != null) {
            this.addActor(this.previousPanel);
            MoveToAction moveToAction = slideBack ? Actions.moveTo(newWidth, this.previousPanel.getY(), duration, Interpolation.pow2Out) : Actions.moveTo(-this.previousPanel.getWidth(), this.previousPanel.getY(), duration, Interpolation.pow2Out);
            this.previousPanel.addAction(Actions.sequence(moveToAction, new Action() {
                @Override
                public boolean act(float delta) {
                    ((MeshEditSubPanel)this.getActor()).onCancel();
                    previousPanel = null;
                    return true;
                }
            }, Actions.removeActor()));
            this.previousPanel.setTouchable(Touchable.disabled);
            this.previousPanel.onHide();
        }
        this.setSize(newWidth, newHeight);
        this.validate();
        float targetX = this.currentPanel.getX();
        if (slideBack) {
            this.currentPanel.setX(-this.currentPanel.getWidth());
        } else {
            this.currentPanel.setX(oldWidth);
        }
        this.currentPanel.addAction(Actions.moveTo(targetX, this.currentPanel.getY(), duration, Interpolation.pow2Out));
        this.currentPanel.setTouchable(Touchable.childrenOnly);
        this.currentPanel.act(0.0f);
        this.currentPanel.validate();
        this.currentPanel.onShow();
        this.setLayoutEnabled(false);
        this.addAction(Actions.sequence(Actions.delay(duration), Actions.layout(true)));
        this.setSize(oldWidth, oldHeight);
        RoundedSizeToAction resizeAction = new RoundedSizeToAction();
        resizeAction.setSize(newWidth, newHeight);
        newHeight = EditorGlobals.advancedPrefs.animations ? 0.39600003f : 0.0f;
        resizeAction.setDuration(newHeight);
        PowOut powOutInterpolation = Interpolation.pow2Out;
        resizeAction.setInterpolation(powOutInterpolation);
        this.addAction(resizeAction);
    }

    @Override
    public void openDialog() {
        this.showPanel(this.meshEditToolbar);
        super.openDialog();
    }

    @Override
    public void closeDialog() {
        if (this.currentPanel == this.meshTracePanel) {
            this.meshTracePanel.rollbackChanges();
        }
        super.closeDialog();
    }

    @Override
    protected void onClosed() {
        this.showPanel((MeshEditSubPanel)null);
    }

    public boolean isEditingDeformed() {
        return this.currentPanel == this.meshEditToolbar && this.meshEditToolbar.deformedCheckBox.isChecked() && this.meshEditMode.selectionBox != this.meshEditMode.newHullSelectionBox && this.meshEditMode.savedSelectionBox != this.meshEditMode.newHullSelectionBox;
    }

    public boolean isNotEditingDeformed() {
        return !this.isEditingDeformed();
    }

    public void deleteSelectedVertices() {
        UndoManager.beginGroup();
        this.meshEditMode.deleteSelectionBox.activeTarget = this.meshAttachmentModel;
        IntArray selectedVertices = new IntArray();
        int selectedCount = this.meshEditMode.selectedVertices.size;
        for (int j = 0; j < selectedCount; ++j) {
            selectedVertices.add(this.meshEditMode.selectedVertices.get(j).vertexIndex);
        }
        this.meshEditMode.deleteSelectionBox.deleteVertices(selectedVertices);
        this.meshEditMode.deleteSelectionBox.updateMesh();
        this.meshEditMode.clear();
        UndoManager.commitGroup();
    }

    static final class RoundedSizeToAction extends SizeToAction {

        @Override
        public void update(float percent) {
            super.update(percent);
            this.getTarget().setSize(Math.round(this.getTarget().getWidth()), Math.round(this.getTarget().getHeight()));
        }
    }
}
