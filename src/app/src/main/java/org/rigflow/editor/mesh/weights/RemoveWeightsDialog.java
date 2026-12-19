package org.rigflow.editor.mesh.weights;

import org.rigflow.editor.mesh.RemoveWeightsConfirmCallback;
import org.rigflow.editor.model.VertexAttachmentModel;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.ui.widget.ToggleCallback;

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

