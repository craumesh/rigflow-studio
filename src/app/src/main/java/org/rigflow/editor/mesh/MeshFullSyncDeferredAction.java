package org.rigflow.editor.mesh;

import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.model.MeshAttachmentModel;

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

