package com.ownProject.rigflow.editor.deform;

import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.pose.PoseMirrorMapper;
import java.util.Arrays;
import java.util.List;

/**
 * Brush-driven weight smoothing, sharpening, GPU 4-bone pruning, and L/R symmetric weight mirroring.
 */
public final class WeightBrushAndSymmetryEngine {
    private WeightBrushAndSymmetryEngine() {
    }

    public static int smoothWeights(
            WeightVertex wv,
            short[] triangles,
            float[] vertices,
            float cx,
            float cy,
            float radius,
            float strength) {
        if (wv == null || wv.weights == null || wv.bones == null || vertices == null || radius <= 0.0f) {
            return 0;
        }
        int vertCount = Math.min(wv.weights.size, vertices.length / 2);
        int boneCount = wv.bones.size;
        if (vertCount == 0 || boneCount == 0) {
            return 0;
        }
        float alpha = Math.max(0.0f, Math.min(1.0f, strength));
        float rSq = radius * radius;
        List<int[]> neighbors = SculptBrushEngine.buildAdjacency(vertCount, triangles);

        float[][] snapshot = new float[vertCount][boneCount];
        for (int v = 0; v < vertCount; v++) {
            WeightedVertexData d = wv.weights.get(v);
            for (int b = 0; b < Math.min(boneCount, d.floatItems.size); b++) {
                snapshot[v][b] = d.floatItems.get(b);
            }
        }

        int modified = 0;
        for (int v = 0; v < vertCount; v++) {
            float dx = vertices[v * 2] - cx;
            float dy = vertices[v * 2 + 1] - cy;
            float dSq = dx * dx + dy * dy;
            if (dSq >= rSq) {
                continue;
            }
            int[] nb = neighbors.get(v);
            if (nb.length == 0) {
                continue;
            }
            float w = SculptBrushEngine.evaluateFalloff((float) Math.sqrt(dSq) / radius, SculptBrushEngine.FalloffCurve.SMOOTHSTEP) * alpha;
            WeightedVertexData target = wv.weights.get(v);
            ensureSize(target, boneCount);
            for (int b = 0; b < boneCount; b++) {
                float avg = 0.0f;
                for (int nIdx : nb) {
                    avg += snapshot[nIdx][b];
                }
                avg /= nb.length;
                float next = snapshot[v][b] + (avg - snapshot[v][b]) * w;
                target.floatItems.set(b, Math.max(0.0f, next));
            }
            normalize(target, boneCount);
            modified++;
        }
        return modified;
    }

    public static int sharpenWeights(
            WeightVertex wv,
            float[] vertices,
            float cx,
            float cy,
            float radius,
            float strength) {
        if (wv == null || wv.weights == null || wv.bones == null || vertices == null || radius <= 0.0f) {
            return 0;
        }
        int vertCount = Math.min(wv.weights.size, vertices.length / 2);
        int boneCount = wv.bones.size;
        if (vertCount == 0 || boneCount == 0) {
            return 0;
        }
        float alpha = Math.max(0.0f, Math.min(1.0f, strength));
        float rSq = radius * radius;
        int modified = 0;

        for (int v = 0; v < vertCount; v++) {
            float dx = vertices[v * 2] - cx;
            float dy = vertices[v * 2 + 1] - cy;
            float dSq = dx * dx + dy * dy;
            if (dSq >= rSq) {
                continue;
            }
            float w = SculptBrushEngine.evaluateFalloff((float) Math.sqrt(dSq) / radius, SculptBrushEngine.FalloffCurve.SMOOTHSTEP) * alpha;
            float exponent = 1.0f + 2.0f * w;
            WeightedVertexData target = wv.weights.get(v);
            ensureSize(target, boneCount);
            for (int b = 0; b < boneCount; b++) {
                float val = Math.max(0.0f, target.floatItems.get(b));
                target.floatItems.set(b, (float) Math.pow(val, exponent));
            }
            normalize(target, boneCount);
            modified++;
        }
        return modified;
    }

