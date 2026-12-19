package com.ownProject.rigflow.editor.puppet;

import java.util.Arrays;

/**
 * Delta pose stored at a parameter grid knot for bones, warp deformers, or slot opacity.
 */
public record KeyformPose(
        float dx,
        float dy,
        float dRotation,
        float dScaleX,
        float dScaleY,
        float opacityDelta,
        float[] warpDeltaControlPoints) {

    public static final KeyformPose IDENTITY = new KeyformPose(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, null);

    public KeyformPose {
        warpDeltaControlPoints = warpDeltaControlPoints == null
                ? null
                : Arrays.copyOf(warpDeltaControlPoints, warpDeltaControlPoints.length);
    }

    public static KeyformPose lerp(KeyformPose a, KeyformPose b, float t) {
        KeyformPose pa = a != null ? a : IDENTITY;
        KeyformPose pb = b != null ? b : IDENTITY;
        float[] warp = null;
        if (pa.warpDeltaControlPoints != null || pb.warpDeltaControlPoints != null) {
            int len = Math.max(
                    pa.warpDeltaControlPoints != null ? pa.warpDeltaControlPoints.length : 0,
                    pb.warpDeltaControlPoints != null ? pb.warpDeltaControlPoints.length : 0);
            warp = new float[len];
            for (int i = 0; i < len; i++) {
                float va = (pa.warpDeltaControlPoints != null && i < pa.warpDeltaControlPoints.length) ? pa.warpDeltaControlPoints[i] : 0.0f;
                float vb = (pb.warpDeltaControlPoints != null && i < pb.warpDeltaControlPoints.length) ? pb.warpDeltaControlPoints[i] : 0.0f;
                warp[i] = va + (vb - va) * t;
            }
        }
        return new KeyformPose(
                pa.dx + (pb.dx - pa.dx) * t,
                pa.dy + (pb.dy - pa.dy) * t,
                pa.dRotation + (pb.dRotation - pa.dRotation) * t,
                pa.dScaleX + (pb.dScaleX - pa.dScaleX) * t,
                pa.dScaleY + (pb.dScaleY - pa.dScaleY) * t,
                pa.opacityDelta + (pb.opacityDelta - pa.opacityDelta) * t,
                warp);
    }

    public static KeyformPose add(KeyformPose a, KeyformPose b) {
        KeyformPose pa = a != null ? a : IDENTITY;
        KeyformPose pb = b != null ? b : IDENTITY;
        float[] warp = combineWarp(pa.warpDeltaControlPoints, pb.warpDeltaControlPoints, 1.0f);
        return new KeyformPose(
                pa.dx + pb.dx,
                pa.dy + pb.dy,
                pa.dRotation + pb.dRotation,
                pa.dScaleX + pb.dScaleX,
                pa.dScaleY + pb.dScaleY,
                pa.opacityDelta + pb.opacityDelta,
                warp);
    }

    public static KeyformPose sub(KeyformPose a, KeyformPose b) {
        KeyformPose pa = a != null ? a : IDENTITY;
        KeyformPose pb = b != null ? b : IDENTITY;
        float[] warp = combineWarp(pa.warpDeltaControlPoints, pb.warpDeltaControlPoints, -1.0f);
        return new KeyformPose(
                pa.dx - pb.dx,
                pa.dy - pb.dy,
                pa.dRotation - pb.dRotation,
                pa.dScaleX - pb.dScaleX,
                pa.dScaleY - pb.dScaleY,
                pa.opacityDelta - pb.opacityDelta,
                warp);
    }

    public KeyformPose mirrorHorizontal(int warpCols, int warpRows) {
        float[] mirroredWarp = null;
        if (this.warpDeltaControlPoints != null && warpCols >= 2 && warpRows >= 2
                && this.warpDeltaControlPoints.length >= warpCols * warpRows * 2) {
            mirroredWarp = new float[this.warpDeltaControlPoints.length];
            for (int r = 0; r < warpRows; r++) {
                for (int c = 0; c < warpCols; c++) {
                    int mc = (warpCols - 1) - c;
                    int src = (r * warpCols + c) * 2;
                    int dst = (r * warpCols + mc) * 2;
                    mirroredWarp[dst] = -this.warpDeltaControlPoints[src];
                    mirroredWarp[dst + 1] = this.warpDeltaControlPoints[src + 1];
                }
            }
        }
        return new KeyformPose(-this.dx, this.dy, -this.dRotation, this.dScaleX, this.dScaleY, this.opacityDelta, mirroredWarp);
    }

    private static float[] combineWarp(float[] a, float[] b, float signB) {
        if (a == null && b == null) {
            return null;
        }
        int len = Math.max(a != null ? a.length : 0, b != null ? b.length : 0);
        float[] out = new float[len];
        for (int i = 0; i < len; i++) {
            float va = (a != null && i < a.length) ? a[i] : 0.0f;
            float vb = (b != null && i < b.length) ? b[i] : 0.0f;
            out[i] = va + vb * signB;
        }
        return out;
    }
}
