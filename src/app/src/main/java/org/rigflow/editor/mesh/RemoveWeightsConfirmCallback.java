package org.rigflow.editor.mesh;

import org.rigflow.editor.mesh.weights.RemoveWeightsDialog;
import org.rigflow.editor.ui.widget.ToggleCallback;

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

