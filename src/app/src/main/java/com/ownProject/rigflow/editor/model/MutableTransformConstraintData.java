package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;

public final class MutableTransformConstraintData extends TransformConstraintData {
    public MutableTransformConstraintData() {
        super("");
        this.target = EditorGlobals.dummyBoneData;
    }
}

