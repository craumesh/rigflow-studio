package com.ownProject.rigflow.editor.pose;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe in-memory Pose Library store with capture, blended/relative apply,
 * JSON import/export, and UI change listeners.
 */
public final class PoseLibraryManager {
    private static final CopyOnWriteArrayList<PoseAsset> POSES = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private PoseLibraryManager() {
    }

    public static void addListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.addIfAbsent(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.remove(listener);
        }
    }

    private static void notifyListeners() {
        for (Runnable r : LISTENERS) {
            r.run();
        }
    }

    public static PoseAsset capturePose(
            String name,
            String category,
            SkeletonModel skeleton,
            List<BoneModel> selectedBones) {
        if (skeleton == null) {
            return null;
        }
        String cleanName = (name == null || name.isBlank()) ? "Pose " + (POSES.size() + 1) : name.trim();
        List<BonePoseEntry> entries = new ArrayList<>();
        if (selectedBones != null && !selectedBones.isEmpty()) {
            for (BoneModel bone : selectedBones) {
                if (bone != null) {
                    entries.add(BonePoseEntry.fromBone(bone));
                }
            }
        } else if (skeleton.bones != null) {
            for (int i = 0; i < skeleton.bones.size; i++) {
                BoneModel bone = skeleton.bones.get(i);
                if (bone != null) {
                    entries.add(BonePoseEntry.fromBone(bone));
                }
            }
        }
        PoseAsset asset = new PoseAsset(
                UUID.randomUUID().toString(),
                cleanName,
                category,
                System.currentTimeMillis(),
                entries);
        POSES.add(asset);
        notifyListeners();
        return asset;
    }

    public static int applyPose(
            PoseAsset pose,
            SkeletonModel skeleton,
            List<BoneModel> filterBones,
            float blend01,
            boolean relative) {
        if (pose == null || skeleton == null) {
            return 0;
        }
        Set<String> filter = null;
        if (filterBones != null && !filterBones.isEmpty()) {
            filter = new HashSet<>();
            for (BoneModel bone : filterBones) {
                if (bone != null && bone.name != null) {
                    filter.add(bone.name);
                }
            }
        }
        float clampedBlend = Math.max(0.0f, Math.min(1.0f, blend01));
        int applied = 0;
        for (BonePoseEntry entry : pose.entries()) {
            if (filter != null && !filter.contains(entry.boneName())) {
                continue;
            }
            BoneModel bone = skeleton.findBone(entry.boneName());
            if (bone == null) {
                continue;
            }
            if (EditorGlobals.editor != null && !EditorGlobals.editor.headlessFlag) {
                UndoManager.record(bone);
            }
            BonePoseEntry current = BonePoseEntry.fromBone(bone);
            BonePoseEntry next = relative
                    ? current.addDelta(entry, clampedBlend)
                    : current.lerp(entry, clampedBlend);
            next.applyToBone(bone);
            applied++;
        }
        if (applied > 0) {
            if (skeleton.runtimeSkeleton != null) {
                skeleton.updateWorldTransform();
            }
            if (EditorGlobals.editor != null && EditorGlobals.ui != null) {
                AnimationKeyStateManager.scheduleAutoKey(false);
            }
        }
        return applied;
    }

    public static boolean removePose(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        boolean removed = POSES.removeIf(p -> id.equals(p.id()));
        if (removed) {
            notifyListeners();
        }
        return removed;
    }

    public static void addPose(PoseAsset pose) {
        if (pose == null) {
            return;
        }
        POSES.removeIf(p -> p.id().equals(pose.id()));
        POSES.add(pose);
        notifyListeners();
    }

    public static List<PoseAsset> allPoses() {
        return List.copyOf(POSES);
    }

    public static void clear() {
        POSES.clear();
        notifyListeners();
    }

    public static String exportJson() {
        return PoseAsset.toJsonArray(List.copyOf(POSES));
    }

    public static int importJson(String json) {
        List<PoseAsset> parsed = PoseAsset.fromJsonArray(json);
        for (PoseAsset pose : parsed) {
            POSES.removeIf(p -> p.id().equals(pose.id()));
            POSES.add(pose);
        }
        if (!parsed.isEmpty()) {
            notifyListeners();
        }
        return parsed.size();
    }
}
