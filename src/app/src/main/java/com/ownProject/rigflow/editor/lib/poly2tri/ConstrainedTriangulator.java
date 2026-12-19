package com.ownProject.rigflow.editor.lib.poly2tri;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import java.util.ArrayList;
import java.util.List;

public final class ConstrainedTriangulator {
    private DelaunayTriangulatorBase delaunayTriangulatorBase = Poly2Tri.createTriangulator(TriangulationAlgorithm.DTSweep);
    public final ShortArray triangleIndices = new ShortArray();
    private Pool<TriangulatorPoolClearPoolEntry> pool = new Pool(128) {
        @Override
        public Object newObject() {
            return new TriangulatorPoolClearPoolEntry();
        }
    };
    private ListData pointSet = new ListData(new ArrayList<>()) {
        @Override
        public TriangulationMode getTriangulationMode() {
            return TriangulationMode.CONSTRAINED;
        }
    };

    public ShortArray triangulate(FloatArray vertices, int verticesLength, int hullLength, IntArray edges, boolean isUv, float width, float height) {
        if (width < 1.0E-4f || height < 1.0E-4f) {
            width = 1.0f;
            height = 1.0f;
        }
        ShortArray indices = this.triangleIndices;
        indices.size = 0;
        if (hullLength < 6) {
            return indices;
        }
        List<DelaunayPoint> points = this.pointSet.points;
        int oldPointCount = points.size();
        for (int j = 0; j < oldPointCount; ++j) {
            this.pool.free((TriangulatorPoolClearPoolEntry)points.get(j));
        }
        points.clear();
        double minX = Integer.MAX_VALUE;
        double minY = Integer.MAX_VALUE;
        double maxX = Integer.MIN_VALUE;
        double maxY = Integer.MIN_VALUE;
        float[] floatArray = vertices.items;
        for (int j = 0; j < verticesLength; j += 2) {
            double px = floatArray[j];
            double py = floatArray[j + 1];
            if (isUv) {
                if (px < 0.0 || px > 1.0 || py < 0.0 || py > 1.0) {
                    throw new RuntimeException("UVs out of range: " + px + ", " + py);
                }
                px *= (double)width;
                py *= (double)height;
            }
            TriangulatorPoolClearPoolEntry point = this.pool.obtain();
            point.set(px, py);
            point.vertexIndex = j / 2;
            points.add(point);
            minX = Math.min(minX, px);
            minY = Math.min(minY, py);
            maxX = Math.max(maxX, px);
            maxY = Math.max(maxY, py);
        }
        double padX = (maxX - minX) * MathUtils.random(2.0f, 3.0f);
        double padY = (maxY - minY) * MathUtils.random(2.0f, 3.0f);
        maxX += padX;
        maxY += padY;
        TriangulatorPoolClearPoolEntry boundsPoint = this.pool.obtain();
        minX -= padX;
        minY -= padY;
        boundsPoint.set(minX, minY);
        boundsPoint.vertexIndex = -1;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set(minX, maxY);
        boundsPoint.vertexIndex = -2;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set(maxX, maxY);
        boundsPoint.vertexIndex = -3;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set(maxX, minY);
        boundsPoint.vertexIndex = -4;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set((minX + maxX) / 2.0, minY);
        boundsPoint.vertexIndex = -5;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set((minX + maxX) / 2.0, maxY);
        boundsPoint.vertexIndex = -6;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set(minX, (minY + maxY) / 2.0);
        boundsPoint.vertexIndex = -7;
        points.add(boundsPoint);
        boundsPoint = this.pool.obtain();
        boundsPoint.set(maxX, (minY + maxY) / 2.0);
        boundsPoint.vertexIndex = -8;
        points.add(boundsPoint);
        DelaunayTriangulatorBase triangulatorBase = this.delaunayTriangulatorBase;
        triangulatorBase.clear();
        triangulatorBase.prepareTriangulation(this.pointSet);
        int[] edgeItems = edges.items;
        int edgeCount = edges.size;
        for (int j = 0; j < edgeCount; j += 2) {
            int edgeStart = edgeItems[j];
            int edgeEnd = edgeItems[j + 1];
            if (edgeStart >= verticesLength || edgeEnd >= verticesLength) continue;
            if (!VertexAttachmentModel.isHullEdge(edgeStart, edgeEnd, hullLength)) {
                float startX = floatArray[edgeStart];
                float endX = floatArray[edgeEnd];
                float midX = startX + (endX - startX) / 2.0f;
                float startY = floatArray[edgeStart + 1];
                float endY = floatArray[edgeEnd + 1];
                float midY = startY + (endY - startY) / 2.0f;
                if (!PolygonGeometry.isPointInPolygon(floatArray, hullLength, midX, midY, false)) {
                    throw new RuntimeException("Internal edge is outside of hull: " + edgeStart + ", " + edgeEnd);
                }
            }
            DelaunayPoint startPoint = points.get(edgeStart / 2);
            DelaunayPoint endPoint = points.get(edgeEnd / 2);
            triangulatorBase.newConstraint(startPoint, endPoint);
        }
        Poly2Tri.triangulate(triangulatorBase);
        List<DelaunayTriangle> triangles = this.pointSet.triangles;
        for (int t = triangles.size() - 1; t >= 0; --t) {
            DelaunayPoint[] trianglePoints = triangles.get(t).points;
            double x1 = trianglePoints[0].getX();
            double y1 = trianglePoints[0].getY();
            double x2 = trianglePoints[1].getX();
            double y2 = trianglePoints[1].getY();
            double x3 = trianglePoints[2].getX();
            double y3 = trianglePoints[2].getY();
            if (isUv) {
                x1 /= (double)width;
                y1 /= (double)height;
                x2 /= (double)width;
                y2 /= (double)height;
                x3 /= (double)width;
                y3 /= (double)height;
            }
            if (Intersector.isPointInPolygon(floatArray, 0, hullLength, (float)((x1 + x2 + x3) / 3.0), (float)((y1 + y2 + y3) / 3.0))) continue;
            triangles.remove(t);
        }
        int triangleCount = triangles.size();
        short[] indexItems = indices.setSize(triangleCount * 3);
        int triangleIndex = 0;
        int indexOffset = 0;
        while (triangleIndex < triangleCount) {
            DelaunayPoint[] cornerPoints = triangles.get(triangleIndex).points;
            int vertexA = ((TriangulatorPoolClearPoolEntry)cornerPoints[0]).vertexIndex;
            int vertexB = ((TriangulatorPoolClearPoolEntry)cornerPoints[1]).vertexIndex;
            int vertexC = ((TriangulatorPoolClearPoolEntry)cornerPoints[2]).vertexIndex;
            indexItems[indexOffset] = (short)vertexA;
            indexItems[indexOffset + 1] = (short)vertexB;
            indexItems[indexOffset + 2] = (short)vertexC;
            ++triangleIndex;
            indexOffset += 3;
        }
        return indices;
    }

