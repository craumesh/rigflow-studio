package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.action.VertexRotateTool;
import com.ownProject.rigflow.editor.mesh.MeshTriangleMetrics;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;

public final class MeshOrientationSnapshot {
    private final MeshTriangleMetrics originalMetrics;

    public MeshOrientationSnapshot(MeshAttachmentModel mesh) {
        if (mesh.vertices.isEmpty()) {
            this.originalMetrics = null;
            return;
        }
        this.originalMetrics = MeshTriangleMetrics.findBestTriangle(mesh);
    }

    public void restoreOrientation(MeshAttachmentModel mesh) {
        if (this.originalMetrics == null) {
            return;
        }
        if (mesh.vertices.isEmpty()) {
            return;
        }
        MeshTriangleMetrics currentMetrics = MeshTriangleMetrics.findBestTriangle(mesh);
        if (currentMetrics == null) {
            return;
        }
        mesh.setRotation(this.originalMetrics.angle - currentMetrics.angle);
        VertexRotateTool.rotateVertices(mesh, this.originalMetrics.angle - currentMetrics.angle, 0.0f, 0.0f);
        mesh.updateAttachment();
        currentMetrics.computeMetrics(mesh);
        Vector2 vector2 = new Vector2(this.originalMetrics.originX - currentMetrics.originX, this.originalMetrics.originY - currentMetrics.originY);
        int n = mesh.vertices.size;
        for (int j = 0; j < n; j += 2) {
            mesh.moveVertex(j, vector2.x, vector2.y);
        }
        mesh.updateAttachment();
    }

    public static double[] computeBarycentric(Vector2 point, Vector2 a, Vector2 b, Vector2 c) {
        double v0x = b.x - a.x;
        double v0y = b.y - a.y;
        double v1x = c.x - a.x;
        double v1y = c.y - a.y;
        double v2x = point.x - a.x;
        double v2y = point.y - a.y;
        double dot00 = MeshOrientationSnapshot.dot(v0x, v0y, v0x, v0y);
        double dot01 = MeshOrientationSnapshot.dot(v0x, v0y, v1x, v1y);
        double dot11 = MeshOrientationSnapshot.dot(v1x, v1y, v1x, v1y);
        double dot20 = MeshOrientationSnapshot.dot(v2x, v2y, v0x, v0y);
        double dot21 = MeshOrientationSnapshot.dot(v2x, v2y, v1x, v1y);
        double denominator = dot00 * dot11 - dot01 * dot01;
        double weightB = (dot11 * dot20 - dot01 * dot21) / denominator;
        double weightC = (dot00 * dot21 - dot01 * dot20) / denominator;
        return new double[]{weightB, weightC};
    }

    public static double dot(double x, double y, double z, double w) {
        return x * z + y * w;
    }

    public static double[] fromBarycentric(double[] weights, Vector2 a, Vector2 b, Vector2 c) {
        double weightA = 1.0 - weights[0] - weights[1];
        double resultX = weightA * a.x + weights[0] * b.x + weights[1] * c.x;
        double resultY = weightA * a.y + weights[0] * b.y + weights[1] * c.y;
        return new double[]{resultX, resultY};
    }
}

