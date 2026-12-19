package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;

public final class EditorTransformConstraintAdapter extends TransformConstraint {
    public TransformConstraintModel transformConstraintModel;

    public EditorTransformConstraintAdapter(TransformConstraintModel model, TransformConstraintData transformConstraintData, Skeleton skeleton) {
        super(transformConstraintData, skeleton);
        this.transformConstraintModel = model;
    }
}

