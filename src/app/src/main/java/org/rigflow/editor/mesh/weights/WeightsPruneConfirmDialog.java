package org.rigflow.editor.mesh.weights;

import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.ui.widget.NumericSlider;
import org.rigflow.editor.undo.UndoManager;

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

