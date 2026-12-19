package com.ownProject.rigflow.editor.mesh.weights;

import com.ownProject.rigflow.editor.mesh.RemoveWeightsConfirmCallback;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;

public final class RemoveWeightsDialog extends EditorDialog {
    public final ToggleCallback toggleCallback;
    public final VertexAttachmentModel vertexAttachmentModel;

    public RemoveWeightsDialog(String title, ToggleCallback toggleCallback, VertexAttachmentModel vertexAttachmentModel) {
        super(title);
        this.toggleCallback = toggleCallback;
        this.vertexAttachmentModel = vertexAttachmentModel;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            this.toggleCallback.onToggle(false);
            return;
        }
        VertexAttachmentModel.confirmRemoveDeformKeys(this.vertexAttachmentModel, new RemoveWeightsConfirmCallback(this));
    }
}

