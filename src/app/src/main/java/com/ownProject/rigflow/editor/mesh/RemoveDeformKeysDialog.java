package com.ownProject.rigflow.editor.mesh;

import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;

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

