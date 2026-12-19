package com.ownProject.rigflow.editor.model;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;

public class VertexAttachmentSnapshot {
    public FloatArray vertices;
    public IntArray edges;
    public int hullLength;
    public WeightVertex weightVertex;
    private final DeformKeysSnapshot animationKeyData = new DeformKeysSnapshot();

    protected VertexAttachmentSnapshot() {
    }

    public void capture(VertexAttachmentModel vertexAttachmentModel) {
        if (this.vertices == null) {
            this.vertices = new FloatArray(vertexAttachmentModel.vertices);
            this.edges = new IntArray(vertexAttachmentModel.edges);
            this.weightVertex = new WeightVertex(vertexAttachmentModel.weights, vertexAttachmentModel);
        } else {
            this.vertices.size = 0;
            this.vertices.addAll(vertexAttachmentModel.vertices);
            this.edges.size = 0;
            this.edges.addAll(vertexAttachmentModel.edges);
            this.weightVertex.copyFrom(vertexAttachmentModel.weights);
        }
        this.hullLength = vertexAttachmentModel.hullLength;
        this.animationKeyData.capture(vertexAttachmentModel);
    }

    public void restore(VertexAttachmentModel vertexAttachmentModel) {
        vertexAttachmentModel.vertices.size = 0;
        vertexAttachmentModel.vertices.addAll(this.vertices);
        vertexAttachmentModel.edges.size = 0;
        vertexAttachmentModel.edges.addAll(this.edges);
        vertexAttachmentModel.weights.copyFrom(this.weightVertex);
        vertexAttachmentModel.hullLength = this.hullLength;
        this.animationKeyData.restore();
    }
}

