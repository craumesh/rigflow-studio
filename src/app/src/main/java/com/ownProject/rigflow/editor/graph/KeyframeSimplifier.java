package com.ownProject.rigflow.editor.graph;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.Arrays;

/**
 * Curve-aware Ramer-Douglas-Peucker (RDP) keyframe simplifier for dense baked,
 * lip-synced, or captured animation timelines. Always preserves endpoints and stepped cuts.
 */
public final class KeyframeSimplifier {
    private KeyframeSimplifier() {
    }

    public static boolean[] computeKeepMask(float[] times, float[][] values, boolean[] stepped, float tolerance) {
        int n = times != null ? times.length : 0;
        boolean[] keep = new boolean[n];
        if (n == 0) {
            return keep;
        }
        if (n <= 2) {
            Arrays.fill(keep, true);
            return keep;
        }
        keep[0] = true;
        keep[n - 1] = true;
        for (int i = 1; i < n - 1; i++) {
            if (stepped != null && i < stepped.length && stepped[i]) {
                keep[i] = true;
            }
        }
        float tol = Math.max(0.0f, tolerance);
        int segStart = 0;
        for (int i = 1; i < n; i++) {
            if (keep[i]) {
                simplifySegment(times, values, keep, segStart, i, tol);
                segStart = i;
            }
        }
        return keep;
    }

    private static void simplifySegment(float[] times, float[][] values, boolean[] keep, int start, int end, float tolerance) {
        if (end - start <= 1) {
            return;
        }
        float t0 = times[start];
        float dt = times[end] - t0;
        int channels = values.length;
        int worstIndex = -1;
        float worstError = tolerance;

        for (int i = start + 1; i < end; i++) {
            float alpha = dt > 1.0e-6f ? (times[i] - t0) / dt : 0.0f;
            float errSq = 0.0f;
            for (int c = 0; c < channels; c++) {
                float v0 = values[c][start];
                float v1 = values[c][end];
                float interp = v0 + (v1 - v0) * alpha;
                float diff = values[c][i] - interp;
                errSq += diff * diff;
            }
            float err = (float) Math.sqrt(errSq);
            if (err > worstError) {
                worstError = err;
                worstIndex = i;
            }
        }
        if (worstIndex != -1) {
            keep[worstIndex] = true;
            simplifySegment(times, values, keep, start, worstIndex, tolerance);
            simplifySegment(times, values, keep, worstIndex, end, tolerance);
        }
    }

    public static int channelCountFor(Class<?> timelineClass) {
        if (timelineClass == RotateTimeline.class
                || timelineClass == IkConstraintTimeline.class
                || timelineClass == PathConstraintPositionTimeline.class
                || timelineClass == PathConstraintSpacingTimeline.class) {
            return 1;
        }
        if (timelineClass == TranslateTimeline.class
                || timelineClass == ScaleTimeline.class
                || timelineClass == ShearTimeline.class
                || timelineClass == PathConstraintMixTimeline.class) {
            return 2;
        }
        if (timelineClass == TransformConstraintTimeline.class) {
            return 4;
        }
        return 0;
    }

    public static int simplifyTimeline(TimelineModel timeline, float tolerance, boolean recordUndo) {
        if (timeline == null || timeline.keys == null || timeline.keys.size <= 2) {
            return 0;
        }
        int channels = channelCountFor(timeline.timelineClass);
        if (channels == 0) {
            return 0;
        }
        Array<AnimationKey> keys = timeline.keys;
        int n = keys.size;
        float[] times = new float[n];
        float[][] values = new float[channels][n];
        boolean[] stepped = new boolean[n];
        for (int i = 0; i < n; i++) {
            AnimationKey k = keys.get(i);
            times[i] = k.time;
            stepped[i] = k.curveType == CurveType.stepped;
            values[0][i] = k.value1;
            if (channels > 1) values[1][i] = k.value2;
            if (channels > 2) values[2][i] = k.value3;
            if (channels > 3) values[3][i] = k.value4;
        }
        boolean[] keep = computeKeepMask(times, values, stepped, tolerance);
        int removeCount = 0;
        for (boolean b : keep) {
            if (!b) {
                removeCount++;
            }
        }
        if (removeCount == 0) {
            return 0;
        }
        if (recordUndo && EditorGlobals.editor != null) {
            UndoManager.record(keys);
        }
        for (int i = n - 1; i >= 0; i--) {
            if (!keep[i]) {
                keys.removeIndex(i);
            }
        }
        return removeCount;
    }

    public static int simplifyAnimation(AnimationModel animation, float tolerance, boolean recordUndo) {
        if (animation == null || animation.timelineGroups == null) {
            return 0;
        }
        int totalRemoved = 0;
        for (int g = 0; g < animation.timelineGroups.size; g++) {
            TimelineGroupModel group = animation.timelineGroups.get(g);
            if (group == null || group.timelines == null) {
                continue;
            }
            boolean groupChanged = false;
            for (int t = 0; t < group.timelines.size; t++) {
                int removed = simplifyTimeline(group.timelines.get(t), tolerance, recordUndo);
                if (removed > 0) {
                    totalRemoved += removed;
                    groupChanged = true;
                }
            }
            if (groupChanged) {
                group.refreshTimeline();
            }
        }
        return totalRemoved;
    }
}
