package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.ArrayList;
import java.util.List;

/**
 * Helper for creating and managing multi-bone (3+) deterministic FABRIK IK constraint chains
 * with optional volume-preserving squash-and-stretch and per-joint angular limits.
 */
public final class FabrikChainHelper {
    private FabrikChainHelper() {
    }

    /** Collects a parent-to-child chain starting at {@code startBone} along primary descendants. */
    public static Array<BoneModel> collectChainFromBone(BoneModel startBone, int maxBones) {
        Array<BoneModel> chain = new Array<>();
        BoneModel current = startBone;
        int limit = Math.max(1, maxBones);
        while (current != null && chain.size < limit) {
            chain.add(current);
            Array<BoneModel> kids = current.getChildren();
            if (kids == null || kids.isEmpty()) {
                break;
            }
            current = kids.first();
        }
        return chain;
    }

    /**
     * Builds an {@link IkConstraintModel} driven by {@code FabrikIkSolver} for 3+ bones.
     * Validates chain size and ensures parent-first ordering.
     */
    public static IkConstraintModel createFabrikChain(
            SkeletonModel skeleton,
            Array<BoneModel> chainBones,
            BoneModel targetBone,
            String name,
            float squashStretch,
            float minAngleDeg,
            float maxAngleDeg,
            boolean recordUndo) {
        if (skeleton == null || chainBones == null || chainBones.size < 3 || targetBone == null) {
            return null;
        }
        List<BoneModel> ordered = new ArrayList<>(chainBones.size);
        for (int i = 0; i < chainBones.size; i++) {
            BoneModel b = chainBones.get(i);
            if (b != null && b != targetBone && !ordered.contains(b)) {
                ordered.add(b);
            }
        }
        if (ordered.size() < 3) {
            return null;
        }
        ordered.sort((a, b) -> Integer.compare(depthOf(a), depthOf(b)));
        if (recordUndo) {
            UndoManager.beginGroup();
        }
        IkConstraintModel ik = new IkConstraintModel();
        ik.skeleton = skeleton;
        ik.name = (name == null || name.isBlank()) ? ordered.get(0).name + "_fabrik" : name.trim();
        ik.targetBone = targetBone;
        ik.setupBendDirection = 1;
        ik.setupMix = 1.0f;
        ik.animateMix = 1.0f;
        ik.setupStretch = squashStretch > 0.0f;
        ik.animateStretch = ik.setupStretch;
        ik.uniform = false;
        for (BoneModel b : ordered) {
            ik.bones.add(b);
        }
        ik.constraintData.squashStretch = Math.max(0.0f, Math.min(1.0f, squashStretch));
        ik.constraintData.minJointAngleDeg = Math.max(-180.0f, Math.min(180.0f, minAngleDeg));
        ik.constraintData.maxJointAngleDeg = Math.max(-180.0f, Math.min(180.0f, maxAngleDeg));

        skeleton.ikConstraints.add(ik);
        skeleton.constraints.add(ik);
        skeleton.updateWorldTransform();
        if (recordUndo) {
            UndoManager.commitGroup();
        }
        return ik;
    }

    private static int depthOf(BoneModel bone) {
        int depth = 0;
        BoneModel cur = bone.parent;
        while (cur != null && depth < 128) {
            depth++;
            cur = cur.parent;
        }
        return depth;
    }
}
