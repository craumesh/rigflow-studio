package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.math.Vector2;

public final class PolygonTriangulator {
    private static final Vector2 tmp1 = new Vector2();
    private static final Vector2 tmp2 = new Vector2();
    private static final Vector2 tmp3 = new Vector2();

    public static Vector2 toBarycoord(Vector2 p, Vector2 a, Vector2 b, Vector2 c, Vector2 barycentricOut) {
        Vector2 v0 = tmp1.set(b).sub(a);
        Vector2 v1 = tmp2.set(c).sub(a);
        Vector2 v2 = tmp3.set(p).sub(a);
        float d00 = v0.dot(v0);
        float d01 = v0.dot(v1);
        float d11 = v1.dot(v1);
        float d20 = v2.dot(v0);
        float d21 = v2.dot(v1);
        float denom = d00 * d11 - d01 * d01;
        barycentricOut.x = (d11 * d20 - d01 * d21) / denom;
        barycentricOut.y = (d00 * d21 - d01 * d20) / denom;
        return barycentricOut;
    }

    public static boolean barycoordInsideTriangle(Vector2 barycentric) {
        return barycentric.x >= 0.0f && barycentric.y >= 0.0f && barycentric.x + barycentric.y <= 1.0f;
    }

    public static Vector2 fromBarycoord(Vector2 barycentric, Vector2 a, Vector2 b, Vector2 c, Vector2 interpolatedOut) {
        float u = 1.0f - barycentric.x - barycentric.y;
        interpolatedOut.x = u * a.x + barycentric.x * b.x + barycentric.y * c.x;
        interpolatedOut.y = u * a.y + barycentric.x * b.y + barycentric.y * c.y;
        return interpolatedOut;
    }

    public static float fromBarycoord(Vector2 barycentric, float a, float b, float c) {
        float u = 1.0f - barycentric.x - barycentric.y;
        return u * a + barycentric.x * b + barycentric.y * c;
    }

    public static Vector2 triangleCentroid(float x1, float y1, float x2, float y2, float x3, float y3, Vector2 centroid) {
        centroid.x = (x1 + x2 + x3) / 3.0f;
        centroid.y = (y1 + y2 + y3) / 3.0f;
        return centroid;
    }

    public static float triangleArea(float x1, float y1, float x2, float y2, float x3, float y3) {
        return Math.abs((x1 - x3) * (y2 - y1) - (x1 - x2) * (y3 - y1)) * 0.5f;
    }

    public static Vector2 polygonCentroid(float[] polygon, int offset, int count, Vector2 centroid) {
        if (count < 6) {
            throw new IllegalArgumentException("A polygon must have 3 or more coordinate pairs.");
        }
        float area = 0.0f;
        float centroidX = 0.0f;
        float centroidY = 0.0f;
        int last = offset + count - 2;
        float x1 = polygon[last];
        float y1 = polygon[last + 1];
        for (int i = offset; i <= last; i += 2) {
            float x2 = polygon[i];
            float y2 = polygon[i + 1];
            float cross = x1 * y2 - x2 * y1;
            area += cross;
            centroidX += (x1 + x2) * cross;
            centroidY += (y1 + y2) * cross;
            x1 = x2;
            y1 = y2;
        }
        if (area == 0.0f) {
            centroid.x = 0.0f;
            centroid.y = 0.0f;
        } else {
            area *= 0.5f;
            centroid.x = centroidX / (6.0f * area);
            centroid.y = centroidY / (6.0f * area);
        }
        return centroid;
    }

    public static float polygonArea(float[] polygon, int offset, int count) {
        float area = 0.0f;
        int last = offset + count - 2;
        float x1 = polygon[last];
        float y1 = polygon[last + 1];
        for (int i = offset; i <= last; i += 2) {
            float x2 = polygon[i];
            float y2 = polygon[i + 1];
            area += x1 * y2 - x2 * y1;
            x1 = x2;
            y1 = y2;
        }
        return area * 0.5f;
    }

    public static void ensureCCW(float[] polygon, int offset, int count) {
        if (!PolygonTriangulator.isClockwise(polygon, offset, count)) {
            return;
        }
        int lastX = offset + count - 2;
        int end = offset + count / 2;
        for (int i = offset; i < end; i += 2) {
            int other = lastX - i;
            float x = polygon[i];
            float y = polygon[i + 1];
            polygon[i] = polygon[other];
            polygon[i + 1] = polygon[other + 1];
            polygon[other] = x;
            polygon[other + 1] = y;
        }
    }

    public static boolean isClockwise(float[] polygon, int offset, int count) {
        if (count <= 2) {
            return false;
        }
        float area = 0.0f;
        int last = offset + count - 2;
        float p1x = polygon[last];
        float p1y = polygon[last + 1];
        for (int i = offset; i <= last; i += 2) {
            float p2x = polygon[i];
            float p2y = polygon[i + 1];
            area += p1x * p2y - p2x * p1y;
            p1x = p2x;
            p1y = p2y;
        }
        return area < 0.0f;
    }
}

