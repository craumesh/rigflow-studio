package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class WeightsPanelAutoWeightChangeListener extends ChangeListener {
    final WeightsPanel weightsPanel;

    WeightsPanelAutoWeightChangeListener(WeightsPanel panel) {
        this.weightsPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        VertexAttachmentModel attachment = this.weightsPanel.getAttachment(false);
        if (attachment instanceof MeshAttachmentModel && attachment.weighted) {
            EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Auto Weight"), EditorGlobals.localize("Calculating weights, please wait..."), true, false, new AutoWeightButtonTask(this, attachment));
        }
    }

    static final class AutoWeightButtonTask implements Runnable {
        private VertexAttachmentModel vertexAttachmentModel;
        private WeightsPanelAutoWeightChangeListener autoWeightListener;

        AutoWeightButtonTask(WeightsPanelAutoWeightChangeListener listener, VertexAttachmentModel attachment) {
            this.autoWeightListener = listener;
            this.vertexAttachmentModel = attachment;
        }

        @Override
        public void run() {
            MeshAttachmentModel mesh = (MeshAttachmentModel)this.vertexAttachmentModel;
            UndoManager.beginGroup();
            this.autoWeightListener.weightsPanel.computeAutoWeights(mesh, mesh.isLinkedMesh() ? mesh.parentMesh : mesh, true);
        }
    }
}
