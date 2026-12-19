package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;

public final class PolygonGeometry {
    public static boolean isPointInPolygon(float[] polygon, int verticesCount, float x, float y, boolean onEdgeResult) {
        if (verticesCount == 0) {
            return false;
        }
        boolean inside = false;
        float prevX = polygon[verticesCount -= 2];
        float prevY = polygon[verticesCount + 1];
        for (int j = 0; j <= verticesCount; j += 2) {
            float px = polygon[j];
            float py = polygon[j + 1];
            if (prevY == py) {
                if (prevY == y && (x >= px && x <= prevX || x >= prevX && x <= px)) {
                    return onEdgeResult;
                }
            } else if (prevY > y != py > y) {
                float cross = (px - prevX) * (y - prevY);
                prevY = py - prevY;
                if (Math.abs(prevY * (x - prevX) - cross) <= 1.0E-6f) {
                    return onEdgeResult;
                }
                if (prevX + cross / prevY < x) {
                    inside = !inside;
                }
            } else if (x == px && y == py) {
                return onEdgeResult;
            }
            prevX = px;
            prevY = py;
        }
        return inside;
    }

    public static boolean containsAnyPoint(FloatArray polygon, FloatArray points, boolean onEdgeResult) {
        float[] pointItems = points.items;
        int count = points.size;
        for (int j = 0; j < count; j += 2) {
            float py = pointItems[j + 1];
            float px = pointItems[j];
            if (!PolygonGeometry.isPointInPolygon(polygon.items, polygon.size, px, py, onEdgeResult)) continue;
            return true;
        }
        return false;
    }

    public static boolean intersectsAnySegment(FloatArray polygon, SegmentQuadTree segmentTree) {
        int lastIndex = polygon.size - 2;
        float[] vertices = polygon.items;
        float prevX = vertices[lastIndex];
        float prevY = vertices[lastIndex + 1];
        for (int j = 0; j <= lastIndex; j += 2) {
            float px = vertices[j];
            float py = vertices[j + 1];
            if (segmentTree.intersects(prevX, prevY, px, py)) {
                return true;
            }
            prevX = px;
            prevY = py;
        }
        return false;
    }

    public static boolean isSelfIntersecting(FloatArray polygon) {
        int lastIndex = polygon.size - 2;
        float[] vertices = polygon.items;
        float x1 = vertices[lastIndex];
        float y1 = vertices[lastIndex + 1];
        int lastStart = lastIndex - 2;
        for (int j = 0; j <= lastStart; j += 2) {
            float x2 = vertices[j];
            float y2 = vertices[j + 1];
            float x3 = vertices[j + 2];
            float y3 = vertices[j + 3];
            for (int k = j + 4; k <= lastIndex; k += 2) {
                float x4 = vertices[k];
                float y4 = vertices[k + 1];
                if (PolygonGeometry.segmentsIntersect(x1, y1, x2, y2, x3, y3, x4, y4)) {
                    return true;
                }
                x3 = x4;
                y3 = y4;
            }
            x1 = x2;
            y1 = y2;
        }
        return false;
    }

    private static boolean linesIntersect(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        float denominator = (y4 - y3) * (x2 - x1) - (x4 - x3) * (y2 - y1);
        if (denominator == 0.0f) {
            return false;
        }
        float ua = ((x4 - x3) * (y1 - y3) - (y4 - y3) * (x1 - x3)) / denominator;
        if (ua <= 0.0f || ua >= 1.0f) {
            return false;
        }
        float ub = ((x2 - x1) * (y1 - y3) - (y2 - y1) * (x1 - x3)) / denominator;
        return ub > 0.0f && ub < 1.0f;
    }

    public static boolean segmentsIntersect(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        if (x1 <= x2 ? (x3 <= x4 ? x1 >= x4 || x2 <= x3 : x1 >= x3 || x2 <= x4) : (x3 <= x4 ? x2 >= x4 || x1 <= x3 : x2 >= x3 || x1 <= x4)) {
            return false;
        }
        if (y1 <= y2 ? (y3 <= y4 ? y1 >= y4 || y2 <= y3 : y1 >= y3 || y2 <= y4) : (y3 <= y4 ? y2 >= y4 || y1 <= y3 : y2 >= y3 || y1 <= y4)) {
            return false;
        }
        return PolygonGeometry.linesIntersect(x1, y1, x2, y2, x3, y3, x4, y4);
    }

    public static boolean isClockwise(double x1, double y1, double x2, double y2, double x3, double y3) {
        return (x3 - x1) * (y2 - y1) > (x2 - x1) * (y3 - y1);
    }

    public static boolean isCounterClockwise(float x1, float y1, float x2, float y2, float x3, float y3) {
        return (x1 - x3) * (y2 - y3) >= (y1 - y3) * (x2 - x3);
    }

    public static void addLineIntersection(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, FloatArray out) {
        float a1 = y2 - y1;
        float b1 = x1 - x2;
        float c1 = a1 * x1 + b1 * y1;
        float a2 = y4 - y3;
        float b2 = x3 - x4;
        float c2 = a2 * x3 + b2 * y3;
        float det = a1 * b2 - a2 * b1;
        float x = (b2 * c1 - b1 * c2) / det;
        float y = (a1 * c2 - a2 * c1) / det;
        out.add(x, y);
    }

    public static boolean isCollinear(float x1, float y1, float x2, float y2, float x3, float y3, float tolerance) {
        return Math.abs((y1 - y2) * (x1 - x3) - (y1 - y3) * (x1 - x2)) <= tolerance;
    }

    public static float computeTriangulatedArea(FloatArray vertices, ShortArray triangles) {
        float area = 0.0f;
        float[] vertexItems = vertices.items;
        short[] indices = triangles.items;
        int indexCount = triangles.size;
        for (int j = 0; j < indexCount; j += 3) {
            int i1 = indices[j] << 1;
            int i2 = indices[j + 1] << 1;
            int i3 = indices[j + 2] << 1;
            float x1 = vertexItems[i1];
            float y1 = vertexItems[i1 + 1];
            float x2 = vertexItems[i2];
            float y2 = vertexItems[i2 + 1];
            float x3 = vertexItems[i3];
            float y3 = vertexItems[i3 + 1];
            area += PolygonTriangulator.triangleArea(x1, y1, x2, y2, x3, y3);
        }
        return area;
    }
}

