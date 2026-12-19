package org.rigflow.editor.model;

import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.constraint.TransformConstraint;
import org.rigflow.editor.runtime.constraint.TransformConstraintData;

public final class EditorTransformConstraintAdapter extends TransformConstraint {
    public TransformConstraintModel transformConstraintModel;

    public EditorTransformConstraintAdapter(TransformConstraintModel model, TransformConstraintData transformConstraintData, Skeleton skeleton) {
        super(transformConstraintData, skeleton);
        this.transformConstraintModel = model;
    }
}

