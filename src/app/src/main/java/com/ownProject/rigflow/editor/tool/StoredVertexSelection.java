package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.model.EditorNodeItem;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.PostLoadNormalizable;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;

public class StoredVertexSelection implements EditorNodeItem, PostLoadNormalizable {
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public IntArray legacyVertexIndices;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public Array<VertexAttachmentModel> legacyAttachments;
    @ModelField(id=4001, group="collection")
    public Array<VertexSelection> vertexStates = new Array<>();

    public StoredVertexSelection() {
    }

    public StoredVertexSelection(Array<VertexSelection> transformStates) {
        int count = transformStates.size;
        for (int j = 0; j < count; ++j) {
            this.vertexStates.add(new VertexSelection(transformStates.get(j)));
        }
    }

    @Override
    public void normalizeLoaded() {
        if (this.legacyAttachments != null) {
            int count = this.legacyAttachments.size;
            for (int j = 0; j < count; ++j) {
                this.vertexStates.add(new VertexSelection(this.legacyAttachments.get(j), this.legacyVertexIndices.get(j), -1, 1.0f));
            }
        }
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        if (this.vertexStates.isEmpty()) {
            return null;
        }
        return this.vertexStates.first().vertexAttachmentModel.getActiveSkeleton();
    }
}

