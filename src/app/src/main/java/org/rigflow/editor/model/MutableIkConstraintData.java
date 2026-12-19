package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.constraint.IkConstraintData;

public final class MutableIkConstraintData extends IkConstraintData {
    public MutableIkConstraintData() {
        super("");
        this.target = EditorGlobals.dummyBoneData;
    }
}

