package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.mode.KeyOffsetMode;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class WeightsPanelPruneButtonListener extends ChangeListener {
    final WeightsPanel weightsPanel;

    WeightsPanelPruneButtonListener(WeightsPanel panel) {
        this.weightsPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        UndoManager.beginGroup();
        UndoManager.setUnlimitedHistory(false);
        int undoRecordId = UndoManager.getLatestRecordId();
        NumericSlider thresholdSlider = new NumericSlider("threshold", 0.01f, 66.0f, 0.01f);
        thresholdSlider.setValue(WeightsPanel.pruneThreshold);
        new EditorTooltip(thresholdSlider, EditorGlobals.localizeTooltip("Weights under this threshold will be removed."));
        NumericSlider maxBonesSlider = new NumericSlider("bones", 2.0f, 8.0f, 1.0f);
        maxBonesSlider.setValue(WeightsPanel.pruneMaxWeights);
        maxBonesSlider.isIntegerOnly = true;
        maxBonesSlider.clampToSliderMax = false;
        maxBonesSlider.maxValue = 999.0f;
        new EditorTooltip(maxBonesSlider, EditorGlobals.localizeTooltip("The maximum number of bones a vertex can be influenced by."));
        Label removedCountLabel = EditorGlobals.createLabel("");
        PruneSlidersChangeListener pruneListener = new PruneSlidersChangeListener(this, undoRecordId, thresholdSlider, maxBonesSlider, removedCountLabel);
        thresholdSlider.addListener(pruneListener);
        maxBonesSlider.addListener(pruneListener);
        pruneListener.changed(null, null);
        WeightsPruneConfirmDialog dialog = new WeightsPruneConfirmDialog(EditorGlobals.localize("Prune"), undoRecordId, thresholdSlider, maxBonesSlider);
        dialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        dialog.dimsBackground = false;
        Table contentTable = dialog.getContentTable();
        contentTable.defaults().right();
        contentTable.add(EditorGlobals.localize("Bones:"));
        contentTable.add(maxBonesSlider).row();
        contentTable.add(EditorGlobals.localize("Threshold:"));
        contentTable.add(thresholdSlider).row();
        contentTable.add();
        contentTable.add(removedCountLabel).left();
        dialog.show(EditorGlobals.stage);
    }

    static final class PruneSlidersChangeListener extends ChangeListener {
        private int undoRecordId;
        private NumericSlider thresholdSlider;
        private NumericSlider maxBonesSlider;
        private Label removedCountLabel;
        private WeightsPanelPruneButtonListener pruneListener;

        PruneSlidersChangeListener(WeightsPanelPruneButtonListener pruneListener, int undoRecordId, NumericSlider thresholdSlider, NumericSlider maxBonesSlider, Label removedCountLabel) {
            this.pruneListener = pruneListener;
            this.undoRecordId = undoRecordId;
            this.thresholdSlider = thresholdSlider;
            this.maxBonesSlider = maxBonesSlider;
            this.removedCountLabel = removedCountLabel;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            int maxBones = (int)this.maxBonesSlider.value;
            float threshold = this.thresholdSlider.value / 100.0f;
            int undoRecordId = this.undoRecordId;
            WeightsPanel weightsPanel = this.pruneListener.weightsPanel;
            UndoManager.rollbackTo(undoRecordId);
            int removedCount = 0;
            Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
            int selectedCount = EditorGlobals.actions.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                Object attachment = selectedItems[j];
                if (!(attachment instanceof VertexAttachmentModel)) continue;
                VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                IntArray targetVertices = weightsPanel.getTargetVertices(vertexAttachmentModel);
                Array singleBoneList = Array.with(new Object[]{null});
                int vertexCount = targetVertices.size;
                for (int k = 0; k < vertexCount; ++k) {
                    int vertexIndex = targetVertices.get(k);
                    FloatArray weights = vertexAttachmentModel.weights.weights.get(vertexIndex >> 1).floatItems;
                    int weightCount = weights.size;
                    float[] weightItems = weights.items;
                    int nonZeroCount = 0;
                    for (int boneIndex = 0; boneIndex < weightCount; ++boneIndex) {
                        if (weightItems[boneIndex] == 0.0f) continue;
                        ++nonZeroCount;
                    }
                    while (nonZeroCount > maxBones) {
                        int boneIndex = 0;
                        float minWeight = Float.MAX_VALUE;
                        for (int searchIndex = 0; searchIndex < weightCount; ++searchIndex) {
                            float weight = weightItems[searchIndex];
                            if (!(weight > 0.0f) || !(weight < minWeight)) continue;
                            minWeight = weight;
                            boneIndex = searchIndex;
                        }
                        UndoManager.record(weights);
                        singleBoneList.set(0, vertexAttachmentModel.weights.bones.get(boneIndex));
                        vertexAttachmentModel.weights.adjustVertexWeights(weights, 0, singleBoneList, vertexIndex, 0.0f, KeyOffsetMode.absolute, 0.0f, true);
                        ++removedCount;
                        --weightCount;
                        --nonZeroCount;
                    }
                    for (int boneIndex = 0; boneIndex < weightCount; ++boneIndex) {
                        float weight = weightItems[boneIndex];
                        if (!(weight > 0.0f) || !(weight < threshold)) continue;
                        UndoManager.record(weights);
                        singleBoneList.set(0, vertexAttachmentModel.weights.bones.get(boneIndex));
                        vertexAttachmentModel.weights.adjustVertexWeights(weights, 0, singleBoneList, vertexIndex, 0.0f, KeyOffsetMode.absolute, 0.0f, true);
                        ++removedCount;
                    }
                }
                if (!(vertexAttachmentModel instanceof MeshAttachmentModel)) continue;
                ((MeshAttachmentModel)vertexAttachmentModel).updateTriangleOrder();
            }
            int totalRemoved = removedCount;
            if (totalRemoved == 1) {
                this.removedCountLabel.setText(EditorGlobals.localizeFormat("%1 weight removed.", totalRemoved));
            } else {
                this.removedCountLabel.setText(EditorGlobals.localizeFormat("%1 weights removed.", totalRemoved));
            }
        }
    }
}
