package com.ownProject.rigflow.editor.mesh.weights;

import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class WeightsPruneConfirmDialog extends EditorDialog {
    private int undoRecordId;
    private NumericSlider thresholdSlider;
    private NumericSlider maxBonesSlider;

    WeightsPruneConfirmDialog(String title, int undoRecordId, NumericSlider thresholdSlider, NumericSlider maxBonesSlider) {
        super(title);
        this.undoRecordId = undoRecordId;
        this.thresholdSlider = thresholdSlider;
        this.maxBonesSlider = maxBonesSlider;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            UndoManager.rollbackTo(this.undoRecordId);
        } else {
            WeightsPanel.pruneThreshold = this.thresholdSlider.value;
            WeightsPanel.pruneMaxWeights = (int)this.maxBonesSlider.value;
        }
        UndoManager.setUnlimitedHistory(true);
    }
}

