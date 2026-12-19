package com.ownProject.rigflow.editor.runtime.animation;
import com.badlogic.gdx.math.MathUtils;

public abstract class CurveTimeline implements Timeline {
    public final float[] curves;

    public CurveTimeline(int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frameCount must be > 0: " + frameCount);
        }
        this.curves = new float[(frameCount - 1) * 19];
    }

    public final int getFrameCount() {
        return this.curves.length / 19 + 1;
    }

    public void setLinear(int frameIndex) {
        this.curves[frameIndex * 19] = 0.0f;
    }

    public void setStepped(int frameIndex) {
        this.curves[frameIndex * 19] = 1.0f;
    }

    public final float getCurveType(int frameIndex) {
        if ((frameIndex *= 19) == this.curves.length) {
            return 0.0f;
        }
        float type = this.curves[frameIndex];
        if (type == 0.0f) {
            return 0.0f;
        }
        if (type == 1.0f) {
            return 1.0f;
        }
        return 2.0f;
    }

    public void setCurve(int frameIndex, float cx1, float cy1, float cx2, float cy2) {
        float baseX = (-cx1 * 2.0f + cx2) * 0.03f;
        float pointX = (-cy1 * 2.0f + cy2) * 0.03f;
        cx2 = ((cx1 - cx2) * 3.0f + 1.0f) * 0.006f;
        cy2 = ((cy1 - cy2) * 3.0f + 1.0f) * 0.006f;
        float ddfx = baseX * 2.0f + cx2;
        float ddfy = pointX * 2.0f + cy2;
        cx1 = cx1 * 0.3f + baseX + cx2 * 0.16666667f;
        cy1 = cy1 * 0.3f + pointX + cy2 * 0.16666667f;
        frameIndex *= 19;
        float[] curveData = this.curves;
        this.curves[frameIndex++] = 2.0f;
        pointX = cx1;
        float pointY = cy1;
        int end = frameIndex + 19 - 1;
        while (frameIndex < end) {
            curveData[frameIndex] = pointX;
            curveData[frameIndex + 1] = pointY;
            cx1 += ddfx;
            cy1 += ddfy;
            ddfx += cx2;
            ddfy += cy2;
            pointX += cx1;
            pointY += cy1;
            frameIndex += 2;
        }
    }

    public final float getCurvePercent(int frameIndex, float percent) {
        percent = MathUtils.clamp(percent, 0.0f, 1.0f);
        float[] curveData = this.curves;
        float curveX = curveData[frameIndex *= 19];
        if (curveX == 0.0f) {
            return percent;
        }
        if (curveX == 1.0f) {
            return 0.0f;
        }
        curveX = 0.0f;
        int start = ++frameIndex;
        int end = frameIndex + 19 - 1;
        while (frameIndex < end) {
            curveX = curveData[frameIndex];
            if (curveX >= percent) {
                if (frameIndex == start) {
                    return curveData[frameIndex + 1] * percent / curveX;
                }
                float prevX = curveData[frameIndex - 2];
                float prevY = curveData[frameIndex - 1];
                return prevY + (curveData[frameIndex + 1] - prevY) * (percent - prevX) / (curveX - prevX);
            }
            frameIndex += 2;
        }
        float lastY = curveData[frameIndex - 1];
        return lastY + (1.0f - lastY) * (percent - curveX) / (1.0f - curveX);
    }
}

