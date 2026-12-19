package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.mesh.weights.MeshOrientationSnapshot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;

public final class MeshTriangleMetrics implements Comparable<MeshTriangleMetrics> {
    float ratioError;
    float area;
    float scale;
    public float originX;
    public float originY;
    public float angle;
    int triangleIndex;

    public MeshTriangleMetrics(MeshAttachmentModel mesh, int index) {
        this.triangleIndex = index;
        this.computeMetrics(mesh);
    }

    public void computeMetrics(MeshAttachmentModel mesh) {
        int indexA = mesh.triangles.get(this.triangleIndex) << 1;
        int indexB = mesh.triangles.get(this.triangleIndex + 1) << 1;
        int indexC = mesh.triangles.get(this.triangleIndex + 2) << 1;
        float ax = mesh.vertices.get(indexA);
        float ay = mesh.vertices.get(indexA + 1);
        float bx = mesh.vertices.get(indexB);
        float uvAx = mesh.vertices.get(indexB + 1);
        float uvBx = mesh.vertices.get(indexC);
        float uvCx = mesh.vertices.get(indexC + 1);
        Vector2 posA = new Vector2(ax, ay);
        Vector2 posB = new Vector2(bx, uvAx);
        Vector2 posC = new Vector2(uvBx, uvCx);
        uvAx = mesh.regionUvs.get(indexA) * mesh.x;
        float uvAy = mesh.regionUvs.get(indexA + 1) * mesh.y;
        uvBx = mesh.regionUvs.get(indexB) * mesh.x;
        float uvBy = mesh.regionUvs.get(indexB + 1) * mesh.y;
        uvCx = mesh.regionUvs.get(indexC) * mesh.x;
        float uvCy = mesh.regionUvs.get(indexC + 1) * mesh.y;
        Vector2 uvA = new Vector2(uvAx, uvAy);
        Vector2 uvB = new Vector2(uvBx, uvBy);
        Vector2 uvC = new Vector2(uvCx, uvCy);
        float edgeAB = posA.dst(posB);
        float edgeBC = posB.dst(posC);
        float edgeCA = posC.dst(posA);
        float uvEdgeAB = Vector2.dst(uvAx, uvAy, uvBx, uvBy);
        float uvEdgeBC = Vector2.dst(uvBx, uvBy, uvCx, uvCy);
        float uvEdgeCA = Vector2.dst(uvCx, uvCy, uvAx, uvAy);
        this.ratioError = Math.abs(edgeAB / edgeBC - uvEdgeAB / uvEdgeBC) + Math.abs(edgeBC / edgeCA - uvEdgeBC / uvEdgeCA) + Math.abs(edgeCA / edgeAB - uvEdgeCA / uvEdgeAB);
        this.area = PolygonTriangulator.triangleArea(uvAx, uvAy, uvBx, uvBy, uvCx, uvCy);
        this.scale = edgeAB / uvEdgeAB;
        if (MathUtils.isEqual(this.scale, 1.0f, 1.0E-4f)) {
            this.scale = 1.0f;
        }
        double[] origin = MeshOrientationSnapshot.fromBarycentric(MeshOrientationSnapshot.computeBarycentric(new Vector2(), uvA, uvB, uvC), posA, posB, posC);
        this.originX = (float)origin[0];
        this.originY = (float)origin[1];
        double[] xAxisEnd = MeshOrientationSnapshot.fromBarycentric(MeshOrientationSnapshot.computeBarycentric(new Vector2(mesh.x, 0.0f), uvA, uvB, uvC), posA, posB, posC);
        double[] xAxis = xAxisEnd;
        xAxisEnd[0] = xAxisEnd[0] - origin[0];
        double[] xAxisDelta = xAxis;
        xAxisDelta[1] = xAxisDelta[1] - origin[1];
        this.angle = (float)(Math.atan2(xAxis[1], xAxis[0]) * 180.0 / Math.PI);
    }

    @Override
    public int compareTo(MeshTriangleMetrics other) {
        int result = Float.compare(this.ratioError, other.ratioError);
        if (result != 0) {
            return result;
        }
        return Float.compare(this.area, other.area);
    }

    public String toString() {
        return EditorGlobals.joinValues("ratio:", this.ratioError, "area:", this.area, "scale:", this.scale, "x:", this.originX, "y:", this.originY, "angle:", this.angle);
    }

    public static MeshTriangleMetrics findBestTriangle(MeshAttachmentModel mesh) {
        Array<MeshTriangleMetrics> metrics = new Array<>(mesh.triangles.size / 3);
        int indexCount = mesh.triangles.size;
        for (int j = 0; j < indexCount; j += 3) {
            metrics.add(new MeshTriangleMetrics(mesh, j));
        }
        metrics.sort();
        if (metrics.isEmpty()) {
            return null;
        }
        return metrics.first();
    }
}

