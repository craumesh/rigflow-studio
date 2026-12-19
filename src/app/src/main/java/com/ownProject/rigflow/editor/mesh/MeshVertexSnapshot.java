package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.model.DeformKeysSnapshot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentSnapshot;

public final class MeshVertexSnapshot extends VertexAttachmentSnapshot {
    public FloatArray regionUvs;
    private final Array<FloatArray> linkedMeshWeights = new Array<>(0);
    private final Array<DeformKeysSnapshot> linkedMeshKeyData = new Array<>(0);

    public MeshVertexSnapshot() {
    }

    public MeshVertexSnapshot(MeshAttachmentModel mesh) {
        this.capture(mesh);
    }

    @Override
    public void capture(VertexAttachmentModel vertexAttachmentModel) {
        super.capture(vertexAttachmentModel);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)vertexAttachmentModel;
        if (this.regionUvs == null) {
            this.regionUvs = new FloatArray(meshAttachmentModel.regionUvs);
        } else {
            this.regionUvs.size = 0;
            this.regionUvs.addAll(meshAttachmentModel.regionUvs);
        }
        this.linkedMeshWeights.clear();
        this.linkedMeshKeyData.clear();
        for (MeshAttachmentModel linkedMesh : meshAttachmentModel.linkedMeshes) {
            if (!linkedMesh.hasOwnDeform()) continue;
            this.linkedMeshWeights.add(new FloatArray(linkedMesh.weights.floatItems));
            this.linkedMeshKeyData.add(new DeformKeysSnapshot((VertexAttachmentModel)linkedMesh));
        }
    }

    @Override
    public void restore(VertexAttachmentModel vertexAttachmentModel) {
        super.restore(vertexAttachmentModel);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)vertexAttachmentModel;
        FloatArray restoredArray = meshAttachmentModel.regionUvs;
        meshAttachmentModel.regionUvs.size = 0;
        meshAttachmentModel.regionUvs.addAll(this.regionUvs);
        int linkedIndex = 0;
        for (MeshAttachmentModel mesh : meshAttachmentModel.linkedMeshes) {
            mesh.hullLength = this.hullLength;
            if (!mesh.hasOwnDeform()) continue;
            restoredArray = mesh.weights.floatItems;
            mesh.weights.floatItems.size = 0;
            mesh.weights.floatItems.addAll(this.linkedMeshWeights.get(linkedIndex));
            this.linkedMeshKeyData.get(linkedIndex).restore();
            ++linkedIndex;
        }
    }
}

