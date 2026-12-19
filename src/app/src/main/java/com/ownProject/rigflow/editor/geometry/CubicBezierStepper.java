package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class CubicBezierStepper {
    private int segments;
    private int currentStep;
    private float startX;
    private float startY;
    public float curX;
    public float curY;
    private float initDfx;
    private float initDfy;
    private float dfx;
    private float dfy;
    private float initDdfx;
    private float initDdfy;
    private float ddfx;
    private float ddfy;
    private float initDddfx;
    private float initDddfy;
    private float dddfx;
    private float dddfy;
    private Vector2 point = new Vector2();

    public void initFromVertices(float[] vertices, int start, int end, int segmentCount) {
        float x1 = vertices[start];
        float y1 = vertices[start + 1];
        float cx1 = vertices[start + 2];
        float cy1 = vertices[start + 3];
        float cx2 = vertices[end - 2];
        float cy2 = vertices[end - 1];
        float x2 = vertices[end];
        float y2 = vertices[end + 1];
        this.init(x1, y1, cx1, cy1, cx2, cy2, x2, y2, segmentCount);
    }

    public void init(float x1, float y1, float cx1, float cy1, float cx2, float cy2, float x2, float y2, int segmentCount) {
        this.segments = segmentCount;
        this.currentStep = 0;
        float subdivStep = 1.0f / segmentCount;
        float stepSquared = subdivStep * subdivStep;
        float stepCopy = subdivStep;
        float stepCubed = stepCopy * stepCopy * subdivStep;
        subdivStep = 3.0f * subdivStep;
        float threeStepSquared = 3.0f * stepSquared;
        stepSquared = 6.0f * stepSquared;
        float sixStepCubed = 6.0f * stepCubed;
        float accelX = x1 - cx1 * 2.0f + cx2;
        float accelY = y1 - cy1 * 2.0f + cy2;
        cx2 = (cx1 - cx2) * 3.0f - x1 + x2;
        cy2 = (cy1 - cy2) * 3.0f - y1 + y2;
        this.startX = x1;
        this.startY = y1;
        this.initDfx = (cx1 - x1) * subdivStep + accelX * threeStepSquared + cx2 * stepCubed;
        this.initDfy = (cy1 - y1) * subdivStep + accelY * threeStepSquared + cy2 * stepCubed;
        this.initDdfx = accelX * stepSquared + cx2 * sixStepCubed;
        this.initDdfy = accelY * stepSquared + cy2 * sixStepCubed;
        this.initDddfx = cx2 * sixStepCubed;
        this.initDddfy = cy2 * sixStepCubed;
    }

    public void reset() {
        this.curX = this.startX;
        this.curY = this.startY;
        this.dfx = this.initDfx;
        this.dfy = this.initDfy;
        this.ddfx = this.initDdfx;
        this.ddfy = this.initDdfy;
        this.dddfx = this.initDddfx;
        this.dddfy = this.initDddfy;
        this.currentStep = 0;
    }

    public boolean hasNext() {
        return this.currentStep < this.segments;
    }

    public Vector2 next() {
        ++this.currentStep;
        this.curX += this.dfx;
        this.curY += this.dfy;
        this.dfx += this.ddfx;
        this.dfy += this.ddfy;
        this.ddfx += this.dddfx;
        this.ddfy += this.dddfy;
        this.point.x = this.curX;
        this.point.y = this.curY;
        return this.point;
    }

    public float findNearestT(float x, float y) {
        this.reset();
        float bestDist = Float.MAX_VALUE;
        int segmentIndex = 0;
        int bestIndex = 0;
        float prevX = this.curX;
        float prevY = this.curY;
        while (this.hasNext()) {
            this.next();
            Vector2 nearest = Intersector.nearestSegmentPoint(prevX, prevY, this.curX, this.curY, x, y, EditorGlobals.tempVec2B);
            prevX = nearest.dst(x, y);
            if (prevX < bestDist) {
                bestDist = prevX;
                bestIndex = segmentIndex;
            }
            if (this.hasNext()) {
                ++segmentIndex;
            }
            prevX = this.curX;
            prevY = this.curY;
        }
        return (float)bestIndex / (float)segmentIndex;
    }

    public float distanceTo(float x, float y) {
        this.reset();
        float minDist = Float.MAX_VALUE;
        float prevX = this.curX;
        float prevY = this.curY;
        while (this.hasNext()) {
            this.next();
            minDist = Math.min(minDist, Intersector.distanceSegmentPoint(prevX, prevY, this.curX, this.curY, x, y));
            prevX = this.curX;
            prevY = this.curY;
        }
        return minDist;
    }

    public static float[] split(float x1, float y1, float cx1, float cy1, float cx2, float cy2, float x2, float y2, float t) {
        float abX = x1 + t * (cx1 - x1);
        float abY = y1 + t * (cy1 - y1);
        cx1 += t * (cx2 - cx1);
        cy1 += t * (cy2 - cy1);
        cx2 += t * (x2 - cx2);
        cy2 += t * (y2 - cy2);
        float abcX = abX + t * (cx1 - abX);
        float abcY = abY + t * (cy1 - abY);
        cx1 += t * (cx2 - cx1);
        cy1 += t * (cy2 - cy1);
        float midX = abcX + t * (cx1 - abcX);
        t = abcY + t * (cy1 - abcY);
        return new float[]{x1, y1, abX, abY, abcX, abcY, midX, t, midX, t, cx1, cy1, cx2, cy2, x2, y2};
    }
}

