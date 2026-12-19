package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class PointQuadTree implements Poolable {
    private static final Pool<PointQuadTree> pool = new Pool(128, 4096) {
        @Override
        public Object newObject() {
            return new PointQuadTree();
        }
    };
    private float boundsX;
    private float boundsY;
    private float boundsWidth;
    private float boundsHeight;
    private int depth;
    private int valueCount;
    private float[] values = new float[48];
    private PointQuadTree topLeft;
    private PointQuadTree topRight;
    private PointQuadTree bottomLeft;
    private PointQuadTree bottomRight;

    public void setBounds(float x, float y, float width, float height) {
        this.boundsX = x;
        this.boundsY = y;
        this.boundsWidth = width;
        this.boundsHeight = height;
    }

    public void add(float value, float pointX, float pointY) {
        int count = this.valueCount;
        if (count == -1) {
            this.addToChild(value, pointX, pointY);
            return;
        }
        if (this.depth < 8) {
            if (count == 48) {
                this.split(value, pointX, pointY);
                return;
            }
        } else if (count == this.values.length) {
            this.growValues();
        }
        this.values[count] = pointX;
        this.values[count + 1] = pointY;
        this.values[count + 2] = value;
        this.valueCount += 3;
    }

    private void split(float value, float pointX, float pointY) {
        float[] oldValues = this.values;
        for (int j = 0; j < 48; j += 3) {
            this.addToChild(oldValues[j + 2], oldValues[j], oldValues[j + 1]);
        }
        this.valueCount = -1;
        this.addToChild(value, pointX, pointY);
    }

    private void addToChild(float value, float pointX, float pointY) {
        float halfWidth = this.boundsWidth / 2.0f;
        float halfHeight = this.boundsHeight / 2.0f;
        PointQuadTree child;
        if (pointX < this.boundsX + halfWidth) {
            if (pointY < this.boundsY + halfHeight) {
                if (this.bottomLeft == null) {
                    this.bottomLeft = this.obtainChild(this.boundsX, this.boundsY, halfWidth, halfHeight, this.depth + 1);
                }
                child = this.bottomLeft;
            } else {
                if (this.topLeft == null) {
                    this.topLeft = this.obtainChild(this.boundsX, this.boundsY + halfHeight, halfWidth, halfHeight, this.depth + 1);
                }
                child = this.topLeft;
            }
        } else if (pointY < this.boundsY + halfHeight) {
            if (this.bottomRight == null) {
                this.bottomRight = this.obtainChild(this.boundsX + halfWidth, this.boundsY, halfWidth, halfHeight, this.depth + 1);
            }
            child = this.bottomRight;
        } else {
            if (this.topRight == null) {
                this.topRight = this.obtainChild(this.boundsX + halfWidth, this.boundsY + halfHeight, halfWidth, halfHeight, this.depth + 1);
            }
            child = this.topRight;
        }
        child.add(value, pointX, pointY);
    }

    private PointQuadTree obtainChild(float x, float y, float width, float height, int childDepth) {
        PointQuadTree child = pool.obtain();
        child.boundsX = x;
        child.boundsY = y;
        child.boundsWidth = width;
        child.boundsHeight = height;
        child.depth = childDepth;
        return child;
    }

    private void growValues() {
        float[] newValues = new float[this.valueCount + 30];
        EditorGlobals.arrayCopy(this.values, 0, newValues, 0, this.valueCount);
        this.values = newValues;
    }

    public void query(float x, float y, float radius, FloatArray results) {
        this.queryNode(x, y, radius * radius, x - radius, y - radius, radius * 2.0f, results);
    }

    private void queryNode(float x, float y, float radiusSquared, float minX, float minY, float size, FloatArray results) {
        for (PointQuadTree node = this; node != null; node = node.bottomRight) {
            if (!(node.boundsX < minX + size && node.boundsX + node.boundsWidth > minX && node.boundsY < minY + size && node.boundsY + node.boundsHeight > minY)) {
                return;
            }
            int count = node.valueCount;
            if (count != -1) {
                float[] nodeValues = node.values;
                for (int j = 0; j < count; j += 3) {
                    float dx = x - nodeValues[j];
                    float dy = y - nodeValues[j + 1];
                    float distanceSquared = dx * dx + dy * dy;
                    if (!(distanceSquared <= radiusSquared)) continue;
                    results.add(nodeValues[j + 2]);
                    results.add(1.0f - (float)Math.sqrt(distanceSquared / radiusSquared));
                }
                break;
            }
            if (node.topLeft != null) {
                node.topLeft.queryNode(x, y, radiusSquared, minX, minY, size, results);
            }
            if (node.bottomLeft != null) {
                node.bottomLeft.queryNode(x, y, radiusSquared, minX, minY, size, results);
            }
            if (node.topRight != null) {
                node.topRight.queryNode(x, y, radiusSquared, minX, minY, size, results);
            }
        }
    }

    @Override
    public void reset() {
        if (this.valueCount == -1) {
            if (this.topLeft != null) {
                pool.free(this.topLeft);
                this.topLeft = null;
            }
            if (this.bottomLeft != null) {
                pool.free(this.bottomLeft);
                this.bottomLeft = null;
            }
            if (this.topRight != null) {
                pool.free(this.topRight);
                this.topRight = null;
            }
            if (this.bottomRight != null) {
                pool.free(this.bottomRight);
                this.bottomRight = null;
            }
        }
        this.valueCount = 0;
        if (this.values.length > 48) {
            this.values = new float[48];
        }
    }
}

