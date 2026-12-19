package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;

public final class UvBoundarySnapHelper {
    final Vector2 barycentric = new Vector2();
    private final Vector2 edgeAbZero = new Vector2();
    private final Vector2 edgeAbOne = new Vector2();
    private final Vector2 edgeBcZero = new Vector2();
    private final Vector2 edgeBcOne = new Vector2();
    private final Vector2 edgeCaZero = new Vector2();
    private final Vector2 edgeCaOne = new Vector2();
    final Vector2 uZeroLineStart = new Vector2();
    final Vector2 uZeroLineEnd = new Vector2();
    final Vector2 uOneLineStart = new Vector2();
    final Vector2 uOneLineEnd = new Vector2();
    final Vector2 vZeroLineStart = new Vector2();
    final Vector2 vZeroLineEnd = new Vector2();
    final Vector2 vOneLineStart = new Vector2();
    final Vector2 vOneLineEnd = new Vector2();
    public final Vector2 quadCorner00 = new Vector2();
    public final Vector2 quadCorner10 = new Vector2();
    public final Vector2 quadCorner11 = new Vector2();
    public final Vector2 quadCorner01 = new Vector2();
    final float[] quadVertices = new float[8];
    final Vector2 nearestPoint = new Vector2();
    private TranslateSelectionBox translateSelectionBox;

    public UvBoundarySnapHelper(TranslateSelectionBox selectionBox) {
        this.translateSelectionBox = selectionBox;
    }

    void addCircleIntersections(Vector2 segmentStart, Vector2 segmentEnd, Vector2 center) {
        float radius = 50.0f * EditorGlobals.viewport.camera.zoom;
        int intersectionCount = this.intersectSegmentCircle(segmentStart, segmentEnd, center, radius, EditorGlobals.tempVec2B, EditorGlobals.tempVec2C);
        if (intersectionCount != 2) {
            return;
        }
        Vector2 firstPoint = Pools.obtain(Vector2.class);
        Intersector.nearestSegmentPoint(segmentStart, segmentEnd, EditorGlobals.tempVec2B, firstPoint);
        Vector2 secondPoint = Pools.obtain(Vector2.class);
        Intersector.nearestSegmentPoint(segmentStart, segmentEnd, EditorGlobals.tempVec2C, secondPoint);
        this.translateSelectionBox.snapBoundaryLines.add(((MeshAttachmentModel)this.translateSelectionBox.activeTarget).toWorld(firstPoint));
        this.translateSelectionBox.snapBoundaryLines.add(((MeshAttachmentModel)this.translateSelectionBox.activeTarget).toWorld(secondPoint));
    }

    private int intersectSegmentCircle(Vector2 pointA, Vector2 pointB, Vector2 center, float radius, Vector2 firstOut, Vector2 secondOut) {
        float baX = pointB.x - pointA.x;
        float baY = pointB.y - pointA.y;
        float caX = center.x - pointA.x;
        float caY = center.y - pointA.y;
        float a = baX * baX + baY * baY;
        float bBy2 = baX * caX + baY * caY;
        float c = caX * caX + caY * caY - radius * radius;
        float pBy2 = bBy2 / a;
        float q = c / a;
        float discriminant = pBy2 * pBy2 - q;
        if (discriminant < -0.001f) {
            return 0;
        }
        float root = (float)Math.sqrt(discriminant);
        float t1 = -pBy2 + root;
        float t2 = -pBy2 - root;
        firstOut.set(pointA.x - baX * t1, pointA.y - baY * t1);
        if (discriminant == 0.0f) {
            return 1;
        }
        secondOut.set(pointA.x - baX * t2, pointA.y - baY * t2);
        return 2;
    }

    public boolean findIsoLines(Vector2 point, Vector2 cornerA, Vector2 cornerB, Vector2 cornerC, float valueA, float valueB, float valueC, Vector2 zeroLineStart, Vector2 zeroLineEnd, Vector2 oneLineStart, Vector2 oneLineEnd) {
        if (valueA == 0.0f) {
            valueA = -1.0E-5f;
        }
        if (valueB == 0.0f) {
            valueB = -1.0E-5f;
        }
        if (valueC == 0.0f) {
            valueC = -1.0E-5f;
        }
        if (valueA == 1.0f) {
            valueA = 1.00001f;
        }
        if (valueB == 1.0f) {
            valueB = 1.00001f;
        }
        if (valueC == 1.0f) {
            valueC = 1.00001f;
        }
        Vector2 abZero = this.interpolateEdge(cornerA, valueA, cornerB, valueB, 0.0f, this.edgeAbZero);
        Vector2 abOne = this.interpolateEdge(cornerA, valueA, cornerB, valueB, 1.0f, this.edgeAbOne);
        Vector2 bcZero = this.interpolateEdge(cornerB, valueB, cornerC, valueC, 0.0f, this.edgeBcZero);
        Vector2 bcOne = this.interpolateEdge(cornerB, valueB, cornerC, valueC, 1.0f, this.edgeBcOne);
        Vector2 caZero = this.interpolateEdge(cornerC, valueC, cornerA, valueA, 0.0f, this.edgeCaZero);
        Vector2 caOne = this.interpolateEdge(cornerC, valueC, cornerA, valueA, 1.0f, this.edgeCaOne);
        PolygonTriangulator.toBarycoord(point, cornerA, cornerB, cornerC, this.barycentric);
        Vector2 zeroStart = null;
        Vector2 zeroEnd = null;
        if (abZero != null) {
            zeroStart = abZero;
            zeroEnd = bcZero != null ? bcZero : caZero;
        } else if (bcZero != null) {
            zeroStart = bcZero;
            zeroEnd = caZero;
        }
        if (zeroStart == null || zeroEnd == null) {
            return false;
        }
        zeroLineStart.set(zeroStart);
        zeroLineEnd.set(zeroEnd);
        Vector2 oneStart = null;
        Vector2 oneEnd = null;
        if (abOne != null) {
            oneStart = abOne;
            oneEnd = bcOne != null ? bcOne : caOne;
        } else if (bcOne != null) {
            oneStart = bcOne;
            oneEnd = caOne;
        }
        if (oneStart == null || oneEnd == null) {
            return false;
        }
        oneLineStart.set(oneStart);
        oneLineEnd.set(oneEnd);
        return true;
    }

    private Vector2 interpolateEdge(Vector2 start, float startValue, Vector2 end, float endValue, float targetValue, Vector2 out) {
        float valueRange = endValue - startValue;
        if (valueRange == 0.0f) {
            return null;
        }
        float length = start.dst(end);
        float distance = (targetValue - startValue) * length / valueRange;
        return out.set(end).sub(start).nor().scl(distance).add(start);
    }
}

