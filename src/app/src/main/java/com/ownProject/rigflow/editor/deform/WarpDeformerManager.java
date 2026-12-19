package com.ownProject.rigflow.editor.deform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Thread-safe sidecar registry managing hierarchical {@link WarpDeformer} chains with
 * cycle rejection and zero-overhead slot deformation hooks.
 */
public final class WarpDeformerManager {
    private static final int MAX_HIERARCHY_DEPTH = 32;
    private static final Map<String, WarpDeformer> DEFORMERS = new LinkedHashMap<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private WarpDeformerManager() {
    }

    public static synchronized void addOrUpdate(WarpDeformer deformer) {
        Objects.requireNonNull(deformer, "deformer must not be null");
        if (deformer.parentDeformerId != null && wouldCreateCycle(deformer.id, deformer.parentDeformerId)) {
            throw new IllegalArgumentException("Parent assignment would create a warp deformer cycle");
        }
        DEFORMERS.put(deformer.id, deformer);
        notifyListeners();
    }

    public static synchronized WarpDeformer get(String id) {
        return id == null ? null : DEFORMERS.get(id);
    }

    public static synchronized boolean remove(String id) {
        if (id == null) {
            return false;
        }
        WarpDeformer removed = DEFORMERS.remove(id);
        if (removed != null) {
            for (WarpDeformer other : DEFORMERS.values()) {
                if (id.equals(other.parentDeformerId)) {
                    other.parentDeformerId = null;
                }
            }
            notifyListeners();
            return true;
        }
        return false;
    }

    public static synchronized boolean setParent(String childId, String parentId) {
        WarpDeformer child = DEFORMERS.get(childId);
        if (child == null) {
            return false;
        }
        if (parentId == null || parentId.isBlank()) {
            child.parentDeformerId = null;
            notifyListeners();
            return true;
        }
        if (!DEFORMERS.containsKey(parentId) || wouldCreateCycle(childId, parentId)) {
            return false;
        }
        child.parentDeformerId = parentId;
        notifyListeners();
        return true;
    }

    public static synchronized boolean wouldCreateCycle(String childId, String candidateParentId) {
        if (childId == null || candidateParentId == null) {
            return false;
        }
        if (childId.equals(candidateParentId)) {
            return true;
        }
        String cursor = candidateParentId;
        int steps = 0;
        while (cursor != null && steps < MAX_HIERARCHY_DEPTH) {
            if (childId.equals(cursor)) {
                return true;
            }
            WarpDeformer d = DEFORMERS.get(cursor);
            cursor = d != null ? d.parentDeformerId : null;
            steps++;
        }
        return false;
    }

    public static synchronized boolean isEmpty() {
        return DEFORMERS.isEmpty();
    }

    public static synchronized List<WarpDeformer> all() {
        return new ArrayList<>(DEFORMERS.values());
    }

    public static synchronized List<WarpDeformer> forSkeleton(String skeletonName) {
        String key = skeletonName == null ? "" : skeletonName;
        List<WarpDeformer> out = new ArrayList<>();
        for (WarpDeformer d : DEFORMERS.values()) {
            if (d.skeletonName.isEmpty() || d.skeletonName.equals(key)) {
                out.add(d);
            }
        }
        return out;
    }

    /**
     * Resolves the ordered chain (child-first, walking upward through enclosing parents)
     * of enabled warp deformers applying to {@code slotName}.
     */
    public static synchronized List<WarpDeformer> resolveChainForSlot(String skeletonName, String slotName) {
        if (DEFORMERS.isEmpty() || slotName == null) {
            return List.of();
        }
        String sk = skeletonName == null ? "" : skeletonName;
        Set<String> visited = new LinkedHashSet<>();
        List<WarpDeformer> chain = new ArrayList<>();
        for (WarpDeformer d : DEFORMERS.values()) {
            if (!d.enabled || (!d.skeletonName.isEmpty() && !d.skeletonName.equals(sk))) {
                continue;
            }
            if (!d.targetSlotNames.contains(slotName)) {
                continue;
            }
            WarpDeformer cursor = d;
            int depth = 0;
            while (cursor != null && cursor.enabled && depth < MAX_HIERARCHY_DEPTH && visited.add(cursor.id)) {
                chain.add(cursor);
                cursor = cursor.parentDeformerId != null ? DEFORMERS.get(cursor.parentDeformerId) : null;
                depth++;
            }
        }
        return chain;
    }

    private static final ThreadLocal<float[][]> SOA_SCRATCH =
            ThreadLocal.withInitial(() -> new float[4][64]);

    public static void applyToSlotVertices(String skeletonName, String slotName,
            float[] worldVertices, int offset, int vertexCount, int stride) {
        if (DEFORMERS.isEmpty() || worldVertices == null || vertexCount <= 0 || stride < 2) {
            return;
        }
        List<WarpDeformer> chain = resolveChainForSlot(skeletonName, slotName);
        if (chain.isEmpty()) {
            return;
        }
        float[][] scratch = SOA_SCRATCH.get();
        if (scratch[0].length < vertexCount) {
            int cap = Math.max(vertexCount, scratch[0].length * 2);
            scratch[0] = new float[cap];
            scratch[1] = new float[cap];
            scratch[2] = new float[cap];
            scratch[3] = new float[cap];
        }
        float[] curX = scratch[0];
        float[] curY = scratch[1];
        float[] nxtX = scratch[2];
        float[] nxtY = scratch[3];
        SoaDeformBatch.packInterleavedToSoa(worldVertices, offset, stride, vertexCount, curX, curY);
        for (int i = 0; i < chain.size(); i++) {
            SoaDeformBatch.evaluateWarpBatch(chain.get(i), curX, curY, nxtX, nxtY, vertexCount);
            float[] tmpX = curX; curX = nxtX; nxtX = tmpX;
            float[] tmpY = curY; curY = nxtY; nxtY = tmpY;
        }
        SoaDeformBatch.unpackSoaToInterleaved(curX, curY, vertexCount, worldVertices, offset, stride);
    }

    public static synchronized void clear() {
        DEFORMERS.clear();
        notifyListeners();
    }

    public static synchronized String exportJson() {
        return WarpDeformer.toJsonArray(all());
    }

    public static synchronized int importJson(String json) {
        List<WarpDeformer> list = WarpDeformer.fromJsonArray(json);
        int count = 0;
        for (WarpDeformer d : list) {
            if (!d.id.isBlank()) {
                DEFORMERS.put(d.id, d);
                count++;
            }
        }
        if (count > 0) {
            notifyListeners();
        }
        return count;
    }

    public static synchronized void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static synchronized void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        List<Runnable> snapshot;
        synchronized (WarpDeformerManager.class) {
            snapshot = new ArrayList<>(LISTENERS);
        }
        for (Runnable r : snapshot) {
            r.run();
        }
    }
}
