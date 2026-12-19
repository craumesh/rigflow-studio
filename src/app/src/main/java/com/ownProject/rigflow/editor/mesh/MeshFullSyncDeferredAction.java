package com.ownProject.rigflow.editor.mesh;

import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;

public final class MeshFullSyncDeferredAction extends DeferredAction {
    final MeshAttachmentModel meshAttachmentModel;

    public MeshFullSyncDeferredAction(MeshAttachmentModel mesh, boolean requiresChanges) {
        super(requiresChanges);
        this.meshAttachmentModel = mesh;
    }

    @Override
    public void execute() {
        this.meshAttachmentModel.clearTriangleEdges();
    }
}

