package com.ownProject.rigflow.editor.mesh.weights;

import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.tool.mode.BindMeshBonesMode;

public final class AutoWeightOnBindTask implements Runnable {
    private BindMeshBonesMode bindMeshBonesMode;

    public AutoWeightOnBindTask(BindMeshBonesMode mode) {
        this.bindMeshBonesMode = mode;
    }

    @Override
    public void run() {
        this.bindMeshBonesMode.weightsPanel.bonesList.getSelection().clear();
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.bindMeshBonesMode.vertexAttachmentModel;
        this.bindMeshBonesMode.weightsPanel.computeAutoWeights(mesh, (mesh.isLinkedMesh() ? mesh.parentMesh : mesh), false);
    }
}

