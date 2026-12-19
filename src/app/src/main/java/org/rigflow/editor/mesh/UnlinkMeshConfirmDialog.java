package org.rigflow.editor.mesh;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.ui.dialog.EditorDialog;

public final class UnlinkMeshConfirmDialog extends EditorDialog {
    private MeshAttachmentModel meshAttachmentModel;

    public UnlinkMeshConfirmDialog(String title, MeshAttachmentModel mesh) {
        super(title);
        this.meshAttachmentModel = mesh;
    }

    @Override
    public void onResult(Object choice) {
        if ((Boolean)choice) {
            MeshAttachmentModel.copyDeformTimelines(this.meshAttachmentModel.parentMesh, this.meshAttachmentModel);
        }
        this.meshAttachmentModel.unlinkFromParent();
        EditorGlobals.tree.rebuildSkeletonTree(this.meshAttachmentModel.getActiveSkeleton());
        EditorGlobals.tree.syncSelectionState();
    }
}

