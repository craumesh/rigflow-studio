package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.geometry.PolygonClipper;
import com.ownProject.rigflow.editor.lib.clipper.ClipperEndType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperOffset;
import com.ownProject.rigflow.editor.lib.clipper.ClipperOffsetJoinType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPaths;
import com.ownProject.rigflow.editor.lib.clipper.LongPoint;
import com.ownProject.rigflow.editor.packer.Rect;

public final class PackerPolygon {
    public final FloatArray vertices;
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    final int rotation;
    public final String name;
    public final Rect rect;

    public PackerPolygon(PackerPolygon source, FloatArray newVertices) {
        this(newVertices, source.x, source.y, source.rotation, source.name, source.rect);
    }

    public PackerPolygon(PackerPolygon source, int angle, FloatArray newVertices) {
        this(newVertices, source.x, source.y, angle, source.name, source.rect);
    }

    public PackerPolygon(FloatArray points, float posX, float posY, int angle, String polygonName, Rect bounds) {
        if (points.size < 6) {
            throw new IllegalArgumentException("At least 3 vertices are required");
        }
        this.vertices = points;
        this.x = posX;
        this.y = posY;
        this.name = polygonName;
        this.width = this.getMaxX() - this.getMinX();
        this.height = this.getMaxY() - this.getMinY();
        this.rotation = angle;
        this.rect = bounds;
    }

    private float getMinX() {
        float[] items = this.vertices.items;
        float min = this.vertices.items[0];
        int count = this.vertices.size;
        for (int j = 2; j < count; j += 2) {
            if (!(items[j] < min)) continue;
            min = items[j];
        }
        return min;
    }

    private float getMaxX() {
        float[] items = this.vertices.items;
        float max = this.vertices.items[0];
        int count = this.vertices.size;
        for (int j = 2; j < count; j += 2) {
            if (!(items[j] > max)) continue;
            max = items[j];
        }
        return max;
    }

    private float getMinY() {
        float[] items = this.vertices.items;
        float min = this.vertices.items[1];
        int count = this.vertices.size;
        for (int j = 3; j < count; j += 2) {
            if (!(items[j] < min)) continue;
            min = items[j];
        }
        return min;
    }

    private float getMaxY() {
        float[] items = this.vertices.items;
        float max = this.vertices.items[1];
        int count = this.vertices.size;
        for (int j = 3; j < count; j += 2) {
            if (!(items[j] > max)) continue;
            max = items[j];
        }
        return max;
    }

     PackerPolygon withPosition(float posX, float posY) {
        if (posX == this.x && posY == this.y) {
            return this;
        }
        return new PackerPolygon(this.vertices, posX, posY, this.rotation, this.name, this.rect);
    }

    private PackerPolygon translate(float offsetX, float offsetY) {
        if (offsetX == 0.0f && offsetY == 0.0f) {
            return this;
        }
        int count = this.vertices.size;
        FloatArray translated = new FloatArray(count);
        translated.setSize(count);
        float[] sourceItems = this.vertices.items;
        float[] targetItems = translated.items;
        for (int j = 0; j < count; j += 2) {
            targetItems[j] = sourceItems[j] + offsetX;
            targetItems[j + 1] = sourceItems[j + 1] + offsetY;
        }
        return new PackerPolygon(this, translated);
    }

     PackerPolygon normalize() {
        PackerPolygon oriented;
        PackerPolygon original = oriented = this;
        int count = oriented.vertices.size;
        float[] items = original.vertices.items;
        int startIndex = original.findBottomLeftIndex();
        float ax = items[startIndex];
        float ay = items[startIndex + 1];
        float bx = items[(startIndex + 2) % count];
        float by = items[(startIndex + 3) % count];
        float cx = items[(startIndex + 4) % count];
        float cy = items[(startIndex + 5) % count];
        float cross = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay);
        if (cross < 0.0f) {
            PackerPolygon reversedItems = oriented;
            PackerPolygon reversed = new PackerPolygon(reversedItems, new FloatArray(reversedItems.vertices));
            int reversedCount = reversed.vertices.size;
            float[] floatArray = reversed.vertices.items;
            int front = 2;
            for (int j = reversedCount - 2; front < j; front += 2, j -= 2) {
                bx = floatArray[front];
                by = floatArray[front + 1];
                cx = floatArray[j];
                float backY = floatArray[j + 1];
                floatArray[front] = cx;
                floatArray[front + 1] = backY;
                floatArray[j] = bx;
                floatArray[j + 1] = by;
            }
            oriented = reversed;
        }
        PackerPolygon counterClockwise = oriented;
        int bottomLeftIndex = counterClockwise.findBottomLeftIndex();
        PackerPolygon rolled;
        if (bottomLeftIndex == 0) {
            rolled = counterClockwise;
        } else {
            int size = counterClockwise.vertices.size;
            if (bottomLeftIndex < 0 || (bottomLeftIndex & 1) == 1 || bottomLeftIndex >= size) {
                throw new IllegalArgumentException();
            }
            FloatArray rolledVertices = new FloatArray(size);
            rolledVertices.setSize(size);
            System.arraycopy(counterClockwise.vertices.items, bottomLeftIndex, rolledVertices.items, 0, size - bottomLeftIndex);
            System.arraycopy(counterClockwise.vertices.items, 0, rolledVertices.items, size - bottomLeftIndex, bottomLeftIndex);
            rolled = new PackerPolygon(counterClockwise, rolledVertices);
        }
        oriented = rolled;
        return rolled.translate(-oriented.getMinX(), -oriented.getMinY());
    }

    private int findBottomLeftIndex() {
        int count = this.vertices.size;
        float[] items = this.vertices.items;
        int bestIndex = -1;
        float bestX = Float.MAX_VALUE;
        float bestY = Float.MAX_VALUE;
        for (int j = 0; j < count; j += 2) {
            float px = items[j];
            float py = items[j + 1];
            if (py < bestY) {
                bestIndex = j;
                bestX = px;
                bestY = py;
                continue;
            }
            if (py != bestY || !(px < bestX)) continue;
            bestIndex = j;
            bestX = px;
        }
        return bestIndex;
    }

    public ClipperPath toClipperPath(float offset) {
        FloatArray points = this.vertices;
        ClipperPath clipperPath = new ClipperPath(points.size >> 1);
        long prevX = (long)(100000.0f * points.items[points.size - 2]);
        long prevY = (long)(100000.0f * points.items[points.size - 1]);
        for (int j = 0; j < points.size; j += 2) {
            long px = (long)(100000.0f * points.items[j]);
            long py = (long)(100000.0f * points.items[j + 1]);
            if (px != prevX || py != prevY) {
                clipperPath.add(new LongPoint(px, py));
            }
            prevX = px;
            prevY = py;
        }
        if (offset > 0.0f) {
            ClipperOffset clipperOffset = new ClipperOffset();
            clipperOffset.addPath(clipperPath, ClipperOffsetJoinType.MITER, ClipperEndType.CLOSED_POLYGON);
            ClipperPaths clipperPaths = new ClipperPaths();
            clipperOffset.execute(clipperPaths, offset * 100000.0f);
            clipperPath = PolygonClipper.findLargestPath(clipperPaths);
        }
        return clipperPath;
    }
}

