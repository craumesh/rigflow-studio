package com.ownProject.rigflow.editor.validation;

import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Headless & UI-integrated RigFlow diagnostic linter checking skeleton names,
 * GPU weight limits (max 4 influences per vertex), weight normalization,
 * mesh topology (orphan vertices / degenerate triangles), empty slots, and redundant keys.
 */
public final class RigValidator {
    private static final int MAX_GPU_BONE_INFLUENCES = 4;
    private static final float WEIGHT_SUM_EPS = 0.01f;
    private static final float DEGEN_AREA_EPS = 1.0e-4f;

    private RigValidator() {
    }

    public static List<RigIssue> validate(SkeletonModel skeleton) {
        List<RigIssue> issues = new ArrayList<>();
        if (skeleton == null) {
            return issues;
        }
        checkDuplicateBones(skeleton, issues);
        checkMeshes(skeleton, issues);
        checkEmptySlots(skeleton, issues);
        checkRedundantKeys(skeleton, issues);
        return issues;
    }

    private static void checkDuplicateBones(SkeletonModel skeleton, List<RigIssue> issues) {
        if (skeleton.bones == null) {
            return;
        }
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < skeleton.bones.size; i++) {
            BoneModel bone = skeleton.bones.get(i);
            if (bone == null || bone.name == null) {
                continue;
            }
            counts.merge(bone.name, 1, Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 1) {
                issues.add(new RigIssue(
                        RigIssue.Severity.ERROR,
                        RigIssue.Category.SKELETON,
                        entry.getKey(),
                        "Duplicate bone name appears " + entry.getValue() + " times.",
                        "",
                        null));
            }
        }
    }

    private static void checkMeshes(SkeletonModel skeleton, List<RigIssue> issues) {
        if (skeleton.attachments == null) {
            return;
        }
        for (int i = 0; i < skeleton.attachments.size; i++) {
            AttachmentModel att = skeleton.attachments.get(i);
            if (!(att instanceof MeshAttachmentModel mesh)) {
                continue;
            }
            String meshName = mesh.name != null ? mesh.name : "<mesh>";
            int vertexCount = mesh.vertices != null ? mesh.vertices.size / 2 : 0;

            // 1. Topology: orphan vertices & degenerate triangles
            if (mesh.triangles != null && mesh.triangles.size >= 3 && vertexCount > 0) {
                boolean[] used = new boolean[vertexCount];
                int degenCount = 0;
                for (int t = 0; t + 2 < mesh.triangles.size; t += 3) {
                    int i0 = mesh.triangles.get(t) & 0xFFFF;
                    int i1 = mesh.triangles.get(t + 1) & 0xFFFF;
                    int i2 = mesh.triangles.get(t + 2) & 0xFFFF;
                    if (i0 < vertexCount) used[i0] = true;
                    if (i1 < vertexCount) used[i1] = true;
                    if (i2 < vertexCount) used[i2] = true;
                    if (i0 < vertexCount && i1 < vertexCount && i2 < vertexCount) {
                        float ax = mesh.vertices.get(i0 * 2);
                        float ay = mesh.vertices.get(i0 * 2 + 1);
                        float bx = mesh.vertices.get(i1 * 2);
                        float by = mesh.vertices.get(i1 * 2 + 1);
                        float cx = mesh.vertices.get(i2 * 2);
                        float cy = mesh.vertices.get(i2 * 2 + 1);
                        float area2 = Math.abs((bx - ax) * (cy - ay) - (cx - ax) * (by - ay));
                        if (area2 * 0.5f < DEGEN_AREA_EPS) {
                            degenCount++;
                        }
                    }
                }
                int orphanCount = 0;
                for (boolean u : used) {
                    if (!u) {
                        orphanCount++;
                    }
                }
                if (orphanCount > 0) {
                    issues.add(new RigIssue(
                            RigIssue.Severity.WARNING,
                            RigIssue.Category.MESH_TOPOLOGY,
                            meshName,
                            orphanCount + " orphan vertex(es) not referenced by any triangle.",
                            "",
                            null));
                }
                if (degenCount > 0) {
                    issues.add(new RigIssue(
                            RigIssue.Severity.INFO,
                            RigIssue.Category.MESH_TOPOLOGY,
                            meshName,
                            degenCount + " degenerate zero-area triangle(s).",
                            "",
                            null));
                }
            }

            // 2. Weights: >4 bone influences & invalid sum != 1.0
            if (mesh.weighted && mesh.weights != null && mesh.weights.weights != null && mesh.weights.bones != null) {
                int overloadedVerts = 0;
                int invalidSumVerts = 0;
                int zeroSumVerts = 0;
                for (int v = 0; v < mesh.weights.weights.size; v++) {
                    WeightedVertexData wd = mesh.weights.weights.get(v);
                    if (wd == null || wd.floatItems == null) {
                        zeroSumVerts++;
                        invalidSumVerts++;
                        continue;
                    }
                    int nonZero = 0;
                    float sum = 0.0f;
                    for (int b = 0; b < wd.floatItems.size; b++) {
                        float w = wd.floatItems.get(b);
                        if (w > 1.0e-5f) {
                            nonZero++;
                        }
                        sum += w;
                    }
                    if (nonZero > MAX_GPU_BONE_INFLUENCES) {
                        overloadedVerts++;
                    }
                    if (sum <= 1.0e-5f) {
                        zeroSumVerts++;
                        invalidSumVerts++;
                    } else if (Math.abs(sum - 1.0f) > WEIGHT_SUM_EPS) {
                        invalidSumVerts++;
                    }
                }
                if (overloadedVerts > 0) {
                    issues.add(new RigIssue(
                            RigIssue.Severity.WARNING,
                            RigIssue.Category.MESH_WEIGHTS,
                            meshName,
                            overloadedVerts + " vertex(es) exceed 4 bone influences (GPU skinning limit).",
                            "Prune to 4",
                            () -> pruneAndNormalizeMeshWeights(mesh, MAX_GPU_BONE_INFLUENCES)));
                }
                if (invalidSumVerts > 0) {
                    issues.add(new RigIssue(
                            zeroSumVerts > 0 ? RigIssue.Severity.ERROR : RigIssue.Severity.WARNING,
                            RigIssue.Category.MESH_WEIGHTS,
                            meshName,
                            invalidSumVerts + " vertex(es) have unnormalized weights (sum != 1.0).",
                            "Normalize",
                            () -> pruneAndNormalizeMeshWeights(mesh, Integer.MAX_VALUE)));
                }
            }
        }
    }

    public static int pruneAndNormalizeMeshWeights(MeshAttachmentModel mesh, int maxInfluences) {
        if (mesh == null || mesh.weights == null || mesh.weights.weights == null) {
            return 0;
        }
        int modified = 0;
        for (int v = 0; v < mesh.weights.weights.size; v++) {
            WeightedVertexData wd = mesh.weights.weights.get(v);
            if (wd == null || wd.floatItems == null || wd.floatItems.size == 0) {
                continue;
            }
            int n = wd.floatItems.size;
            float[] arr = wd.floatItems.items;
            boolean changed = false;

            if (maxInfluences < n) {
                Integer[] order = new Integer[n];
                for (int i = 0; i < n; i++) {
                    order[i] = i;
                }
                Arrays.sort(order, (a, b) -> Float.compare(arr[b], arr[a]));
                for (int i = maxInfluences; i < n; i++) {
                    int idx = order[i];
                    if (arr[idx] != 0.0f) {
                        arr[idx] = 0.0f;
                        changed = true;
                    }
                }
            }

            float sum = 0.0f;
            for (int i = 0; i < n; i++) {
                if (arr[i] < 0.0f) {
                    arr[i] = 0.0f;
                    changed = true;
                }
                sum += arr[i];
            }
            if (sum <= 1.0e-5f) {
                arr[0] = 1.0f;
                for (int i = 1; i < n; i++) {
                    arr[i] = 0.0f;
                }
                changed = true;
            } else if (Math.abs(sum - 1.0f) > 1.0e-5f) {
                for (int i = 0; i < n; i++) {
                    arr[i] /= sum;
                }
                changed = true;
            }
            if (changed) {
                modified++;
            }
        }
        return modified;
    }

    private static void checkEmptySlots(SkeletonModel skeleton, List<RigIssue> issues) {
        if (skeleton.slots == null) {
            return;
        }
        Set<SlotModel> usedSlots = new HashSet<>();
        if (skeleton.attachments != null) {
            for (int i = 0; i < skeleton.attachments.size; i++) {
                AttachmentModel att = skeleton.attachments.get(i);
                if (att != null && att.slot != null) {
                    usedSlots.add(att.slot);
                }
            }
        }
        for (int i = 0; i < skeleton.slots.size; i++) {
            SlotModel slot = skeleton.slots.get(i);
            if (slot != null && !usedSlots.contains(slot)) {
                issues.add(new RigIssue(
                        RigIssue.Severity.INFO,
                        RigIssue.Category.SLOTS,
                        slot.name != null ? slot.name : "<slot>",
                        "Slot has no attachments bound.",
                        "",
                        null));
            }
        }
    }

    private static void checkRedundantKeys(SkeletonModel skeleton, List<RigIssue> issues) {
        if (skeleton.animations == null) {
            return;
        }
        for (int a = 0; a < skeleton.animations.size; a++) {
            AnimationModel anim = skeleton.animations.get(a);
            if (anim == null || anim.timelineGroups == null) {
                continue;
            }
            int redundant = 0;
            for (int g = 0; g < anim.timelineGroups.size; g++) {
                TimelineGroupModel group = anim.timelineGroups.get(g);
                if (group == null || group.timelines == null) {
                    continue;
                }
                for (int t = 0; t < group.timelines.size; t++) {
                    TimelineModel timeline = group.timelines.get(t);
                    if (timeline == null || timeline.keys == null || timeline.timelineClass == EventTimeline.class) {
                        continue;
                    }
                    for (int k = 1; k < timeline.keys.size - 1; k++) {
                        AnimationKey prev = timeline.keys.get(k - 1);
                        AnimationKey curr = timeline.keys.get(k);
                        AnimationKey next = timeline.keys.get(k + 1);
                        if (curr != null && prev != null && next != null
                                && curr.hasSameValue(prev) && curr.hasSameValue(next)) {
                            redundant++;
                        }
                    }
                }
            }
            if (redundant > 0) {
                AnimationModel targetAnim = anim;
                issues.add(new RigIssue(
                        RigIssue.Severity.INFO,
                        RigIssue.Category.ANIMATION,
                        anim.name != null ? anim.name : "<animation>",
                        redundant + " redundant flat keyframe(s) can be cleaned.",
                        "Clean Keys",
                        () -> new RedundantKeyCleaner(true).cleanUp(targetAnim)));
            }
        }
    }

    public static int fixAll(List<RigIssue> issues) {
        if (issues == null) {
            return 0;
        }
        int fixed = 0;
        for (RigIssue issue : issues) {
            if (issue != null && issue.isFixable()) {
                issue.autoFix().run();
                fixed++;
            }
        }
        return fixed;
    }

    public static String formatReport(SkeletonModel skeleton, List<RigIssue> issues) {
        String name = (skeleton != null && skeleton.name != null) ? skeleton.name : "Skeleton";
        int errors = 0, warnings = 0, infos = 0;
        for (RigIssue issue : issues) {
            switch (issue.severity()) {
                case ERROR -> errors++;
                case WARNING -> warnings++;
                case INFO -> infos++;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Rig Validator — ").append(name)
                .append(": ").append(errors).append(" error(s), ")
                .append(warnings).append(" warning(s), ")
                .append(infos).append(" info\n");
        for (RigIssue issue : issues) {
            sb.append("[").append(issue.severity()).append("] ")
                    .append(issue.category()).append(" (").append(issue.targetName()).append("): ")
                    .append(issue.message()).append('\n');
        }
        return sb.toString();
    }
}
