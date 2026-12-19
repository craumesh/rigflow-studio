package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;

public final class DeformKeysSnapshot {
    private final Array<Object> items = new Array<>();

    public DeformKeysSnapshot() {
    }

    public DeformKeysSnapshot(VertexAttachmentModel vertexAttachmentModel) {
        this.capture(vertexAttachmentModel);
    }

    public void capture(VertexAttachmentModel vertexAttachmentModel) {
        this.items.clear();
        for (AnimationModel animation : vertexAttachmentModel.getActiveSkeleton().animations) {
            for (AnimationKey animationKey : animation.collectDeformKeys(vertexAttachmentModel)) {
                this.items.add(animationKey);
                this.items.add(new SparseFloatArray(animationKey.deformOffsets));
            }
        }
    }

    public void restore() {
        int count = this.items.size;
        for (int j = 0; j < count; j += 2) {
            AnimationKey animationKey = (AnimationKey)this.items.get(j);
            SparseFloatArray savedOffsets = (SparseFloatArray)this.items.get(j + 1);
            animationKey.deformOffsets.copyFrom(savedOffsets);
        }
    }
}

