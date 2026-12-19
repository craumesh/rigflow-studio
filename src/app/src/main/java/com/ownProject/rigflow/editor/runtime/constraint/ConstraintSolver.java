package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

/**
 * Unified abstract solver base for IK, Transform, and Path constraints.
 *
 * Each concrete solver encapsulates its own dependency graph registration,
 * setup-pose reset, active-state checks, and mathematical solve step, enabling
 * {@link ConstraintPipeline} to sort and execute all constraint kinds polymorphically.
 */
public abstract class ConstraintSolver implements UpdatableConstraint {
    public abstract ConstraintData getData();

    public abstract Array<Bone> getConstrainedBones();

    public abstract boolean isActive();

    public abstract void setActive(boolean active);

    public abstract boolean isTargetActive();

    public abstract void registerDependencies(Skeleton skeleton, ConstraintPipeline pipeline);

    public abstract void resetToSetupPose();

    public final int getOrder() {
        return this.getData().order;
    }

    public final boolean isSkinRequired() {
        return this.getData().skinRequired;
    }
}