    public static class ListData implements Triangulatable {
        public List<DelaunayPoint> points = new ArrayList<>();
        public List<DelaunayTriangle> triangles;

        public ListData(List<DelaunayPoint> initialPoints) {
            this.points.addAll(initialPoints);
        }

        public TriangulationMode getTriangulationMode() {
            return TriangulationMode.UNCONSTRAINED;
        }

        public final void addTriangle(DelaunayTriangle triangle) {
            this.triangles.add(triangle);
        }

        public final void addTriangles(List<DelaunayTriangle> newTriangles) {
            this.triangles.addAll(newTriangles);
        }

        public final void prepareTriangulation(DelaunayTriangulatorBase triangulator) {
            if (this.triangles == null) {
                this.triangles = new ArrayList<>(this.points.size());
            } else {
                this.triangles.clear();
            }
            triangulator.addPoints(this.points);
        }
    }

    static final class TriangulatorPoolClearPoolEntry extends SimpleDelaunayPoint implements Poolable {
        public int vertexIndex;

        public TriangulatorPoolClearPoolEntry() {
            super(0.0, 0.0);
        }

        @Override
        public void reset() {
            if (this.getEdges() != null) {
                this.getEdges().clear();
            }
        }

        @Override
        public String toString() {
            return (this.vertexIndex << 1) + ":" + this.getX() + "," + this.getY();
        }
    }
}
