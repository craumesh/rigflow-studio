package org.rigflow.editor.mesh;

import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.model.MeshAttachmentModel;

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

