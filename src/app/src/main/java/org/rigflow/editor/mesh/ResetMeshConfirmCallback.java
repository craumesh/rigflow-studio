package org.rigflow.editor.mesh;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationKeyStateManager;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.ui.widget.ToggleCallback;

public final class ResetMeshConfirmCallback implements ToggleCallback {
    private MeshAttachmentModel meshAttachmentModel;

    public ResetMeshConfirmCallback(MeshAttachmentModel mesh) {
        this.meshAttachmentModel = mesh;
    }

    @Override
    public void onToggle(boolean confirmed) {
        if (!confirmed) {
            return;
        }
        this.meshAttachmentModel.resetVerticesFromUvs();
        EditorGlobals.ui.updateToolbar();
        EditorGlobals.tree.refreshTree();
        AnimationKeyStateManager.scheduleAutoKey(false);
    }
}

