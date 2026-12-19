package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.constraint.IkConstraint;
import org.rigflow.editor.runtime.constraint.IkConstraintData;

public final class EditorIkConstraintAdapter extends IkConstraint {
    public IkConstraintModel ikConstraintModel;

    public EditorIkConstraintAdapter(IkConstraintModel model, IkConstraintData ikConstraintData) {
        super(ikConstraintData, EditorGlobals.dummySkeleton);
        this.ikConstraintModel = model;
    }
}

