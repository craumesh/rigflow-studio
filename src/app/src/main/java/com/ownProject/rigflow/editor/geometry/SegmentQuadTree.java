package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.FloatArray;

public final class SegmentQuadTree {
    public final float boundsX;
    public final float boundsY;
    public final float boundsWidth;
    public final float boundsHeight;
    private final Rectangle boundsRect = new Rectangle();
    private final int depth;
    private boolean isSplit;
    private FloatArray segments = new FloatArray();
    private SegmentQuadTree topLeft;
    private SegmentQuadTree topRight;
    private SegmentQuadTree bottomLeft;
    private SegmentQuadTree bottomRight;

    public SegmentQuadTree(float x, float y, float width, float height) {
        this(x, y, width, height, 0);
    }

    private SegmentQuadTree(float x, float y, float width, float height, int depth) {
        this.boundsX = x;
        this.boundsY = y;
        this.boundsWidth = width;
        this.boundsHeight = height;
        this.depth = depth;
        this.boundsRect.set(x, y, width, height);
    }

    public void addSegment(float x, float y, float x2, float y2) {
        if (this.isSplit) {
            this.insertIntoChild(x, y, x2, y2);
        } else if (this.depth == 8 || this.segments.size < 64) {
            this.segments.add(x, y, x2, y2);
        } else {
            this.split(x, y, x2, y2);
        }
    }

    private void split(float x, float y, float x2, float y2) {
        float[] items = this.segments.items;
        int count = this.segments.size;
        for (int j = 0; j < count; j += 4) {
            this.insertIntoChild(items[j], items[j + 1], items[j + 2], items[j + 3]);
        }
        this.segments.removeRange(0, count - 1);
        this.isSplit = true;
        this.insertIntoChild(x, y, x2, y2);
    }

    private void insertIntoChild(float x, float y, float x2, float y2) {
        float halfHeight = this.boundsHeight / 2.0f;
        float halfWidth = this.boundsWidth / 2.0f;
        if (SegmentQuadTree.isInsideRect(x, y, x2, y2, this.boundsX, this.boundsY + halfHeight, halfWidth, halfHeight)) {
            if (this.topLeft == null) {
                this.topLeft = new SegmentQuadTree(this.boundsX, this.boundsY + halfHeight, halfWidth, halfHeight, this.depth + 1);
            }
            this.topLeft.addSegment(x, y, x2, y2);
        } else if (SegmentQuadTree.isInsideRect(x, y, x2, y2, this.boundsX + halfWidth, this.boundsY + halfHeight, halfWidth, halfHeight)) {
            if (this.topRight == null) {
                this.topRight = new SegmentQuadTree(this.boundsX + halfWidth, this.boundsY + halfHeight, halfWidth, halfHeight, this.depth + 1);
            }
            this.topRight.addSegment(x, y, x2, y2);
        } else if (SegmentQuadTree.isInsideRect(x, y, x2, y2, this.boundsX, this.boundsY, halfWidth, halfHeight)) {
            if (this.bottomLeft == null) {
                this.bottomLeft = new SegmentQuadTree(this.boundsX, this.boundsY, halfWidth, halfHeight, this.depth + 1);
            }
            this.bottomLeft.addSegment(x, y, x2, y2);
        } else if (SegmentQuadTree.isInsideRect(x, y, x2, y2, this.boundsX + halfWidth, this.boundsY, halfWidth, halfHeight)) {
            if (this.bottomRight == null) {
                this.bottomRight = new SegmentQuadTree(this.boundsX + halfWidth, this.boundsY, halfWidth, halfHeight, this.depth + 1);
            }
            this.bottomRight.addSegment(x, y, x2, y2);
        } else {
            this.segments.add(x, y, x2, y2);
        }
    }

    public boolean intersects(float x, float y, float x2, float y2) {
        int count = this.segments.size;
        if ((this.isSplit || count > 16) && !this.intersectsBounds(x, y, x2, y2)) {
            return false;
        }
        float[] items = this.segments.items;
        for (int j = 0; j < count; j += 4) {
            if (!PolygonGeometry.segmentsIntersect(x, y, x2, y2, items[j], items[j + 1], items[j + 2], items[j + 3])) continue;
            return true;
        }
        return this.topLeft != null && this.topLeft.intersects(x, y, x2, y2) || this.topRight != null && this.topRight.intersects(x, y, x2, y2) || this.bottomLeft != null && this.bottomLeft.intersects(x, y, x2, y2) || this.bottomRight != null && this.bottomRight.intersects(x, y, x2, y2);
    }

    public boolean containsSegment(float x, float y, float x2, float y2) {
        int count = this.segments.size;
        if ((this.isSplit || count > 16) && !this.intersectsBounds(x, y, x2, y2)) {
            return false;
        }
        float[] items = this.segments.items;
        for (int j = 0; j < count; j += 4) {
            float startX = items[j];
            float startY = items[j + 1];
            float endX = items[j + 2];
            float endY = items[j + 3];
            if ((x != startX || y != startY || x2 != endX || y2 != endY) && (x != endX || y != endY || x2 != startX || y2 != startY)) continue;
            return true;
        }
        return this.topLeft != null && this.topLeft.containsSegment(x, y, x2, y2) || this.topRight != null && this.topRight.containsSegment(x, y, x2, y2) || this.bottomLeft != null && this.bottomLeft.containsSegment(x, y, x2, y2) || this.bottomRight != null && this.bottomRight.containsSegment(x, y, x2, y2);
    }

    public static boolean isInsideRect(float x, float y, float x2, float y2, float rectX, float rectY, float rectWidth, float rectHeight) {
        float minX = Math.min(x, x2);
        float maxX = Math.max(x, x2);
        float minY = Math.min(y, y2);
        float maxY = Math.max(y, y2);
        return minX > rectX && minX < rectX + rectWidth && maxX > rectX && maxX < rectX + rectWidth && minY > rectY && minY < rectY + rectHeight && maxY > rectY && maxY < rectY + rectHeight;
    }

    private boolean intersectsBounds(float x, float y, float x2, float y2) {
        return Intersector.intersectSegmentRectangle(x, y, x2, y2, this.boundsRect);
    }
}

