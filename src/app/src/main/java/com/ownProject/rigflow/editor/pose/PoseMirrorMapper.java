package com.ownProject.rigflow.editor.pose;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resolves left/right bone naming conventions and mirrors bone transforms cleanly
 * across center and paired limbs.
 */
public final class PoseMirrorMapper {
    private static final String[][] SUFFIX_PAIRS = {
            {"_L", "_R"}, {"-L", "-R"}, {".L", ".R"}, {" L", " R"},
            {"_l", "_r"}, {"-l", "-r"}, {".l", ".r"}, {" l", " r"},
            {"_LEFT", "_RIGHT"}, {"-LEFT", "-RIGHT"}, {".LEFT", ".RIGHT"},
            {"_Left", "_Right"}, {"-Left", "-Right"}, {".Left", ".Right"},
            {"_left", "_right"}, {"-left", "-right"}, {".left", ".right"},
            {"LEFT", "RIGHT"}, {"Left", "Right"}, {"left", "right"},
            {"좌", "우"}
    };

    private static final String[][] PREFIX_PAIRS = {
            {"L_", "R_"}, {"L-", "R-"}, {"l_", "r_"}, {"l-", "r-"},
            {"LEFT_", "RIGHT_"}, {"Left_", "Right_"}, {"left_", "right_"},
            {"좌_", "우_"}, {"좌-", "우-"}
    };

    private PoseMirrorMapper() {
    }

    public static String findMirrorName(String boneName) {
        if (boneName == null || boneName.isBlank()) {
            return null;
        }
        for (String[] pair : SUFFIX_PAIRS) {
            String left = pair[0];
            String right = pair[1];
            if (boneName.endsWith(left) && boneName.length() > left.length()) {
                return boneName.substring(0, boneName.length() - left.length()) + right;
            }
            if (boneName.endsWith(right) && boneName.length() > right.length()) {
                return boneName.substring(0, boneName.length() - right.length()) + left;
            }
        }
        for (String[] pair : PREFIX_PAIRS) {
            String left = pair[0];
            String right = pair[1];
            if (boneName.startsWith(left) && boneName.length() > left.length()) {
                return right + boneName.substring(left.length());
            }
            if (boneName.startsWith(right) && boneName.length() > right.length()) {
                return left + boneName.substring(right.length());
            }
        }
        if (boneName.startsWith("Left") && boneName.length() > 4 && Character.isUpperCase(boneName.charAt(4))) {
            return "Right" + boneName.substring(4);
        }
        if (boneName.startsWith("Right") && boneName.length() > 5 && Character.isUpperCase(boneName.charAt(5))) {
            return "Left" + boneName.substring(5);
        }
        return null;
    }

    public static int mirrorBones(SkeletonModel skeleton, List<BoneModel> bones, boolean recordUndo) {
        if (skeleton == null || bones == null || bones.isEmpty()) {
            return 0;
        }
        Set<BoneModel> scope = new HashSet<>(bones);
        Map<BoneModel, BonePoseEntry> snapshots = new HashMap<>();
        for (BoneModel bone : scope) {
            if (bone == null) {
                continue;
            }
            snapshots.putIfAbsent(bone, BonePoseEntry.fromBone(bone));
            String partnerName = findMirrorName(bone.name);
            if (partnerName != null) {
                BoneModel partner = skeleton.findBone(partnerName);
                if (partner != null) {
                    snapshots.putIfAbsent(partner, BonePoseEntry.fromBone(partner));
                }
            }
        }

        int modified = 0;
        Set<BoneModel> handled = new HashSet<>();
        for (BoneModel bone : scope) {
            if (bone == null || handled.contains(bone)) {
                continue;
            }
            String partnerName = findMirrorName(bone.name);
            BoneModel partner = partnerName != null ? skeleton.findBone(partnerName) : null;
            if (partner != null && partner != bone) {
                BonePoseEntry boneSnap = snapshots.get(bone);
                BonePoseEntry partnerSnap = snapshots.get(partner);
                if (recordUndo && EditorGlobals.editor != null) {
                    UndoManager.record(bone);
                    UndoManager.record(partner);
                }
                partnerSnap.mirrored(false, true).applyToBone(bone);
                boneSnap.mirrored(false, true).applyToBone(partner);
                handled.add(bone);
                handled.add(partner);
                modified += 2;
            } else {
                BonePoseEntry boneSnap = snapshots.get(bone);
                if (recordUndo && EditorGlobals.editor != null) {
                    UndoManager.record(bone);
                }
                boolean flipX = bone.parent == null || findMirrorName(bone.parent.name) == null;
                boneSnap.mirrored(flipX, true).applyToBone(bone);
                handled.add(bone);
                modified++;
            }
        }

        skeleton.updateWorldTransform();
        if (EditorGlobals.editor != null && EditorGlobals.ui != null) {
            AnimationKeyStateManager.scheduleAutoKey(false);
        }
        return modified;
    }
}
