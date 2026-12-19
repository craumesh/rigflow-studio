package com.ownProject.rigflow.editor.deform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Sidecar manager for cross-mesh {@link VertexGlueLink} seam stitching and solver.
 */
public final class VertexGlueManager {
    private static final Map<String, VertexGlueLink> LINKS = new LinkedHashMap<>();

    private VertexGlueManager() {
    }

    public static synchronized void add(VertexGlueLink link) {
        Objects.requireNonNull(link, "link must not be null");
        LINKS.put(link.id(), link);
    }

    public static synchronized boolean remove(String id) {
        return id != null && LINKS.remove(id) != null;
    }

    public static synchronized List<VertexGlueLink> all() {
        return new ArrayList<>(LINKS.values());
    }

    public static synchronized List<VertexGlueLink> forSkeleton(String skeletonName) {
        String key = skeletonName == null ? "" : skeletonName;
        List<VertexGlueLink> out = new ArrayList<>();
        for (VertexGlueLink l : LINKS.values()) {
            if (l.skeletonName().isEmpty() || l.skeletonName().equals(key)) {
                out.add(l);
            }
        }
        return out;
    }

    public static synchronized void clear() {
        LINKS.clear();
    }

    public static List<VertexGlueLink> autoGlueSeam(
            String skeletonName,
            String slotA,
            float[] vertsA,
            int strideA,
            String slotB,
            float[] vertsB,
            int strideB,
            float maxDistance,
            float weightA) {
        List<VertexGlueLink> created = new ArrayList<>();
        if (vertsA == null || vertsB == null || strideA < 2 || strideB < 2 || maxDistance < 0.0f) {
            return created;
        }
        int countA = vertsA.length / strideA;
        int countB = vertsB.length / strideB;
        float maxDistSq = maxDistance * maxDistance;
        for (int a = 0; a < countA; a++) {
            float ax = vertsA[a * strideA];
            float ay = vertsA[a * strideA + 1];
            int bestB = -1;
            float bestDistSq = maxDistSq;
            for (int b = 0; b < countB; b++) {
                float dx = vertsB[b * strideB] - ax;
                float dy = vertsB[b * strideB + 1] - ay;
                float dSq = dx * dx + dy * dy;
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq;
                    bestB = b;
                }
            }
            if (bestB >= 0) {
                String id = "glue-" + UUID.randomUUID().toString().substring(0, 8);
                VertexGlueLink link = new VertexGlueLink(id, skeletonName, slotA, a, slotB, bestB, weightA, true);
                add(link);
                created.add(link);
            }
        }
        return created;
    }

    public static int solveGlue(float[] vertsA, int strideA, float[] vertsB, int strideB, List<VertexGlueLink> links) {
        if (vertsA == null || vertsB == null || links == null || links.isEmpty()) {
            return 0;
        }
        int countA = vertsA.length / strideA;
        int countB = vertsB.length / strideB;
        int solved = 0;
        for (VertexGlueLink link : links) {
            if (!link.enabled() || link.vertexIndexA() >= countA || link.vertexIndexB() >= countB) {
                continue;
            }
            int oa = link.vertexIndexA() * strideA;
            int ob = link.vertexIndexB() * strideB;
            float wA = link.weightA();
            float wB = 1.0f - wA;
            float mx = vertsA[oa] * wA + vertsB[ob] * wB;
            float my = vertsA[oa + 1] * wA + vertsB[ob + 1] * wB;
            vertsA[oa] = mx;
            vertsA[oa + 1] = my;
            vertsB[ob] = mx;
            vertsB[ob + 1] = my;
            solved++;
        }
        return solved;
    }
}
