package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;

public final class MutableIkConstraintData extends IkConstraintData {
    public MutableIkConstraintData() {
        super("");
        this.target = EditorGlobals.dummyBoneData;
    }
}

