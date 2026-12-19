package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.constraint.TransformConstraintData;

public final class MutableTransformConstraintData extends TransformConstraintData {
    public MutableTransformConstraintData() {
        super("");
        this.target = EditorGlobals.dummyBoneData;
    }
}

