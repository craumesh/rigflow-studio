package com.ownProject.rigflow.editor.mesh;

import com.ownProject.rigflow.editor.mesh.weights.RemoveWeightsDialog;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;

public final class RemoveWeightsConfirmCallback implements ToggleCallback {
    final RemoveWeightsDialog owner;

    public RemoveWeightsConfirmCallback(RemoveWeightsDialog owner) {
        this.owner = owner;
    }

    @Override
    public void onToggle(boolean confirmed) {
        if (confirmed) {
            this.owner.vertexAttachmentModel.clearWeights();
        }
        this.owner.toggleCallback.onToggle(confirmed);
    }
}

