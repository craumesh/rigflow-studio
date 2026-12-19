package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;

public final class EditorIkConstraintAdapter extends IkConstraint {
    public IkConstraintModel ikConstraintModel;

    public EditorIkConstraintAdapter(IkConstraintModel model, IkConstraintData ikConstraintData) {
        super(ikConstraintData, EditorGlobals.dummySkeleton);
        this.ikConstraintModel = model;
    }
}

