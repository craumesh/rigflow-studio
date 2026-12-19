package com.ownProject.rigflow.editor.physics;

import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintSolver;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Thread-safe sidecar manager for 2D spring physics chains, keeping live solver state across
 * {@code updateRuntimeSkeleton} sync passes without modifying Kryo {@code @ModelField} layouts.
 */
public final class SpringPhysicsManager {
    private static final Map<String, SpringPhysicsConfig> CONFIGS = new LinkedHashMap<>();
    private static final Map<Skeleton, Map<String, SpringPhysicsConstraint>> SOLVER_CACHE = new IdentityHashMap<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static volatile boolean livePreviewEnabled = true;
    private static volatile float globalWindX = 0.0f;
    private static volatile float globalWindY = 0.0f;

    private SpringPhysicsManager() {
    }

    public static synchronized void addOrUpdate(SpringPhysicsConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        CONFIGS.put(config.id(), config);
        notifyListeners();
    }

    public static synchronized boolean remove(String id) {
        if (id == null) {
            return false;
        }
        SpringPhysicsConfig removed = CONFIGS.remove(id);
        if (removed != null) {
            for (Map<String, SpringPhysicsConstraint> cache : SOLVER_CACHE.values()) {
                cache.remove(id);
            }
            notifyListeners();
            return true;
        }
        return false;
    }

    public static synchronized void clear() {
        CONFIGS.clear();
        SOLVER_CACHE.clear();
        notifyListeners();
    }

    public static synchronized boolean isEmpty() {
        return CONFIGS.isEmpty();
    }

    public static synchronized List<SpringPhysicsConfig> all() {
        return new ArrayList<>(CONFIGS.values());
    }

    public static synchronized List<SpringPhysicsConfig> forSkeleton(String skeletonName) {
        String key = skeletonName == null ? "" : skeletonName;
        List<SpringPhysicsConfig> out = new ArrayList<>();
        for (SpringPhysicsConfig c : CONFIGS.values()) {
            if (c.skeletonName().isEmpty() || c.skeletonName().equals(key)) {
                out.add(c);
            }
        }
        return out;
    }

    public static synchronized SpringPhysicsConfig findForBone(String skeletonName, String boneName) {
        if (boneName == null) {
            return null;
        }
        String skel = skeletonName == null ? "" : skeletonName;
        for (SpringPhysicsConfig c : CONFIGS.values()) {
            if ((c.skeletonName().isEmpty() || c.skeletonName().equals(skel)) && c.boneNames().contains(boneName)) {
                return c;
            }
        }
        return null;
    }

    public static SpringPhysicsConfig createChainFromBone(BoneModel rootBone, int maxDepth, SpringPhysicsConfig.Preset preset) {
        if (rootBone == null || rootBone.skeleton == null) {
            return null;
        }
        List<String> chain = new ArrayList<>();
        BoneModel current = rootBone;
        int limit = Math.max(1, maxDepth);
        while (current != null && chain.size() < limit) {
            chain.add(current.name);
            BoneModel next = pickLongestChild(current);
            if (next == current) {
                break;
            }
            current = next;
        }
        String id = "phys-" + UUID.randomUUID().toString().substring(0, 8);
        String name = rootBone.name + "_physics";
        String skelName = rootBone.skeleton.name == null ? "" : rootBone.skeleton.name;
        SpringPhysicsConfig config = SpringPhysicsConfig.fromPreset(id, name, skelName, chain, preset);
        addOrUpdate(config);
        return config;
    }

    private static BoneModel pickLongestChild(BoneModel parent) {
        if (parent == null || parent.skeleton == null) {
            return null;
        }
        List<BoneModel> kids = directChildren(parent);
        if (kids.isEmpty()) {
            return null;
        }
        BoneModel best = kids.get(0);
        int bestDepth = subtreeDepth(best, 0);
        for (int i = 1; i < kids.size(); i++) {
            BoneModel candidate = kids.get(i);
            int d = subtreeDepth(candidate, 0);
            if (d > bestDepth) {
                best = candidate;
                bestDepth = d;
            }
        }
        return best;
    }

    private static List<BoneModel> directChildren(BoneModel parent) {
        List<BoneModel> out = new ArrayList<>();
        if (parent == null || parent.skeleton == null || parent.skeleton.bones == null) {
            return out;
        }
        for (int i = 0; i < parent.skeleton.bones.size; i++) {
            BoneModel b = parent.skeleton.bones.get(i);
            if (b != null && b.parent == parent) {
                out.add(b);
            }
        }
        return out;
    }

    private static int subtreeDepth(BoneModel node, int depth) {
        if (node == null || depth > 32) {
            return depth;
        }
        List<BoneModel> kids = directChildren(node);
        if (kids.isEmpty()) {
            return depth;
        }
        int max = depth;
        for (int i = 0; i < kids.size(); i++) {
            max = Math.max(max, subtreeDepth(kids.get(i), depth + 1));
        }
        return max;
    }

