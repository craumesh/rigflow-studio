package com.ownProject.rigflow.editor.mesh;

import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;

public final class SyncMeshDeferredAction extends DeferredAction {
    private MeshAttachmentModel meshAttachmentModel;

    public SyncMeshDeferredAction(boolean runOnUndo, MeshAttachmentModel mesh) {
        super(runOnUndo);
        this.meshAttachmentModel = mesh;
    }

    @Override
    public void execute() {
        this.meshAttachmentModel.updateAttachment();
        this.meshAttachmentModel.triangulate();
    }
}

