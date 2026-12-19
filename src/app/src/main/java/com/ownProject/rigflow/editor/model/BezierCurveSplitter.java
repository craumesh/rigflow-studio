package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.undo.UndoManager;

/**
 * Splits neighbor Bezier animation curves via De Casteljau subdivision when inserting intermediate keys.
 */
public final class BezierCurveSplitter {
    private BezierCurveSplitter() {
    }

    public static void splitCurveStart(AnimationKey animationKey, float cx1, float cy1, float cx2, float cy2, float t) {
        float x01 = cx1 * t;
        float y01 = cy1 * t;
        float x12 = (cx2 - cx1) * t + cx1;
        float y12 = (cy2 - cy1) * t + cy1;
        float x23 = (1.0f - cx2) * t + cx2;
        float y23 = (1.0f - cy2) * t + cy2;
        float x012 = (x12 - x01) * t + x01;
        float y012 = (y12 - y01) * t + y01;
        float x123 = (x23 - x12) * t + x12;
        float y123 = (y23 - y12) * t + y12;
        float splitX = (x123 - x012) * t + x012;
        float splitY = (y123 - y012) * t + y012;
        animationKey.cx1 = x01 / splitX;
        animationKey.cy1 = y01 / splitY;
        animationKey.cx2 = x012 / splitX;
        animationKey.cy2 = splitY <= 0.0f ? 0.0f : y012 / splitY;
    }

    public static void splitCurveEnd(AnimationKey animationKey, float cx1, float cy1, float cx2, float cy2, float t) {
        float x01 = cx1 * t;
        float y01 = cy1 * t;
        float x12 = (cx2 - cx1) * t + cx1;
        float y12 = (cy2 - cy1) * t + cy1;
        float x23 = (1.0f - cx2) * t + cx2;
        float y23 = (1.0f - cy2) * t + cy2;
        float x012 = (x12 - x01) * t + x01;
        float y012 = (y12 - y01) * t + y01;
        float x123 = (x23 - x12) * t + x12;
        float y123 = (y23 - y12) * t + y12;
        float splitX = (x123 - x012) * t + x012;
        float splitY = (y123 - y012) * t + y012;
        float remainingX = 1.0f - splitX;
        float remainingY = 1.0f - splitY;
        animationKey.cx1 = (x123 - splitX) / remainingX;
        animationKey.cy1 = (y123 - splitY) / remainingY;
        animationKey.cx2 = (x23 - splitX) / remainingX;
        animationKey.cy2 = (y23 - splitY) / remainingY;
        if (Float.isNaN(animationKey.cx1) || Float.isInfinite(animationKey.cx1) || Float.isNaN(animationKey.cy1) || Float.isInfinite(animationKey.cy1) || Float.isNaN(animationKey.cx2) || Float.isInfinite(animationKey.cx2) || Float.isNaN(animationKey.cy2) || Float.isInfinite(animationKey.cy2)) {
            animationKey.cx1 = 0.25f;
            animationKey.cy1 = 0.0f;
            animationKey.cx2 = 0.75f;
            animationKey.cy2 = 1.0f;
        }
    }

    public static void splitNeighborCurve(TimelineModel timelineModel, AnimationKey newKey) {
        for (int j = timelineModel.keys.size - 1; j >= 0; --j) {
            AnimationKey prevKey = timelineModel.keys.get(j);
            if (timelineModel.keys.get(j).time < newKey.time) {
                if (j == timelineModel.keys.size - 1) break;
                AnimationKey animationKey = timelineModel.keys.get(j + 1);
                if (animationKey.time == newKey.time) {
                    newKey.copyCurve(animationKey);
                    break;
                }
                if (prevKey.curveType == CurveType.curve) {
                    newKey.curveType = CurveType.curve;
                    UndoManager.record(prevKey);
                    float percent = (newKey.time - prevKey.time) / (animationKey.time - prevKey.time);
                    splitCurveEnd(newKey, prevKey.cx1, prevKey.cy1, prevKey.cx2, prevKey.cy2, percent);
                    splitCurveStart(prevKey, prevKey.cx1, prevKey.cy1, prevKey.cx2, prevKey.cy2, percent);
                    break;
                }
                if (prevKey.curveType != CurveType.stepped) break;
                newKey.curveType = CurveType.stepped;
                break;
            }
        }
    }
}
