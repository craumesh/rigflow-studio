package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.undo.UndoManager;

/**
 * Computes topological constraint evaluation order and active constraint indices for a {@link SkeletonModel}.
 */
public final class ConstraintOrderSolver {
    private ConstraintOrderSolver() {
    }

    public static void computeConstraintOrder(SkeletonModel skeleton, Array<ConstraintModel> order) {
        order.clear();
        clearConstraintsVisited(skeleton.ikConstraints);
        clearConstraintsVisited(skeleton.pathConstraints);
        clearConstraintsVisited(skeleton.transformConstraints);
        int boneCount = skeleton.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            skeleton.bones.get(j).constraintOrderVisited = false;
        }
        visitConstraints(skeleton.ikConstraints, order);
        visitConstraints(skeleton.pathConstraints, order);
        visitConstraints(skeleton.transformConstraints, order);
    }

    private static void clearConstraintsVisited(Array<? extends ConstraintModel> constraints) {
        int count = constraints.size;
        for (int j = 0; j < count; ++j) {
            constraints.get(j).constraintOrderVisited = false;
        }
    }

    private static void visitConstraints(Array<? extends ConstraintModel> constraints, Array<ConstraintModel> order) {
        int count = constraints.size;
        for (int j = 0; j < count; ++j) {
            visitConstraint(constraints.get(j), order);
        }
    }

    private static void visitConstraint(ConstraintModel constraint, Array<ConstraintModel> order) {
        if (constraint.constraintOrderVisited) {
            return;
        }
        constraint.constraintOrderVisited = true;
        BoneModel targetBone = constraint.getTargetBone();
        if (targetBone != null) {
            visitBone(targetBone, order);
        }
        Array<BoneModel> constrainedBones = constraint.getBones();
        int count = constrainedBones.size;
        for (int j = 0; j < count; ++j) {
            visitBone(constrainedBones.get(j), order);
        }
        order.add(constraint);
    }

    private static void visitBone(BoneModel bone, Array<ConstraintModel> order) {
        if (bone.constraintOrderVisited) {
            return;
        }
        bone.constraintOrderVisited = true;
        if (bone.parent != null) {
            visitBone(bone.parent, order);
        }
        visitConstraints(bone.constrainingIkConstraints, order);
        visitConstraints(bone.constrainingPathConstraints, order);
        visitConstraints(bone.constrainingTransformConstraints, order);
    }

    public static int getActiveConstraintIndex(SkeletonModel skeleton, ConstraintModel constraint) {
        Object[] items = skeleton.constraints.items;
        int index = 0;
        int count = skeleton.constraints.size;
        for (int j = 0; j < count; ++j) {
            ConstraintModel current = (ConstraintModel)items[j];
            if (!current.active) continue;
            if (current == constraint) {
                return index;
            }
            ++index;
        }
        throw new RuntimeException("Constraint not found: " + EditorGlobals.describeConstraint(constraint));
    }

    public static void insertConstraint(SkeletonModel skeleton, ConstraintModel constraint) {
        UndoManager.record(skeleton.constraints);
        Array<ConstraintModel> order = new Array<>();
        computeConstraintOrder(skeleton, order);
        if (order.first() == constraint) {
            skeleton.constraints.insert(0, constraint);
            return;
        }
        ConstraintModel previous = order.get(order.indexOf(constraint, true) - 1);
        skeleton.constraints.insert(skeleton.constraints.indexOf(previous, true) + 1, constraint);
    }
}