    /** Prunes every vertex to at most {@code maxBones} strongest influences and re-normalizes to 1.0. */
    public static int pruneToMaxBones(WeightVertex wv, int maxBones) {
        if (wv == null || wv.weights == null || wv.bones == null) {
            return 0;
        }
        int cap = Math.max(1, maxBones);
        int boneCount = wv.bones.size;
        int modified = 0;
        for (int v = 0; v < wv.weights.size; v++) {
            WeightedVertexData d = wv.weights.get(v);
            int n = Math.min(boneCount, d.floatItems.size);
            int active = 0;
            for (int b = 0; b < n; b++) {
                if (d.floatItems.get(b) > 1.0E-6f) {
                    active++;
                }
            }
            if (active <= cap) {
                continue;
            }
            Integer[] order = new Integer[n];
            for (int b = 0; b < n; b++) {
                order[b] = b;
            }
            Arrays.sort(order, (a, b) -> Float.compare(d.floatItems.get(b), d.floatItems.get(a)));
            for (int k = cap; k < n; k++) {
                d.floatItems.set(order[k], 0.0f);
            }
            normalize(d, n);
            modified++;
        }
        return modified;
    }

    /**
     * Copies bone weights symmetrically across {@code axisX}, swapping paired L/R bones via
     * {@link PoseMirrorMapper#findMirrorName(String)}.
     */
    public static int mirrorWeightsAcrossAxis(
            WeightVertex wv,
            float[] vertices,
            float axisX,
            float tolerance,
            boolean leftToRight) {
        if (wv == null || wv.weights == null || wv.bones == null || vertices == null) {
            return 0;
        }
        int vertCount = Math.min(wv.weights.size, vertices.length / 2);
        int boneCount = wv.bones.size;
        if (vertCount == 0 || boneCount == 0) {
            return 0;
        }
        int[] bonePartner = new int[boneCount];
        for (int b = 0; b < boneCount; b++) {
            BoneModel bm = wv.bones.get(b);
            String partnerName = bm != null ? PoseMirrorMapper.findMirrorName(bm.name) : null;
            int found = b;
            if (partnerName != null) {
                for (int j = 0; j < boneCount; j++) {
                    BoneModel cand = wv.bones.get(j);
                    if (cand != null && partnerName.equals(cand.name)) {
                        found = j;
                        break;
                    }
                }
            }
            bonePartner[b] = found;
        }

        float tolSq = Math.max(0.0f, tolerance) * Math.max(0.0f, tolerance);
        int mirrored = 0;
        for (int src = 0; src < vertCount; src++) {
            float sx = vertices[src * 2];
            float sy = vertices[src * 2 + 1];
            boolean isSourceSide = leftToRight ? (sx < axisX - 1.0E-4f) : (sx > axisX + 1.0E-4f);
            if (!isSourceSide) {
                continue;
            }
            float mx = 2.0f * axisX - sx;
            int bestDst = -1;
            float bestDistSq = tolSq;
            for (int dst = 0; dst < vertCount; dst++) {
                if (dst == src) {
                    continue;
                }
                float dx = vertices[dst * 2] - mx;
                float dy = vertices[dst * 2 + 1] - sy;
                float dSq = dx * dx + dy * dy;
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq;
                    bestDst = dst;
                }
            }
            if (bestDst < 0) {
                continue;
            }
            WeightedVertexData srcData = wv.weights.get(src);
            WeightedVertexData dstData = wv.weights.get(bestDst);
            ensureSize(srcData, boneCount);
            ensureSize(dstData, boneCount);
            for (int b = 0; b < boneCount; b++) {
                dstData.floatItems.set(b, 0.0f);
            }
            for (int b = 0; b < boneCount; b++) {
                int targetBone = bonePartner[b];
                dstData.floatItems.set(targetBone, dstData.floatItems.get(targetBone) + srcData.floatItems.get(b));
            }
            normalize(dstData, boneCount);
            mirrored++;
        }
        return mirrored;
    }

    private static void ensureSize(WeightedVertexData d, int size) {
        while (d.floatItems.size < size) {
            d.floatItems.add(0.0f);
        }
    }

    private static void normalize(WeightedVertexData d, int count) {
        float sum = 0.0f;
        for (int i = 0; i < count; i++) {
            sum += d.floatItems.get(i);
        }
        if (sum > 1.0E-6f) {
            float inv = 1.0f / sum;
            for (int i = 0; i < count; i++) {
                d.floatItems.set(i, d.floatItems.get(i) * inv);
            }
        } else if (count > 0) {
            d.floatItems.set(0, 1.0f);
        }
    }
}
