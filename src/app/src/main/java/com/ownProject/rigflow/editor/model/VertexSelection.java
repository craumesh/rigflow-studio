package com.ownProject.rigflow.editor.model;

public class VertexSelection {
    @ModelField(id=3001, group="animate")
    public VertexAttachmentModel vertexAttachmentModel;
    @ModelField(id=3002, group="animate")
    public int vertexIndex = -1;
    @ModelField(id=3003, group="animate")
    public int edgeIndex = -1;
    @ModelField(id=3004, group="animate")
    public float weight = 1.0f;

    public VertexSelection() {
    }

    public VertexSelection(VertexSelection other) {
        this.copyFrom(other);
    }

    public VertexSelection(VertexAttachmentModel attachment, int vertexIndex, int edgeIndex, float weight) {
        this.vertexAttachmentModel = attachment;
        this.vertexIndex = vertexIndex;
        this.edgeIndex = edgeIndex;
        this.weight = weight;
    }

    public void copyFrom(VertexSelection other) {
        this.vertexAttachmentModel = other.vertexAttachmentModel;
        this.vertexIndex = other.vertexIndex;
        this.edgeIndex = other.edgeIndex;
        this.weight = other.weight;
    }

    public boolean isValid() {
        if (this.vertexIndex != -1 && this.vertexIndex > this.vertexAttachmentModel.vertices.size - 1) {
            return false;
        }
        return this.edgeIndex == -1 || this.edgeIndex <= this.vertexAttachmentModel.edges.size - 2;
    }

    public int hashCode() {
        int result = 1;
        result = result * 31 + this.vertexIndex;
        result = result * 31 + (this.vertexAttachmentModel == null ? 0 : this.vertexAttachmentModel.hashCode());
        return result;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        VertexSelection transformState = (VertexSelection)other;
        if (this.vertexIndex != transformState.vertexIndex) {
            return false;
        }
        if (this.vertexAttachmentModel == null) {
            if (transformState.vertexAttachmentModel != null) {
                return false;
            }
        } else if (!this.vertexAttachmentModel.equals(transformState.vertexAttachmentModel)) {
            return false;
        }
        return true;
    }
}

