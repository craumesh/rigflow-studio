package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.math.MathUtils;

/** A polygon rotated about the origin; the rotated vertices are cached until {@link #isDirty} is set. */
public final class TransformedPolygon {
    private final float[] localVertices;
    private float[] worldVertices;
    public float rotation;
    public boolean isDirty = true;

    public TransformedPolygon(float[] vertices) {
        if (vertices.length < 6) {
            throw new IllegalArgumentException("polygons must contain at least 3 points.");
        }
        this.localVertices = vertices;
    }

    public float[] getTransformedVertices() {
        if (!this.isDirty) {
            return this.worldVertices;
        }
        this.isDirty = false;
        float[] localVerts = this.localVertices;
        if (this.worldVertices == null || this.worldVertices.length != localVerts.length) {
            this.worldVertices = new float[localVerts.length];
        }
        float[] worldVerts = this.worldVertices;
        float angle = this.rotation;
        float cos = (float)Math.cos(angle * MathUtils.degreesToRadians);
        float sin = (float)Math.sin(angle * MathUtils.degreesToRadians);
        int count = localVerts.length;
        for (int j = 0; j < count; j += 2) {
            float pointX = localVerts[j];
            float pointY = localVerts[j + 1];
            if (angle != 0.0f) {
                float oldX = pointX;
                pointX = cos * pointX - sin * pointY;
                pointY = sin * oldX + cos * pointY;
            }
            worldVerts[j] = pointX;
            worldVerts[j + 1] = pointY;
        }
        return worldVerts;
    }
}
