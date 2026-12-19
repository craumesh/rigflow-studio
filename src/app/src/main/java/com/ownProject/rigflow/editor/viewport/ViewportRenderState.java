package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.ownProject.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;

/**
 * Captures and restores shared {@link ViewportRenderer} camera and batch/renderer matrix state across secondary render
 * passes such as preview panel drawing and image/video export.
 */
public final class ViewportRenderState implements AutoCloseable {
    private static final ViewportRenderState NOOP = new ViewportRenderState(null);

    private final ViewportRenderer viewport;
    private boolean hasCamera;
    private float cameraZoom;
    private final Vector3 cameraPosition = new Vector3();
    private boolean hasBatch;
    private final Matrix4 batchProjection = new Matrix4();
    private final Matrix4 batchTransform = new Matrix4();
    private boolean hasLine;
    private final Matrix4 lineProjection = new Matrix4();
    private final Matrix4 lineTransform = new Matrix4();
    private boolean hasShape;
    private final Matrix4 shapeProjection = new Matrix4();
    private final Matrix4 shapeTransform = new Matrix4();
    private boolean closed;

    private ViewportRenderState(ViewportRenderer viewport) {
        this.viewport = viewport;
        if (viewport == null) {
            return;
        }
        OrthographicCamera cam = viewport.camera;
        if (cam != null) {
            this.hasCamera = true;
            this.cameraZoom = cam.zoom;
            this.cameraPosition.set(cam.position);
        }
        TwoColorPolygonBatch polyBatch = viewport.twoColorPolygonBatch;
        if (polyBatch != null) {
            this.hasBatch = true;
            this.batchProjection.set(polyBatch.projectionMatrix);
            this.batchTransform.set(polyBatch.transformMatrix);
        }
        LineRenderer lineRenderer = viewport.lineRenderer;
        if (lineRenderer != null) {
            this.hasLine = true;
            this.lineProjection.set(lineRenderer.getProjectionMatrix());
            this.lineTransform.set(lineRenderer.getTransformMatrix());
        }
        ShapeRenderer shapeRenderer = viewport.shapeRenderer;
        if (shapeRenderer != null) {
            this.hasShape = true;
            this.shapeProjection.set(shapeRenderer.getProjectionMatrix());
            this.shapeTransform.set(shapeRenderer.getTransformMatrix());
        }
    }

    public static ViewportRenderState save(ViewportRenderer viewport) {
        return viewport == null ? NOOP : new ViewportRenderState(viewport);
    }

    @Override
    public void close() {
        if (this.closed || this.viewport == null) {
            return;
        }
        this.closed = true;
        if (this.hasBatch && this.viewport.twoColorPolygonBatch != null) {
            this.viewport.twoColorPolygonBatch.projectionMatrix.set(this.batchProjection);
            this.viewport.twoColorPolygonBatch.transformMatrix.set(this.batchTransform);
        }
        if (this.hasLine && this.viewport.lineRenderer != null) {
            LineRenderer lineRenderer = this.viewport.lineRenderer;
            if (!lineRenderer.isDrawing()) {
                lineRenderer.setProjectionMatrix(this.lineProjection);
                lineRenderer.setTransformMatrix(this.lineTransform);
            }
        }
        if (this.hasShape && this.viewport.shapeRenderer != null) {
            ShapeRenderer shapeRenderer = this.viewport.shapeRenderer;
            if (!shapeRenderer.isDrawing()) {
                shapeRenderer.setProjectionMatrix(this.shapeProjection);
                shapeRenderer.setTransformMatrix(this.shapeTransform);
            }
        }
        if (this.hasCamera && this.viewport.camera != null) {
            OrthographicCamera cam = this.viewport.camera;
            cam.zoom = this.cameraZoom;
            cam.position.set(this.cameraPosition);
            cam.update();
        }
    }
}
