package org.rigflow.editor.mesh;

import org.rigflow.editor.model.VertexAttachmentModel;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.ui.widget.ToggleCallback;

public final class RemoveDeformKeysDialog extends EditorDialog {
    final ToggleCallback toggleCallback;
    final VertexAttachmentModel vertexAttachmentModel;

    public RemoveDeformKeysDialog(String title, ToggleCallback callback, VertexAttachmentModel vertexAttachmentModel) {
        super(title);
        this.toggleCallback = callback;
        this.vertexAttachmentModel = vertexAttachmentModel;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            this.toggleCallback.onToggle(false);
            return;
        }
        this.vertexAttachmentModel.removeDeformKeys();
        this.toggleCallback.onToggle(true);
    }
}

