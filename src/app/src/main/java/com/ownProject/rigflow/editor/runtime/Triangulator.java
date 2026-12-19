package com.ownProject.rigflow.editor.runtime;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BooleanArray;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.ShortArray;

final class Triangulator {
    private final Array<FloatArray> convexPolygons = new Array<>();
    private final Array<ShortArray> convexPolygonsIndices = new Array<>();
    private final ShortArray indicesArray = new ShortArray();
    private final BooleanArray isConcaveArray = new BooleanArray();
    private final ShortArray triangles = new ShortArray();
    private final Pool<FloatArray> polygonPool = new Pool() {
        @Override
        public Object newObject() {
            return new FloatArray(16);
        }
    };
    private final Pool<ShortArray> polygonIndicesPool = new Pool() {
        @Override
        public Object newObject() {
            return new ShortArray(16);
        }
    };

    public ShortArray triangulate(FloatArray verticesArray) {
        float[] vertices = verticesArray.items;
        int vertexCount = verticesArray.size >> 1;
        ShortArray indexArray = this.indicesArray;
        indexArray.size = 0;
        short[] indices = indexArray.setSize(vertexCount);
        for (short i = 0; i < vertexCount; ++i) {
            indices[i] = i;
        }
        BooleanArray concaveArray = this.isConcaveArray;
        boolean[] concave = concaveArray.setSize(vertexCount);
        int j = 0;
        int count = vertexCount;
        while (j < count) {
            concave[j] = Triangulator.isConcave(j, vertexCount, vertices, indices);
            ++j;
        }
        ShortArray triangleArray = this.triangles;
        triangleArray.size = 0;
        triangleArray.ensureCapacity(Math.max(0, vertexCount - 2) << 2);
        while (vertexCount > 3) {
            int previous = vertexCount - 1;
            int current = 0;
            int next = 1;
            while (true) {
                earTest: if (!concave[current]) {
                    int p1 = indices[previous] << 1;
                    int p2 = indices[current] << 1;
                    int p3 = indices[next] << 1;
                    float p1x = vertices[p1];
                    float p1y = vertices[p1 + 1];
                    float p2x = vertices[p2];
                    float p2y = vertices[p2 + 1];
                    float p3x = vertices[p3];
                    float p3y = vertices[p3 + 1];
                    int other = (next + 1) % vertexCount;
                    while (other != previous) {
                        if (concave[other]) {
                            int v = indices[other] << 1;
                            float vx = vertices[v];
                            float vy = vertices[v + 1];
                            if (Triangulator.positiveArea(p3x, p3y, p1x, p1y, vx, vy) && Triangulator.positiveArea(p1x, p1y, p2x, p2y, vx, vy) && Triangulator.positiveArea(p2x, p2y, p3x, p3y, vx, vy)) {
                                break earTest;
                            }
                        }
                        other = (other + 1) % vertexCount;
                    }
                    break;
                }
                if (next == 0) {
                    while (concave[current] && --current > 0) {
                    }
                    break;
                }
                previous = current;
                current = next;
                next = (next + 1) % vertexCount;
            }
            triangleArray.add(indices[(vertexCount + current - 1) % vertexCount]);
            triangleArray.add(indices[current]);
            triangleArray.add(indices[(current + 1) % vertexCount]);
            indexArray.removeIndex(current);
            concaveArray.removeIndex(current);
            int previousIndex = (--vertexCount + current - 1) % vertexCount;
            int nextIndex = current == vertexCount ? 0 : current;
            concave[previousIndex] = Triangulator.isConcave(previousIndex, vertexCount, vertices, indices);
            concave[nextIndex] = Triangulator.isConcave(nextIndex, vertexCount, vertices, indices);
        }
        if (vertexCount == 3) {
            triangleArray.add(indices[2]);
            triangleArray.add(indices[0]);
            triangleArray.add(indices[1]);
        }
        return triangleArray;
    }

