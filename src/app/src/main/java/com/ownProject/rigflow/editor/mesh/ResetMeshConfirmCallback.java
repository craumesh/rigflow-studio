package com.ownProject.rigflow.editor.mesh;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;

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