    public static boolean isLivePreviewEnabled() {
        return livePreviewEnabled;
    }

    public static void setLivePreviewEnabled(boolean enabled) {
        livePreviewEnabled = enabled;
        notifyListeners();
    }

    public static float getGlobalWindX() {
        return globalWindX;
    }

    public static float getGlobalWindY() {
        return globalWindY;
    }

    public static void setGlobalWind(float windX, float windY) {
        globalWindX = Float.isFinite(windX) ? windX : 0.0f;
        globalWindY = Float.isFinite(windY) ? windY : 0.0f;
    }

    public static synchronized boolean hasActivePhysics(SkeletonModel skeletonModel) {
        if (skeletonModel == null || CONFIGS.isEmpty()) {
            return false;
        }
        return skeletonModel.runtimeSkeleton.physicsConstraints.notEmpty();
    }

    /**
     * Synchronizes matching enabled physics configs onto {@code skeletonModel.runtimeSkeleton},
     * reusing stateful {@link SpringPhysicsConstraint} instances so live motion is preserved.
     */
    public static synchronized void syncToSkeleton(SkeletonModel skeletonModel) {
        if (skeletonModel == null) {
            return;
        }
        Skeleton runtime = skeletonModel.runtimeSkeleton;
        if (CONFIGS.isEmpty()) {
            return;
        }
        List<SpringPhysicsConfig> matching = forSkeleton(skeletonModel.name);
        if (matching.isEmpty()) {
            return;
        }
        Map<String, SpringPhysicsConstraint> cache = SOLVER_CACHE.computeIfAbsent(runtime, k -> new LinkedHashMap<>());
        float windX = globalWindX;
        float windY = globalWindY;
        for (SpringPhysicsConfig config : matching) {
            if (!config.enabled() || config.boneNames().isEmpty()) {
                continue;
            }
            SpringPhysicsConstraint solver = cache.get(config.id());
            if (solver == null) {
                SpringPhysicsConstraintData data = config.toConstraintData(skeletonModel.skeletonData);
                data.windX += windX;
                data.windY += windY;
                if (data.bones.isEmpty()) {
                    continue;
                }
                solver = new SpringPhysicsConstraint(data, runtime);
                cache.put(config.id(), solver);
            } else {
                config.applyTo(solver.physicsConstraintData, skeletonModel.skeletonData);
                solver.physicsConstraintData.windX += windX;
                solver.physicsConstraintData.windY += windY;
                solver.rebindBones(runtime);
            }
            if (solver.bones.notEmpty()) {
                skeletonModel.skeletonData.physicsConstraints.add(solver.physicsConstraintData);
                runtime.physicsConstraints.add(solver);
            }
        }
    }

    public static void stepSkeleton(SkeletonModel skeletonModel, float deltaSeconds) {
        if (!livePreviewEnabled || skeletonModel == null || deltaSeconds <= 0.0f) {
            return;
        }
        if (skeletonModel.runtimeSkeleton.physicsConstraints.isEmpty()) {
            return;
        }
        skeletonModel.runtimeSkeleton.stepPhysics(deltaSeconds);
        skeletonModel.runtimeSkeleton.updateWorldTransform();
    }

    public static void resetSkeleton(SkeletonModel skeletonModel) {
        if (skeletonModel == null) {
            return;
        }
        skeletonModel.runtimeSkeleton.resetPhysics();
        skeletonModel.previewSkeleton.resetPhysics();
    }

    public static synchronized String exportJson() {
        return SpringPhysicsConfig.toJsonArray(all());
    }

    public static synchronized int importJson(String json) {
        List<SpringPhysicsConfig> parsed = SpringPhysicsConfig.fromJsonArray(json);
        int count = 0;
        for (SpringPhysicsConfig c : parsed) {
            String id = c.id().isBlank() ? ("phys-" + UUID.randomUUID().toString().substring(0, 8)) : c.id();
            CONFIGS.put(id, new SpringPhysicsConfig(id, c.name(), c.skeletonName(), c.boneNames(),
                    c.enabled(), c.order(), c.inertia(), c.strength(), c.damping(), c.mass(),
                    c.gravityX(), c.gravityY(), c.windX(), c.windY(), c.windFrequency(),
                    c.minAngleDeg(), c.maxAngleDeg(), c.rotateMix(), c.translateMix(), c.scaleMix(),
                    c.limitTranslation(), c.stepRate()));
            count++;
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
        synchronized (SpringPhysicsManager.class) {
            snapshot = new ArrayList<>(LISTENERS);
        }
        for (Runnable listener : snapshot) {
            listener.run();
        }
    }
}