    public Array<FloatArray> decompose(FloatArray verticesArray, ShortArray triangleArray) {
        float[] vertices = verticesArray.items;
        Array<FloatArray> polygons = this.convexPolygons;
        this.polygonPool.freeAll(polygons);
        polygons.clear();
        Array<ShortArray> polygonIndicesList = this.convexPolygonsIndices;
        this.polygonIndicesPool.freeAll(polygonIndicesList);
        polygonIndicesList.clear();
        ShortArray polygonIndices = this.polygonIndicesPool.obtain();
        polygonIndices.size = 0;
        FloatArray polygon = this.polygonPool.obtain();
        polygon.size = 0;
        int fanBaseIndex = -1;
        int lastWinding = 0;
        short[] triangleIndices = triangleArray.items;
        int count = triangleArray.size;
        for (int i = 0; i < count; i += 3) {
            int t1 = triangleIndices[i] << 1;
            int t2 = triangleIndices[i + 1] << 1;
            int t3 = triangleIndices[i + 2] << 1;
            float x1 = vertices[t1];
            float y1 = vertices[t1 + 1];
            float x2 = vertices[t2];
            float y2 = vertices[t2 + 1];
            float x3 = vertices[t3];
            float y3 = vertices[t3 + 1];
            boolean merged = false;
            if (fanBaseIndex == t1) {
                int lastOffset = polygon.size - 4;
                float[] points = polygon.items;
                int winding1 = Triangulator.winding(polygon.items[lastOffset], points[lastOffset + 1], points[lastOffset + 2], points[lastOffset + 3], x3, y3);
                int winding2 = Triangulator.winding(x3, y3, points[0], points[1], points[2], points[3]);
                if (winding1 == lastWinding && winding2 == lastWinding) {
                    polygon.add(x3);
                    polygon.add(y3);
                    polygonIndices.add(t3);
                    merged = true;
                }
            }
            if (merged) continue;
            if (polygon.size > 0) {
                polygons.add(polygon);
                polygonIndicesList.add(polygonIndices);
            } else {
                this.polygonPool.free(polygon);
                this.polygonIndicesPool.free(polygonIndices);
            }
            polygon = this.polygonPool.obtain();
            polygon.size = 0;
            polygon.add(x1);
            polygon.add(y1);
            polygon.add(x2);
            polygon.add(y2);
            polygon.add(x3);
            polygon.add(y3);
            polygonIndices = this.polygonIndicesPool.obtain();
            polygonIndices.size = 0;
            polygonIndices.add(t1);
            polygonIndices.add(t2);
            polygonIndices.add(t3);
            lastWinding = Triangulator.winding(x1, y1, x2, y2, x3, y3);
            fanBaseIndex = t1;
        }
        if (polygon.size > 0) {
            polygons.add(polygon);
            polygonIndicesList.add(polygonIndices);
        }
        count = polygons.size;
        for (int i = 0; i < count; ++i) {
            polygonIndices = polygonIndicesList.get(i);
            if (polygonIndices.size == 0) continue;
            int firstIndex = polygonIndices.get(0);
            int lastIndex = polygonIndices.get(polygonIndices.size - 1);
            polygon = polygons.get(i);
            int tailOffset = polygon.size - 4;
            float[] polygonPoints = polygon.items;
            float prevPrevX = polygon.items[tailOffset];
            float prevPrevY = polygonPoints[tailOffset + 1];
            float prevX = polygonPoints[tailOffset + 2];
            float prevY = polygonPoints[tailOffset + 3];
            float firstX = polygonPoints[0];
            float firstY = polygonPoints[1];
            float secondX = polygonPoints[2];
            float secondY = polygonPoints[3];
            int polygonWinding = Triangulator.winding(prevPrevX, prevPrevY, prevX, prevY, firstX, firstY);
            for (int otherIndex = 0; otherIndex < count; ++otherIndex) {
                if (otherIndex == i) continue;
                ShortArray otherIndices = polygonIndicesList.get(otherIndex);
                if (otherIndices.size != 3) continue;
                int otherFirstIndex = otherIndices.get(0);
                int otherSecondIndex = otherIndices.get(1);
                short otherLastIndex = otherIndices.get(2);
                FloatArray otherPoly = polygons.get(otherIndex);
                float otherX = otherPoly.get(otherPoly.size - 2);
                float otherY = otherPoly.get(otherPoly.size - 1);
                if (otherFirstIndex != firstIndex || otherSecondIndex != lastIndex) continue;
                int winding1 = Triangulator.winding(prevPrevX, prevPrevY, prevX, prevY, otherX, otherY);
                int winding2 = Triangulator.winding(otherX, otherY, firstX, firstY, secondX, secondY);
                if (winding1 != polygonWinding || winding2 != polygonWinding) continue;
                otherPoly.size = 0;
                otherIndices.size = 0;
                polygon.add(otherX);
                polygon.add(otherY);
                polygonIndices.add((int)otherLastIndex);
                prevPrevX = prevX;
                prevPrevY = prevY;
                prevX = otherX;
                prevY = otherY;
                otherIndex = 0;
            }
        }
        for (int i = polygons.size - 1; i >= 0; --i) {
            polygon = polygons.get(i);
            if (polygon.size != 0) continue;
            polygons.removeIndex(i);
            this.polygonPool.free(polygon);
            polygonIndices = polygonIndicesList.removeIndex(i);
            this.polygonIndicesPool.free(polygonIndices);
        }
        return polygons;
    }

    private static boolean isConcave(int index, int vertexCount, float[] vertices, short[] indices) {
        int previous = indices[(vertexCount + index - 1) % vertexCount] << 1;
        int current = indices[index] << 1;
        int next = indices[(index + 1) % vertexCount] << 1;
        return !Triangulator.positiveArea(vertices[previous], vertices[previous + 1], vertices[current], vertices[current + 1], vertices[next], vertices[next + 1]);
    }

    private static boolean positiveArea(float p1x, float p1y, float p2x, float p2y, float p3x, float p3y) {
        return p1x * (p3y - p2y) + p2x * (p1y - p3y) + p3x * (p2y - p1y) >= 0.0f;
    }

    private static int winding(float p1x, float p1y, float p2x, float p2y, float p3x, float p3y) {
        return p3x * (p2y -= p1y) - p3y * (p2x -= p1x) + p2x * p1y - p1x * p2y >= 0.0f ? 1 : -1;
    }
}

